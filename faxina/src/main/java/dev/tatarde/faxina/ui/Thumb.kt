package dev.tatarde.faxina.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.KeyboardVoice
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.video.VideoFrameDecoder
import dev.tatarde.common.Muted
import dev.tatarde.common.Surface2
import dev.tatarde.faxina.domain.FileInfo
import dev.tatarde.faxina.domain.Kind
import java.io.File

@Composable
fun rememberLoader(): ImageLoader {
    val ctx = LocalContext.current
    return remember { ImageLoader.Builder(ctx).components { add(VideoFrameDecoder.Factory()) }.build() }
}

@Composable
fun Thumb(f: FileInfo, loader: ImageLoader, size: Dp, modifier: Modifier = Modifier) {
    val m = modifier.size(size).clip(RoundedCornerShape(10)).background(Surface2)
    when (f.kind) {
        Kind.IMAGE, Kind.VIDEO -> AsyncImage(
            model = File(f.path), imageLoader = loader, contentDescription = f.name,
            contentScale = ContentScale.Crop, modifier = m,
        )
        else -> Box(m, contentAlignment = Alignment.Center) {
            val icon = when (f.kind) {
                Kind.AUDIO -> Icons.Outlined.AudioFile
                Kind.VOICE -> Icons.Outlined.KeyboardVoice
                Kind.DOC -> Icons.Outlined.Description
                Kind.APK -> Icons.Outlined.Android
                Kind.ARCHIVE -> Icons.Outlined.Archive
                else -> Icons.Outlined.InsertDriveFile
            }
            Icon(icon, null, tint = Muted)
        }
    }
}
