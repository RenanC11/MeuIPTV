package com.exemplo.meuiptv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Baixa, guarda em cache e mantém em memória a lista atual. */
object PlaylistRepo {
    const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 9; AFTMM) AppleWebKit/537.36 MeuIPTV/1.0"

    var channels: List<Channel> = emptyList()
        private set

    /** Fila usada pelo player (lista filtrada que estava na tela). */
    var playQueue: List<Channel> = emptyList()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun cacheFile(ctx: Context) = File(ctx.filesDir, "playlist.m3u")

    suspend fun loadFromUrl(ctx: Context, url: String): List<Channel> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", DEFAULT_UA).build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val parsed = M3uParser.parse(body)
        if (parsed.isEmpty()) error("Nenhum canal encontrado na lista")
        cacheFile(ctx).writeText(body)
        channels = parsed
        parsed
    }

    suspend fun loadFromCache(ctx: Context): List<Channel> = withContext(Dispatchers.IO) {
        val f = cacheFile(ctx)
        channels = if (f.exists()) M3uParser.parse(f.readText()) else emptyList()
        channels
    }

    // ---- Preferências (URL e favoritos) ----
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("meuiptv", Context.MODE_PRIVATE)

    fun savedUrl(ctx: Context): String = prefs(ctx).getString("url", "").orEmpty()
    fun saveUrl(ctx: Context, url: String) = prefs(ctx).edit().putString("url", url).apply()

    fun favorites(ctx: Context): Set<String> = prefs(ctx).getStringSet("favs", emptySet())!!.toSet()
    fun toggleFavorite(ctx: Context, url: String): Boolean {
        val favs = favorites(ctx).toMutableSet()
        val nowFav = if (url in favs) { favs.remove(url); false } else { favs.add(url); true }
        prefs(ctx).edit().putStringSet("favs", favs).apply()
        return nowFav
    }
}
