package com.drnitz.youcan.core.util

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thread-safe in-memory LRU cache for launcher icons decoded on [Dispatchers.IO].
 */
object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(120)
    private val missing = mutableSetOf<String>()

    fun get(pkg: String): ImageBitmap? = synchronized(this) { cache.get(pkg) }
    fun isMissing(pkg: String): Boolean = synchronized(this) { missing.contains(pkg) }

    fun put(pkg: String, bitmap: ImageBitmap) {
        synchronized(this) {
            missing.remove(pkg)
            cache.put(pkg, bitmap)
        }
    }

    fun markMissing(pkg: String) {
        synchronized(this) { missing.add(pkg) }
    }
}

/**
 * Loads and caches an application icon off the main thread, returning `null` until ready or missing.
 */
@Composable
fun rememberAppIconBitmap(
    packageName: String,
    iconSizePx: Int = 96
): ImageBitmap? {
    val context = LocalContext.current
    val cachedInitial = remember(packageName) { AppIconCache.get(packageName) }
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = cachedInitial,
        key1 = packageName,
        key2 = iconSizePx
    ) {
        if (value != null || AppIconCache.isMissing(packageName)) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawable.toBitmap(width = iconSizePx, height = iconSizePx).asImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            AppIconCache.put(packageName, loaded)
            value = loaded
        } else {
            AppIconCache.markMissing(packageName)
        }
    }
    return iconBitmap
}
