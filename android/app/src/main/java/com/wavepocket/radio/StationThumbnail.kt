package com.wavepocket.radio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_THUMBNAIL_BYTES = 2 * 1024 * 1024
private const val MAX_THUMBNAIL_PIXELS = 4_000_000
private const val THUMBNAIL_TIMEOUT_MS = 5_000

@Composable
internal fun StationThumbnail(uri: String, modifier: Modifier = Modifier, fallbackTint: Color) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    val targetPx = (36.dp * context.resources.displayMetrics.density).value.toInt().coerceAtLeast(1)

    LaunchedEffect(uri) {
        bitmap = null
        if (!isSafeStationThumbnailReference(uri) || uri.isBlank()) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) { loadStationThumbnail(uri.trim(), targetPx) }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Filled.Radio, contentDescription = null, tint = fallbackTint, modifier = Modifier.fillMaxSize(0.5f))
        }
    }
}

private suspend fun loadStationThumbnail(uri: String, targetPx: Int): Bitmap? {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(uri).openConnection() as HttpURLConnection).apply {
            connectTimeout = THUMBNAIL_TIMEOUT_MS
            readTimeout = THUMBNAIL_TIMEOUT_MS
            instanceFollowRedirects = false
            requestMethod = "GET"
            setRequestProperty("Accept", "image/*")
        }
        connection.connect()
        if (connection.responseCode !in 200..299) return null
        val declaredLength = connection.contentLengthLong
        if (declaredLength > MAX_THUMBNAIL_BYTES) return null
        val bytes = connection.inputStream.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                if (!currentCoroutineContext().isActive) return null
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_THUMBNAIL_BYTES) return null
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth.toLong() * bounds.outHeight > MAX_THUMBNAIL_PIXELS) return null
        var sample = 1
        while (bounds.outWidth / sample > targetPx * 4 || bounds.outHeight / sample > targetPx * 4) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
