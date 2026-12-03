package com.eightmovie.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.eightmovie.app.data.network.EightMovieClient

class EightMovieApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        EightMovieClient.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(EightMovieClient.httpClient)
            .crossfade(true)
            .build()
    }
}
