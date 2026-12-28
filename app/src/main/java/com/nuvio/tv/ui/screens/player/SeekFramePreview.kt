package com.nuvio.tv.ui.screens.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.nuvio.tv.core.runtime.DeviceMemoryProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// A rolling in-memory strip of frames already displayed by the TV. No secondary decoder.
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun rememberSeekFrames(vm: PlayerViewModel, state: PlayerUiState): Map<Long, Bitmap> {
    if (DeviceMemoryProfile.isLowRam || state.isLive || state.currentStreamUrl.isNullOrBlank()) return emptyMap()
    val frames = remember(state.currentStreamUrl) { linkedMapOf<Long, Bitmap>() }
    LaunchedEffect(state.currentStreamUrl, state.isPlaying, state.showSeekOverlay) {
        if (!state.isPlaying || state.showSeekOverlay) return@LaunchedEffect
        val main = Handler(Looper.getMainLooper())
        while (isActive) {
            delay(5_000)
            val player = vm.exoPlayer ?: continue
            if (!player.isPlaying || player.currentMediaItem?.localConfiguration?.drmConfiguration != null ||
                player.videoFormat?.drmInitData != null) continue
            val view = vm.controller.exoPlayerView?.videoSurfaceView as? SurfaceView ?: continue
            if (!view.holder.surface.isValid) continue
            val slot = player.currentPosition / 10_000L
            if (slot in frames) continue
            val preview = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
            try {
                PixelCopy.request(view, preview, { status ->
                    if (status == PixelCopy.SUCCESS && isActive) {
                        if (frames.size >= 48) frames.remove(frames.keys.first())
                        frames[slot] = preview
                    } else preview.recycle()
                }, main)
            } catch (_: IllegalArgumentException) {
                preview.recycle()
            }
        }
    }
    return frames
}

@Composable
internal fun SeekFramePreview(frames: Map<Long, Bitmap>, position: Long) {
    val frame = frames[position / 10_000L] ?: return
    val shape = RoundedCornerShape(12.dp)
    Image(frame.asImageBitmap(), contentDescription = null,
        modifier = Modifier.size(160.dp, 90.dp).clip(shape).border(1.dp, Color.White, shape))
}
