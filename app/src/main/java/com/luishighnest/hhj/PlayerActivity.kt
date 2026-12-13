package com.luishighnest.hhj

import android.os.Bundle
import android.util.Base64
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.MediaDrmCallback
import androidx.media3.exoplayer.drm.ExoMediaDrm
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import android.net.Uri
import android.widget.Toast
import java.util.UUID

@UnstableApi
class PlayerActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_URL = "url"
        const val EXTRA_LICENSE_URL = "license_url"
        const val EXTRA_KID = "kid"
        const val EXTRA_KEY = "key"
        const val EXTRA_HEADERS = "headers"
    }

    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        title = intent.getStringExtra(EXTRA_NAME).orEmpty()

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val licenseUrl = intent.getStringExtra(EXTRA_LICENSE_URL)
        val kid = intent.getStringExtra(EXTRA_KID)
        val key = intent.getStringExtra(EXTRA_KEY)
        val headers = intent.getSerializableExtra(EXTRA_HEADERS)
            ?.let { it as? HashMap<*, *> }
            ?.mapNotNull { (name, value) ->
                if (name is String && value is String) name to value else null
            }
            ?.toMap()
            .orEmpty()

        val httpDataSource = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)

        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(url))
        if (!licenseUrl.isNullOrBlank()) {
            val drmBuilder = MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID)
                .setLicenseUri(Uri.parse(licenseUrl))
                .setLicenseRequestHeaders(headers)
                .setMultiSession(true)
            mediaItemBuilder.setDrmConfiguration(drmBuilder.build())
        }
        val mediaItem = mediaItemBuilder.build()

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSource)

        if (!kid.isNullOrBlank() && !key.isNullOrBlank()) {
            val callback = ClearKeyMediaDrmCallback(kid, key)
            val drmManager = DefaultDrmSessionManager.Builder(this)
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .build(callback)
            val drmProvider = DrmSessionManagerProvider { drmManager }
            mediaSourceFactory.setDrmSessionManagerProvider(drmProvider)

            val drmBuilder = MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID)
                .setLicenseRequestHeaders(headers)
                .setMultiSession(true)
            val clearKeyItem = mediaItemBuilder.setDrmConfiguration(drmBuilder.build()).build()
            startPlayer(mediaSourceFactory, clearKeyItem)
        } else {
            startPlayer(mediaSourceFactory, mediaItem)
        }
    }

    private fun startPlayer(
        mediaSourceFactory: DefaultMediaSourceFactory,
        mediaItem: MediaItem
    ) {
        val playerView = findViewById<PlayerView>(R.id.playerView)
        val exoPlayer = ExoPlayer.Builder(this)
            .setRenderersFactory(DefaultRenderersFactory(this))
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(this@PlayerActivity, error.message ?: "Errore di riproduzione", Toast.LENGTH_LONG).show()
            }
        })
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.play()
        playerView.player = exoPlayer
        player = exoPlayer
    }

    override fun onStart() {
        super.onStart()
        player?.play()
    }

    override fun onStop() {
        player?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        playerViewSafe()?.player = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun playerViewSafe(): PlayerView? =
        findViewById(R.id.playerView)
}

@UnstableApi
private class ClearKeyMediaDrmCallback(
    private val kid: String,
    private val key: String
) : MediaDrmCallback {
    override fun executeKeyRequest(
        uuid: UUID,
        request: ExoMediaDrm.KeyRequest
    ): ByteArray {
        val licenseJson =
            """{"keys":[{"kty":"oct","k":"${key.toBase64Url()}","kid":"${kid.toBase64Url()}"}],"type":"temporary"}"""
        return licenseJson.toByteArray(Charsets.UTF_8)
    }

    override fun executeProvisionRequest(
        uuid: UUID,
        request: ExoMediaDrm.ProvisionRequest
    ): ByteArray {
        throw UnsupportedOperationException("ClearKey does not require provisioning")
    }
}

private fun String.toBase64Url(): String {
    val normalized = trim().removePrefix("0x").replace("-", "").replace("_", "")
    val bytes = if (matches(Regex("^[0-9A-Fa-f]+$"))) {
        if (length % 2 != 0) "0$this".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        else chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    } else {
        val padded = if (length % 4 == 0) this else this + "=".repeat(4 - length % 4)
        Base64.decode(padded, Base64.NO_WRAP or Base64.URL_SAFE)
    }
    return Base64.encodeToString(bytes, Base64.NO_PADDING or Base64.NO_WRAP or Base64.URL_SAFE)
}
