package com.exemplo.meuiptv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** Procura a última versão nos Releases do GitHub, baixa o APK e abre o instalador. */
object Updater {

    data class Release(val code: Int, val name: String, val apkUrl: String, val notes: String)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    val currentCode get() = BuildConfig.VERSION_CODE
    val currentName: String get() = BuildConfig.VERSION_NAME
    val configured get() = BuildConfig.UPDATE_REPO.isNotBlank()

    /** Retorna o release mais novo, ou null se não houver nenhum publicado. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        if (!configured) error("Repositório de atualizações não configurado")
        val req = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MeuIPTV-Updater")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) error("GitHub respondeu HTTP ${resp.code}")
            val json = JSONObject(resp.body!!.string())
            val tag = json.optString("tag_name")
            val code = tag.filter { it.isDigit() }.toIntOrNull() ?: 0
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apk = a.optString("browser_download_url"); break
                    }
                }
            }
            apk ?: error("O release $tag não tem arquivo .apk")
            Release(code, json.optString("name", tag), apk, json.optString("body"))
        }
    }

    /** Baixa o APK mostrando o progresso (0–100, ou -1 se o tamanho for desconhecido). */
    suspend fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = updateDir(ctx).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "MeuIPTV-update.apk")
            val req = Request.Builder().url(url).header("User-Agent", "MeuIPTV-Updater").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Falha no download (HTTP ${resp.code})")
                val body = resp.body!!
                val total = body.contentLength()
                var done = 0L
                var lastPct = -2
                body.byteStream().use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val pct = if (total > 0) (done * 100 / total).toInt() else -1
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT < 24) target.setReadable(true, false)
            target
        }

    /** Android 8+ exige permissão "instalar apps desconhecidos" para este app. */
    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 26) {
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            try {
                activity.startActivity(i)
            } catch (e: Exception) {
                activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            }
        }
    }

    fun install(activity: Activity, apk: File) {
        val intent = Intent(Intent.ACTION_VIEW)
        if (Build.VERSION.SDK_INT >= 24) {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", apk)
            intent.setDataAndType(uri, "application/vnd.android.package-archive")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            intent.setDataAndType(Uri.fromFile(apk), "application/vnd.android.package-archive")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    // Android 7+ usa FileProvider (pasta interna); versões antigas precisam de arquivo legível.
    private fun updateDir(ctx: Context): File =
        if (Build.VERSION.SDK_INT >= 24) File(ctx.cacheDir, "updates")
        else File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.cacheDir, "updates")
}
