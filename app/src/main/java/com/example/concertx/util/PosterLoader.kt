package com.example.concertx.util

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import com.example.concertx.R
import java.io.IOException
import java.util.concurrent.Executors

object PosterLoader {

    private const val POSTER_DIRECTORY = "posters"
    private const val POSTER_EXTENSION = ".jpg"
    private const val MAX_DIMENSION = 720

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 16).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(imageView: ImageView, imageName: String) {
        imageView.tag = imageName
        cache.get(imageName)?.let { cached ->
            imageView.setImageBitmap(cached)
            return
        }
        imageView.setImageResource(R.drawable.poster_placeholder)
        if (imageName.isBlank()) return
        val assets = imageView.context.applicationContext.assets
        executor.execute {
            val bitmap = decode(assets, imageName) ?: return@execute
            cache.put(imageName, bitmap)
            mainHandler.post {
                if (imageView.tag == imageName) imageView.setImageBitmap(bitmap)
            }
        }
    }

    private fun decode(assets: AssetManager, imageName: String): Bitmap? {
        val path = "$POSTER_DIRECTORY/$imageName$POSTER_EXTENSION"
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_DIMENSION) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: IOException) {
            null
        }
    }
}
