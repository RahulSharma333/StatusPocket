package com.rahulsharma.statuspocket

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import com.google.firebase.crashlytics.FirebaseCrashlytics

class StatusPocketApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        // Lets crash reports be filtered by build type in the Firebase console.
        FirebaseCrashlytics.getInstance().setCustomKey("build_type", BuildConfig.BUILD_TYPE)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                // Video thumbnails in the grid.
                add(VideoFrameDecoder.Factory())
                // Animated GIF statuses.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}
