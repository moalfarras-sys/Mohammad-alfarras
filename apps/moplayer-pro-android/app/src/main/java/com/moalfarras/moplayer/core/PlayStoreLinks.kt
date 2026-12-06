package com.moalfarras.moplayer.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.moalfarras.moplayerpro.BuildConfig

/** Store builds use Google Play's update mechanism; no APK installer or external APK download. */
fun openPlayStore(context: Context): Boolean {
    val id = BuildConfig.APPLICATION_ID.removeSuffix(".debug")
    for (url in listOf("market://details?id=$id", "https://play.google.com/store/apps/details?id=$id")) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    return false
}
