package com.luishighnest.hhj

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class MainActivity : AppCompatActivity() {
    private val channels = mutableListOf<Channel>()
    private val client = OkHttpClient()

    private val openPlaylist = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { loadLocalPlaylist(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val status = findViewById<TextView>(R.id.statusText)
        val list = findViewById<RecyclerView>(R.id.channelList)
        val adapter = ChannelAdapter(channels) { channel ->
            startActivity(
                Intent(this, PlayerActivity::class.java)
                    .putExtra(PlayerActivity.EXTRA_NAME, channel.name)
                    .putExtra(PlayerActivity.EXTRA_URL, channel.url)
                    .putExtra(PlayerActivity.EXTRA_LICENSE_URL, channel.licenseUrl)
                    .putExtra(PlayerActivity.EXTRA_KID, channel.kid)
                    .putExtra(PlayerActivity.EXTRA_KEY, channel.key)
                    .putExtra(PlayerActivity.EXTRA_HEADERS, HashMap(channel.headers))
            )
        }
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        findViewById<Button>(R.id.openPlaylistButton).setOnClickListener {
            openPlaylist.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain"))
        }
        findViewById<Button>(R.id.loadUrlButton).setOnClickListener {
            val input = EditText(this)
            input.hint = "https://example.com/playlist.m3u"
            AlertDialog.Builder(this)
                .setTitle("Carica playlist")
                .setView(input)
                .setPositiveButton("Carica") { _, _ -> loadRemotePlaylist(input.text.toString()) }
                .setNegativeButton("Annulla", null)
                .show()
        }
    }

    private fun loadLocalPlaylist(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            updatePlaylist(text)
        }
    }

    private fun loadRemotePlaylist(url: String) {
        if (url.isBlank()) return
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    response.body?.string().orEmpty()
                }
            }.onSuccess { updatePlaylist(it) }
                .onFailure { updateStatus("Errore: ${it.message}") }
        }
    }

    private suspend fun updatePlaylist(text: String) {
        val parsed = M3uParser.parse(text)
        withContext(Dispatchers.Main) {
            channels.clear()
            channels.addAll(parsed)
            findViewById<RecyclerView>(R.id.channelList).adapter?.notifyDataSetChanged()
            updateStatus("${parsed.size} canali caricati")
        }
    }

    private suspend fun updateStatus(message: String) {
        withContext(Dispatchers.Main) {
            findViewById<TextView>(R.id.statusText).text = message
        }
    }
}
