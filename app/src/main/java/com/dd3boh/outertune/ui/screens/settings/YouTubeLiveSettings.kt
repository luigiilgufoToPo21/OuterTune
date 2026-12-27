/*
 * Experimental YouTube Music live prototype.
 * Restores a minimal login + on-demand stream playback path on top of the local-first `lite` tree.
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.ui.screens.settings

import android.annotation.SuppressLint
import android.net.ConnectivityManager
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.edit
import com.dd3boh.outertune.LocalPlayerConnection
import com.dd3boh.outertune.constants.AudioQuality
import com.dd3boh.outertune.constants.AudioQualityKey
import com.dd3boh.outertune.constants.YouTubeDataSyncIdKey
import com.dd3boh.outertune.constants.YouTubeInnerTubeCookieKey
import com.dd3boh.outertune.constants.YouTubeVisitorDataKey
import com.dd3boh.outertune.extensions.toEnum
import com.dd3boh.outertune.models.MediaMetadata
import com.dd3boh.outertune.playback.queues.ListQueue
import com.dd3boh.outertune.utils.YTPlayerUtils
import com.dd3boh.outertune.utils.dataStore
import com.dd3boh.outertune.utils.get
import com.dd3boh.outertune.utils.rememberPreference
import com.zionhuang.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val YT_LIVE_TAG = "YouTubeLive"

private fun extractVideoId(input: String): String? {
    val s = input.trim()
    if (s.isEmpty()) return null
    val patterns = listOf(
        Regex("""[?&]v=([A-Za-z0-9_-]{11})"""),
        Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
        Regex("""/shorts/([A-Za-z0-9_-]{11})"""),
    )
    patterns.forEach { regex ->
        regex.find(s)?.let { return it.groupValues[1] }
    }
    return if (Regex("""^[A-Za-z0-9_-]{11}$""").matches(s)) s else null
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeLiveSection() {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val cookie by rememberPreference(YouTubeInnerTubeCookieKey, "")
    val visitorData by rememberPreference(YouTubeVisitorDataKey, "")
    val dataSyncId by rememberPreference(YouTubeDataSyncIdKey, "")

    var showLogin by remember { mutableStateOf(false) }
    var videoInput by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    // Keep the InnerTube client in sync with the saved credentials
    LaunchedEffect(cookie, visitorData, dataSyncId) {
        if (cookie.isNotBlank()) {
            try {
                YouTube.cookie = cookie
            } catch (e: Exception) {
                Log.w(YT_LIVE_TAG, "Could not parse cookie", e)
            }
        }
        if (visitorData.isNotBlank()) YouTube.visitorData = visitorData
        if (dataSyncId.isNotBlank()) YouTube.dataSyncId = dataSyncId
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("YouTube Music (live, experimental)")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (cookie.isNotBlank()) "Account: logged in (InnerTube cookie saved)"
            else "Account: not logged in"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { showLogin = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (cookie.isNotBlank()) "Log in again / change account" else "Log in with Google")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("Play a YouTube Music track")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = videoInput,
            onValueChange = { videoInput = it },
            label = { Text("Video ID or YouTube URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val pc = playerConnection
                if (pc == null) {
                    status = "Player not connected"
                    return@Button
                }
                val videoId = extractVideoId(videoInput)
                if (videoId == null) {
                    status = "Enter a valid video ID or URL"
                    return@Button
                }
                busy = true
                status = "Resolving stream…"
                scope.launch {
                    try {
                        val metadata = withContext(Dispatchers.IO) {
                            val audioQuality = context.dataStore
                                .get(AudioQualityKey, AudioQuality.AUTO.name)
                                .toEnum(AudioQuality.AUTO)
                            val playbackData = YTPlayerUtils.playerResponseForPlayback(
                                videoId = videoId,
                                audioQuality = audioQuality,
                                connectivityManager = context.getSystemService(ConnectivityManager::class.java)!!
                            ).getOrThrow()
                            val details = playbackData.videoDetails
                            val meta = MediaMetadata(
                                id = videoId,
                                title = details?.title ?: "YouTube stream",
                                artists = listOf(
                                    MediaMetadata.Artist(
                                        id = null,
                                        name = details?.author ?: "YouTube"
                                    )
                                ),
                                duration = details?.lengthSeconds?.toIntOrNull() ?: 0,
                                genre = null,
                                isLocal = false,
                                localPath = null,
                            )
                            // MusicService expects the song to exist in the database for events/FKs
                            pc.database.insert(meta)
                            meta
                        }
                        pc.playQueue(ListQueue(title = "YouTube Music", items = listOf(metadata)))
                        status = "Playing: ${metadata.title}"
                    } catch (e: Exception) {
                        Log.e(YT_LIVE_TAG, "Playback failed", e)
                        status = "Error: ${e.message ?: e.javaClass.simpleName}"
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Working…" else "Play stream")
        }
        if (status.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(status)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showLogin) {
        Dialog(
            onDismissRequest = { showLogin = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            val webView = this
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(webView, true)
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    view.loadUrl(
                                        "javascript:Android.onRetrieveVisitorData(" +
                                            "(window.yt && window.yt.config_) ? window.yt.config_.VISITOR_DATA : null)"
                                    )
                                    view.loadUrl(
                                        "javascript:Android.onRetrieveDataSyncId(" +
                                            "(window.yt && window.yt.config_) ? window.yt.config_.DATASYNC_ID : null)"
                                    )
                                    if (url?.startsWith("https://music.youtube.com") == true) {
                                        val c = CookieManager.getInstance().getCookie(url)
                                        if (!c.isNullOrBlank()) {
                                            try {
                                                YouTube.cookie = c
                                            } catch (e: Exception) {
                                                Log.w(YT_LIVE_TAG, "Could not parse cookie", e)
                                            }
                                            scope.launch {
                                                context.dataStore.edit { prefs ->
                                                    prefs[YouTubeInnerTubeCookieKey] = c
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            addJavascriptInterface(object {
                                @JavascriptInterface
                                fun onRetrieveVisitorData(newVisitorData: String?) {
                                    if (!newVisitorData.isNullOrBlank() && newVisitorData != "null") {
                                        val value = newVisitorData.substringBefore("||")
                                        YouTube.visitorData = value
                                        scope.launch {
                                            context.dataStore.edit { prefs ->
                                                prefs[YouTubeVisitorDataKey] = value
                                            }
                                        }
                                    }
                                }

                                @JavascriptInterface
                                fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                    if (!newDataSyncId.isNullOrBlank() && newDataSyncId != "null") {
                                        val value = newDataSyncId.substringBefore("||")
                                        YouTube.dataSyncId = value
                                        scope.launch {
                                            context.dataStore.edit { prefs ->
                                                prefs[YouTubeDataSyncIdKey] = value
                                            }
                                        }
                                    }
                                }
                            }, "Android")
                            loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                        }
                    }
                )
                OutlinedButton(
                    onClick = { showLogin = false },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}
