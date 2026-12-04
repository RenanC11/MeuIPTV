package com.exemplo.meuiptv

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    companion object {
        const val ALL = "Todos"
        const val FAVS = "★ Favoritos"
    }

    private lateinit var urlInput: EditText
    private lateinit var searchInput: EditText
    private lateinit var status: TextView
    private lateinit var groupList: RecyclerView
    private lateinit var channelList: RecyclerView

    private lateinit var groupAdapter: GroupAdapter
    private lateinit var channelAdapter: ChannelAdapter

    private lateinit var updateButton: Button
    private var updateBusy = false
    private var pendingApk: File? = null

    private var favs: Set<String> = emptySet()
    private var currentGroup = ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        urlInput = findViewById(R.id.urlInput)
        searchInput = findViewById(R.id.searchInput)
        status = findViewById(R.id.status)
        groupList = findViewById(R.id.groupList)
        channelList = findViewById(R.id.channelList)
        updateButton = findViewById(R.id.updateButton)

        findViewById<TextView>(R.id.appTitle).text = "${getString(R.string.app_name)}  v${Updater.currentName}"
        updateButton.setOnClickListener { checkForUpdate(manual = true) }
        checkForUpdate(manual = false)   // checagem silenciosa ao abrir

        favs = PlaylistRepo.favorites(this)

        groupAdapter = GroupAdapter { group ->
            currentGroup = group
            applyFilter()
        }
        channelAdapter = ChannelAdapter(
            isFav = { it.url in favs },
            onClick = { pos -> play(pos) },
            onLongClick = { pos -> toggleFav(pos) },
        )

        groupList.layoutManager = LinearLayoutManager(this)
        groupList.adapter = groupAdapter
        channelList.layoutManager = LinearLayoutManager(this)
        channelList.adapter = channelAdapter

        findViewById<Button>(R.id.loadButton).setOnClickListener { loadPlaylist() }
        urlInput.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event?.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE || enter) {
                loadPlaylist(); true
            } else false
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = applyFilter()
        })

        urlInput.setText(PlaylistRepo.savedUrl(this))

        // Abre rápido usando a última lista baixada.
        lifecycleScope.launch {
            val cached = PlaylistRepo.loadFromCache(this@MainActivity)
            if (cached.isNotEmpty()) {
                status.text = "${cached.size} canais (lista salva). Segure OK num canal para favoritar."
                refreshGroups()
                channelList.post { channelList.getChildAt(0)?.requestFocus() }
            } else {
                status.text = "Digite a URL da sua lista M3U e aperte Carregar."
                urlInput.requestFocus()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        channelAdapter.notifyDataSetChanged()
        // Voltou da tela de permissão: se liberou, continua a instalação.
        val apk = pendingApk
        if (apk != null && Updater.canInstall(this)) {
            pendingApk = null
            Updater.install(this, apk)
        }
    }

    // ---------- Atualizações ----------

    private fun checkForUpdate(manual: Boolean) {
        if (updateBusy) return
        if (!Updater.configured) {
            if (manual) toast("Atualização automática não configurada nesta versão")
            return
        }
        updateBusy = true
        if (manual) status.text = "Verificando atualizações…"
        lifecycleScope.launch {
            try {
                val rel = Updater.latest()
                if (rel != null && rel.code > Updater.currentCode) {
                    updateButton.text = "Atualizar ●"
                    if (manual) askToUpdate(rel) else status.text = "Nova versão disponível (${rel.name}). Use o botão Atualizar."
                } else if (manual) {
                    status.text = "Você já está na versão mais recente (v${Updater.currentName})."
                }
            } catch (e: Exception) {
                if (manual) status.text = "Não foi possível verificar: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                updateBusy = false
            }
        }
    }

    private fun askToUpdate(rel: Updater.Release) {
        val notes = rel.notes.trim().take(500)
        AlertDialog.Builder(this)
            .setTitle("Nova versão: ${rel.name}")
            .setMessage(
                "Você está na v${Updater.currentName}.\n" +
                    (if (notes.isNotEmpty()) "\n$notes\n" else "") +
                    "\nBaixar e instalar agora?"
            )
            .setPositiveButton("Atualizar") { _, _ -> downloadAndInstall(rel) }
            .setNegativeButton("Agora não", null)
            .show()
    }

    private fun downloadAndInstall(rel: Updater.Release) {
        updateBusy = true
        status.text = "Baixando atualização…"
        lifecycleScope.launch {
            try {
                val apk = Updater.download(this@MainActivity, rel.apkUrl) { pct ->
                    status.text = if (pct >= 0) "Baixando atualização… $pct%" else "Baixando atualização…"
                }
                status.text = "Download concluído. Abrindo o instalador…"
                if (Updater.canInstall(this@MainActivity)) {
                    Updater.install(this@MainActivity, apk)
                } else {
                    pendingApk = apk
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Permissão necessária")
                        .setMessage("Para instalar a atualização, ative \"Permitir desta fonte\" para o Meu IPTV na próxima tela e depois volte.")
                        .setPositiveButton("Abrir configurações") { _, _ -> Updater.openInstallPermission(this@MainActivity) }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            } catch (e: Exception) {
                status.text = "Falha na atualização: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                updateBusy = false
            }
        }
    }

    private fun loadPlaylist() {
        val url = urlInput.text.toString().trim()
        if (url.isEmpty()) {
            toast("Informe a URL da lista")
            return
        }
        status.text = "Carregando lista…"
        lifecycleScope.launch {
            try {
                val list = PlaylistRepo.loadFromUrl(this@MainActivity, url)
                PlaylistRepo.saveUrl(this@MainActivity, url)
                status.text = "${list.size} canais carregados. Segure OK num canal para favoritar."
                currentGroup = ALL
                refreshGroups()
                channelList.post { channelList.getChildAt(0)?.requestFocus() }
            } catch (e: Exception) {
                status.text = "Erro ao carregar: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    private fun refreshGroups() {
        val all = PlaylistRepo.channels
        val groups = mutableListOf<Pair<String, Int>>()
        groups += FAVS to all.count { it.url in favs }
        groups += ALL to all.size
        all.groupingBy { it.group }.eachCount().forEach { (g, n) -> groups += g to n }
        groupAdapter.submit(groups, currentGroup)
        applyFilter()
    }

    private fun applyFilter() {
        val q = searchInput.text.toString().trim()
        var list = when (currentGroup) {
            ALL -> PlaylistRepo.channels
            FAVS -> PlaylistRepo.channels.filter { it.url in favs }
            else -> PlaylistRepo.channels.filter { it.group == currentGroup }
        }
        if (q.isNotEmpty()) list = list.filter { it.name.contains(q, ignoreCase = true) }
        channelAdapter.submit(list)
        channelList.scrollToPosition(0)
    }

    private fun play(pos: Int) {
        if (pos == RecyclerView.NO_POSITION) return
        PlaylistRepo.playQueue = channelAdapter.items
        startActivity(Intent(this, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_INDEX, pos))
    }

    private fun toggleFav(pos: Int) {
        if (pos == RecyclerView.NO_POSITION) return
        val ch = channelAdapter.items[pos]
        val now = PlaylistRepo.toggleFavorite(this, ch.url)
        favs = PlaylistRepo.favorites(this)
        toast(if (now) "Adicionado aos favoritos" else "Removido dos favoritos")
        channelAdapter.notifyItemChanged(pos)
        // Atualiza a contagem de favoritos sem perder o foco atual.
        val all = PlaylistRepo.channels
        val groups = mutableListOf<Pair<String, Int>>(FAVS to all.count { it.url in favs }, ALL to all.size)
        all.groupingBy { it.group }.eachCount().forEach { (g, n) -> groups += g to n }
        groupAdapter.submit(groups, currentGroup)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
