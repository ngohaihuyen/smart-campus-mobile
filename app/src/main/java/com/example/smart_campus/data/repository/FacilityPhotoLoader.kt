package com.example.smart_campus.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.smart_campus.model.network.ApiService
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// One memory cache per signed-in graph. Only fetch a version when its card is visible.
internal class FacilityPhotoLoader(private val api: ApiService) {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    suspend fun load(id: String, version: String, thumbnail: Boolean): Bitmap? {
        val size = if (thumbnail) "thumbnail" else "cover"
        val key = "$id/$version/$size"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val response = api.getFacilityPhoto(id, version, size)
                response.errorBody()?.close()
                response.body()?.use { body ->
                    val source = body.source()
                    if (body.contentType()?.subtype != "jpeg" || source.request(4L * 1024 * 1024 + 1)) return@use null
                    val bytes = source.readByteArray()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth !in 1..1280 || bounds.outHeight !in 1..1280) return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { cache.put(key, it) }
                }
            } catch (_: IOException) {
                null // A missing photo should not interrupt booking.
            }
        }
    }
}
