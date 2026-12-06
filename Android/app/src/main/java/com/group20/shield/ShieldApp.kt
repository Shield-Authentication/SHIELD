package com.group20.shield

import android.app.Application

class ShieldApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Account authority and durable content live on the SHIELD server.
        listOf("exports", "camera", "picked").forEach { name ->
            java.io.File(cacheDir, name).listFiles()?.forEach { file -> file.deleteRecursively() }
        }
    }
}
