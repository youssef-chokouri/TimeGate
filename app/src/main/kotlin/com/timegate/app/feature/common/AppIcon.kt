package com.timegate.app.feature.common

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val ICON_PX = 96
private val ICON_SIZE = 40.dp

/** The app's launcher icon; empty space if the app is gone. */
@Composable
fun AppIcon(packageName: String) {
    val manager = LocalContext.current.packageManager
    // ponytail: drawn on the main thread for each visible row, cache in AppCatalog if scrolling stutters.
    val icon = remember(packageName) { loadIcon(manager, packageName) }
    if (icon == null) {
        Spacer(Modifier.size(ICON_SIZE))
    } else {
        Image(icon, contentDescription = null, modifier = Modifier.size(ICON_SIZE))
    }
}

private fun loadIcon(manager: PackageManager, packageName: String): ImageBitmap? = try {
    val drawable = manager.getApplicationIcon(packageName)
    val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, ICON_PX, ICON_PX)
    drawable.draw(Canvas(bitmap))
    bitmap.asImageBitmap()
} catch (ignored: PackageManager.NameNotFoundException) {
    null
}
