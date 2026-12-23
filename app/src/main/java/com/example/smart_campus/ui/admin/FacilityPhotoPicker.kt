package com.example.smart_campus.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.ui.FacilityPhoto
import com.example.smart_campus.utils.PreparedPhoto
import com.example.smart_campus.utils.prepareFacilityPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Stable
internal class PhotoDraft {
    var selection by mutableStateOf<PreparedPhoto?>(null)
    var remove by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var failed by mutableStateOf(false)
}

@Composable
internal fun FacilityPhotoPicker(initial: AdminFacility?, draft: PhotoDraft) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            draft.busy = true
            draft.failed = false
            try {
                draft.selection = prepareFacilityPhoto(resolver, uri)
                draft.remove = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                draft.failed = true
            } finally {
                draft.busy = false
            }
        }
    }
    val preview = draft.selection?.preview
    val stored = initial?.photoVersion != null && !draft.remove
    val hasPhoto = preview != null || stored
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FacilityFieldLabel("Facility photo")
            Spacer(Modifier.weight(1f))
            Text("Optional", fontSize = 11.sp, color = AdminColors.Muted)
        }
        if (hasPhoto) {
            val shape = Modifier.fillMaxWidth().height(145.dp).clip(RoundedCornerShape(12.dp))
                .background(AdminColors.Background)
            if (preview != null) {
                Image(preview.asImageBitmap(), "Selected facility photo", shape, contentScale = ContentScale.Crop)
            } else if (initial != null) {
                FacilityPhoto(initial.id, initial.photoVersion, initial.name, shape) {
                    CampusVectorIcon(CampusIconType.BUILDING, AdminColors.Teal, Modifier.size(36.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                enabled = !draft.busy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminColors.Blue),
            ) {
                if (draft.busy) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                else Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(when {
                    draft.busy -> "Preparing photo…"
                    hasPhoto -> "Change photo"
                    else -> "Choose photo"
                }, fontSize = 12.sp)
            }
            if (hasPhoto || draft.remove) {
                TextButton(enabled = !draft.busy, onClick = {
                    draft.selection = null
                    draft.remove = !draft.remove && initial?.photoVersion != null
                    draft.failed = false
                }) {
                    Text(if (draft.remove) "Undo" else "Remove",
                        color = if (draft.remove) AdminColors.Blue else AdminColors.Red, fontSize = 12.sp)
                }
            }
        }
        if (draft.failed) {
            Text("Could not read this photo. Choose another image.", color = AdminColors.Red, fontSize = 12.sp)
        } else if (draft.remove) {
            Text("The photo will be removed when you save.", color = AdminColors.Muted, fontSize = 12.sp)
        }
    }
}
