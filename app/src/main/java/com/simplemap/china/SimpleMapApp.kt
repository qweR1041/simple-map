package com.simplemap.china

import android.app.Application
import org.osmdroid.config.Configuration
import java.io.File

class SimpleMapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val config = Configuration.getInstance()
        config.userAgentValue = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 SimpleMapChina/1.0"
        config.osmdroidBasePath = File(cacheDir, "osmdroid")
        config.osmdroidTileCache = File(cacheDir, "osmdroid/tiles_v3")
        config.tileFileSystemCacheMaxBytes = 64L * 1024L * 1024L
        config.tileFileSystemCacheTrimBytes = 48L * 1024L * 1024L
    }
}
