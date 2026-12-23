package com.example.smart_campus.utils

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_SIDE = 1280
private const val MAX_BYTES = 1024 * 1024

internal class PreparedPhoto(val preview: Bitmap, val base64: String)

// Only the selected content URI is read. The picker grant is not needed after preparation.
internal suspend fun prepareFacilityPhoto(resolver: ContentResolver, uri: Uri): PreparedPhoto =
    withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val (width, height) = info.size.let { it.width to it.height }
                val longest = maxOf(width, height)
                if (longest > MAX_SIDE) decoder.setTargetSize(
                    (width.toLong() * MAX_SIDE / longest).toInt().coerceAtLeast(1),
                    (height.toLong() * MAX_SIDE / longest).toInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            decodeLegacy(resolver, uri)
        }
        val output = ByteArrayOutputStream()
        for (quality in listOf(88, 78, 65, 50)) {
            output.reset()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
            if (output.size() in 1..MAX_BYTES) {
                return@withContext PreparedPhoto(bitmap, Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
            }
        }
        error("Photo is too large")
    }

// API 24–27: sample before allocation and honor the camera orientation, including mirrored photos.
private fun decodeLegacy(resolver: ContentResolver, uri: Uri): Bitmap {
    fun stream() = requireNotNull(resolver.openInputStream(uri))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    stream().use { BitmapFactory.decodeStream(it, null, options) }
    val longest = maxOf(options.outWidth, options.outHeight)
    require(longest in 1..65535)
    options.inJustDecodeBounds = false
    while (longest / options.inSampleSize >= MAX_SIDE * 2) options.inSampleSize *= 2
    val exif = stream().use { ExifInterface(it) }
    val bitmap = requireNotNull(stream().use { BitmapFactory.decodeStream(it, null, options) })
    val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height))
    val matrix = Matrix().apply {
        setScale(if (exif.isFlipped) -scale else scale, scale)
        postRotate(exif.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
