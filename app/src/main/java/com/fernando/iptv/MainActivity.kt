package com.fernando.iptv

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class MainActivity : AppCompatActivity() {

    private lateinit var grid: RecyclerView
    private lateinit var categories: RecyclerView
    private lateinit var status: TextView
    private lateinit var channelAdapter: ChannelAdapter
    private lateinit var categoryAdapter: CategoryAdapter

    private var allChannels: List<Channel> = emptyList()

    private val prefs by lazy { getSharedPreferences("config", MODE_PRIVATE) }
    private val http by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val openFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                }
                saveSource(uri.toString())
                loadPlaylist(uri.toString())
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        grid = findViewById(R.id.channelGrid)
        categories = findViewById(R.id.categoryList)
        status = findViewById(R.id.statusText)

        channelAdapter = ChannelAdapter { index -> openPlayer(index) }
        grid.layoutManager = GridLayoutManager(this, 6)
        grid.adapter = channelAdapter

        categoryAdapter = CategoryAdapter { group -> applyFilter(group) }
        categories.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        categories.adapter = categoryAdapter

        findViewById<Button>(R.id.btnUrl).setOnClickListener { askForUrl() }
        findViewById<Button>(R.id.btnFile).setOnClickListener { pickFile() }
        findViewById<Button>(R.id.btnReload).setOnClickListener {
            loadPlaylist(currentSource())
        }

        loadPlaylist(currentSource())
    }

    private fun openPlayer(index: Int) {
        ChannelStore.channels = channelAdapter.items
        val intent = Intent(this, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_INDEX, index)
        startActivity(intent)
    }

    private fun applyFilter(group: String) {
        val list = if (group == ALL) allChannels else allChannels.filter { it.group == group }
        channelAdapter.submit(list)
        categoryAdapter.selected = group
        grid.scrollToPosition(0)
    }

    private fun loadPlaylist(source: String) {
        showStatus(getString(R.string.loading))
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { M3uParser.parse(readSource(source)) }
            }
            result.onSuccess { list ->
                if (list.isEmpty()) {
                    showStatus(getString(R.string.no_channels))
                } else {
                    allChannels = list
                    val groups = listOf(ALL) + list.map { it.group }.distinct().sorted()
                    categoryAdapter.submit(groups)
                    applyFilter(ALL)
                    status.visibility = View.GONE
                    grid.post { grid.getChildAt(0)?.requestFocus() }
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.loaded, list.size),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.onFailure { error ->
                showStatus(getString(R.string.load_error, error.message ?: "desconocido"))
            }
        }
    }

    private fun currentSource(): String = prefs.getString(KEY_SOURCE, null) ?: BUILT_IN

    private fun readSource(source: String): String {
        if (source == BUILT_IN) {
            return assets.open("canales.m3u").bufferedReader().use { it.readText() }
        }
        return if (source.startsWith("http://") || source.startsWith("https://")) {
            val request = Request.Builder()
                .url(source)
                .header("User-Agent", USER_AGENT)
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.string() ?: ""
            }
        } else {
            contentResolver.openInputStream(Uri.parse(source))
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: throw IOException("no se pudo abrir el archivo")
        }
    }

    private fun askForUrl() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            hint = "https://..."
            setSingleLine()
            val saved = prefs.getString(KEY_SOURCE, null)
            if (saved != null && saved.startsWith("http")) setText(saved)
        }
        val container = FrameLayout(this).apply {
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.url_title)
            .setView(container)
            .setPositiveButton(R.string.load) { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    saveSource(url)
                    loadPlaylist(url)
                } else {
                    Toast.makeText(this, R.string.bad_url, Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton(R.string.use_builtin) { _, _ ->
                saveSource(BUILT_IN)
                loadPlaylist(BUILT_IN)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickFile() {
        try {
            openFile.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_LONG).show()
        }
    }

    private fun saveSource(source: String) {
        prefs.edit().putString(KEY_SOURCE, source).apply()
    }

    private fun showStatus(message: String) {
        status.text = message
        status.visibility = View.VISIBLE
    }

    companion object {
        private const val KEY_SOURCE = "playlist_source"
        private const val ALL = "Todos"
        private const val BUILT_IN = "builtin"
    }
}
