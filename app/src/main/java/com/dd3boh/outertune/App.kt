/*
 * Copyright (C) 2024 z-huang/InnerTune
 * Copyright (C) 2025 OuterTune Project
 *
 * SPDX-License-Identifier: GPL-3.0
 *
 * For any other attributions, refer to the git commit history
 */

package com.dd3boh.outertune

import android.app.Application
import android.util.Log
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import com.dd3boh.outertune.constants.YouTubeDataSyncIdKey
import com.dd3boh.outertune.constants.YouTubeInnerTubeCookieKey
import com.dd3boh.outertune.constants.YouTubeVisitorDataKey
import com.dd3boh.outertune.utils.CoilBitmapLoader
import com.dd3boh.outertune.utils.LocalArtworkPathKeyer
import com.dd3boh.outertune.utils.dataStore
import com.zionhuang.innertube.YouTube
import com.zionhuang.innertube.models.YouTubeLocale
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory {
    private val TAG = App::class.simpleName.toString()

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            System.setProperty("kotlinx.coroutines.debug", "on")
        }

        instance = this

        // Experimental YouTube Music live support
        val locale = Locale.getDefault()
        YouTube.locale = YouTubeLocale(
            gl = locale.country.ifEmpty { "US" },
            hl = locale.language.ifEmpty { "en" }
        )
        YouTube.useLoginForBrowse = true

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val settings = dataStore.data.first()
            settings[YouTubeVisitorDataKey]?.takeIf { it.isNotBlank() }?.let {
                YouTube.visitorData = it
            }
            settings[YouTubeDataSyncIdKey]?.takeIf { it.isNotBlank() }?.let {
                YouTube.dataSyncId = it
            }
            settings[YouTubeInnerTubeCookieKey]?.takeIf { it.isNotBlank() }?.let {
                try {
                    YouTube.cookie = it
                } catch (e: Exception) {
                    Log.e(TAG, "Could not parse saved InnerTube cookie", e)
                }
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {

        return ImageLoader.Builder(this)
            .components {
                add(CoilBitmapLoader.Factory(this@App))
                add(LocalArtworkPathKeyer())
            }
            .crossfade(true)
            .allowHardware(false)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.3)
                    .build()
            }
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }

    companion object {
        lateinit var instance: App
            private set
    }
}