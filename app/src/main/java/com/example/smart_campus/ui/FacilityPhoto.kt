package com.example.smart_campus.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.smart_campus.data.repository.FacilityPhotoLoader

internal val LocalFacilityPhotos = staticCompositionLocalOf<FacilityPhotoLoader?> { null }

@Composable
internal fun FacilityPhoto(
    id: String,
    version: String?,
    name: String,
    modifier: Modifier,
    thumbnail: Boolean = false,
    placeholder: @Composable () -> Unit,
) {
    val loader = LocalFacilityPhotos.current
    Box(modifier, contentAlignment = Alignment.Center) {
        key(id, version, thumbnail, loader) {
            val image by produceState<Bitmap?>(null) {
                if (loader != null && version != null) value = loader.load(id, version, thumbnail)
            }
            val bitmap = image
            if (bitmap == null) placeholder()
            else Image(bitmap.asImageBitmap(), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
