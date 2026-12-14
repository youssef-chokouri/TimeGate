package com.timegate.app.feature.common

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The apps with a launcher icon, without TimeGate itself. */
class AppCatalog @Inject constructor(@param:ApplicationContext private val context: Context) {
    /** Package name to label. */
    fun apps(): Map<String, String> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val manager = context.packageManager

        @Suppress("DEPRECATION") // the replacement needs Android 13
        val found = manager.queryIntentActivities(launcher, 0)
        return found.filter { it.activityInfo.packageName != context.packageName }
            .associate { it.activityInfo.packageName to it.loadLabel(manager).toString() }
    }

    /** Labels for [packages] that have no launcher icon (the home screen app, TimeGate); unknown ones are left out. */
    fun labelsFor(packages: Collection<String>): Map<String, String> {
        val manager = context.packageManager
        return packages.mapNotNull { name ->
            try {
                name to manager.getApplicationInfo(name, 0).loadLabel(manager).toString()
            } catch (ignored: PackageManager.NameNotFoundException) {
                null
            }
        }.toMap()
    }
}
