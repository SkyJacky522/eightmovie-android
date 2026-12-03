package com.eightmovie.app

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.eightmovie.app.data.network.EightMovieClient
import java.io.PrintWriter
import java.io.StringWriter

class EightMovieApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        EightMovieClient.init(this)
        installCrashRecorder()
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                getSharedPreferences("eightmovie_crash", Context.MODE_PRIVATE)
                    .edit()
                    .putString("last_crash", sw.toString().take(3000))
                    .commit()
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(EightMovieClient.httpClient)
            .crossfade(true)
            .build()
    }
}
