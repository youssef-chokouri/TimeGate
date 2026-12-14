package com.timegate.app.feature.common

import android.content.pm.PackageManager
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap

private const val ICON_PX = 144
private const val CORNER = 0.28f

/** The app's launcher icon; empty space if the app is gone. */
@Composable
fun AppIcon(packageName: String, size: Dp = 40.dp) {
    val manager = LocalContext.current.packageManager
    // ponytail: drawn on the main thread for each visible row, cache in AppCatalog if scrolling stutters.
    val icon = remember(packageName) { loadIcon(manager, packageName) }
    if (icon == null) {
        Spacer(Modifier.size(size))
    } else {
        Image(icon, contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(size * CORNER)))
    }
}

private fun loadIcon(manager: PackageManager, packageName: String): ImageBitmap? = try {
    val drawable = manager.getApplicationIcon(packageName)
    val bitmap = createBitmap(ICON_PX, ICON_PX)
    drawable.setBounds(0, 0, ICON_PX, ICON_PX)
    drawable.draw(Canvas(bitmap))
    bitmap.asImageBitmap()
} catch (ignored: PackageManager.NameNotFoundException) {
    null
}
