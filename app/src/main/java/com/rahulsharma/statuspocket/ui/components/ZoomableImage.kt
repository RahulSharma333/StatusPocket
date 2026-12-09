package com.rahulsharma.statuspocket.ui.components

import android.net.Uri
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/**
 * Full-screen photo with pinch to zoom (1x–5x), drag to move while zoomed and double tap to zoom
 * in or out. At 1x, one-finger swipes are left for the pager, so swiping between statuses still works.
 *
 * @param isCurrentPage when this becomes false the zoom resets, so a page you come back to starts at 1x.
 * @param onZoomChanged true while zoomed in; the caller turns off pager swiping then.
 * @param onTap single tap (shows or hides the top bar).
 */
@Composable
fun ZoomableImage(
    uri: Uri,
    contentDescription: String?,
    isCurrentPage: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(MIN_SCALE) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    fun clamp(value: Offset, atScale: Float): Offset {
        val maxX = size.width * (atScale - 1f) / 2f
        val maxY = size.height * (atScale - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    fun update(newScale: Float, newOffset: Offset) {
        val wasZoomed = scale > MIN_SCALE
        scale = newScale.coerceIn(MIN_SCALE, MAX_SCALE)
        offset = if (scale <= MIN_SCALE) Offset.Zero else clamp(newOffset, scale)
        val isZoomed = scale > MIN_SCALE
        if (wasZoomed != isZoomed) onZoomChanged(isZoomed)
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) update(MIN_SCALE, Offset.Zero)
    }

    AsyncImage(
        model = uri,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        val startScale = scale
                        val startOffset = offset
                        val targetScale = if (scale > MIN_SCALE) MIN_SCALE else DOUBLE_TAP_SCALE
                        // Zoom in towards the tapped point.
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val targetOffset = if (targetScale > MIN_SCALE) {
                            (center - tap) * (targetScale - 1f)
                        } else {
                            Offset.Zero
                        }
                        scope.launch {
                            animate(0f, 1f) { t, _ ->
                                update(
                                    startScale + (targetScale - startScale) * t,
                                    startOffset + (targetOffset - startOffset) * t
                                )
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        // Two fingers always zoom. One finger only moves the photo when zoomed in;
                        // otherwise the swipe goes to the pager.
                        if (fingers > 1 || scale > MIN_SCALE) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            val appliedZoom = if (scale == 0f) 1f else newScale / scale
                            // Keep the point between the fingers under the fingers while zooming.
                            val newOffset = if (centroid == Offset.Unspecified) {
                                offset + pan
                            } else {
                                offset + (centroid - center - offset) * (1f - appliedZoom) + pan
                            }
                            update(newScale, newOffset)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}
