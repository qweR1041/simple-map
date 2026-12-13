package com.simplemap.china

import android.app.Application
import org.osmdroid.config.Configuration
import java.io.File

class SimpleMapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val config = Configuration.getInstance()
        config.userAgentValue = "SimpleMapChina/1.0 (${packageName})"
        config.osmdroidBasePath = File(cacheDir, "osmdroid")
        config.osmdroidTileCache = File(cacheDir, "osmdroid/tiles_v2")
        // Keep tile cache lean (64 MB) and fast
        config.tileFileSystemCacheMaxBytes = 64L * 1024L * 1024L
        config.tileFileSystemCacheTrimBytes = 48L * 1024L * 1024L
    }
}
