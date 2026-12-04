package com.moalfarras.moplayer.data.repository

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moalfarras.moplayer.core.AppGraph
import com.moalfarras.moplayer.core.UpdateInstallReceiver
import com.moalfarras.moplayer.core.UpdateState
import com.moalfarras.moplayerpro.BuildConfig
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DistributionManifestInstrumentedTest {
    @Test fun storeAndSideloadManifestsExposeOnlyTheirOwnUpdateMechanism() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val permissions = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
        assertEquals(BuildConfig.SIDELOAD_UPDATES, "android.permission.REQUEST_INSTALL_PACKAGES" in permissions)
        for (permission in listOf("READ_MEDIA_IMAGES", "READ_EXTERNAL_STORAGE", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "MANAGE_EXTERNAL_STORAGE")) {
            assertFalse("Unnecessary sensitive permission: $permission", "android.permission.$permission" in permissions)
        }
        for (category in listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            assertNotNull("Missing phone/TV launcher: $category", pm.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(context.packageName), 0))
        }
        @Suppress("DEPRECATION")
        val installerRegistered = try {
            pm.getReceiverInfo(ComponentName(context, UpdateInstallReceiver::class.java), 0)
            true
        } catch (_: PackageManager.NameNotFoundException) { false }
        assertEquals(BuildConfig.SIDELOAD_UPDATES, installerRegistered)
        if (!BuildConfig.SIDELOAD_UPDATES) instrumentation.runOnMainSync {
            val manager = AppGraph.get(context).updateManager
            manager.check(force = true)
            manager.startUpdate()
            manager.onResume()
            assertSame("A Play build started the external APK updater", UpdateState.Idle, manager.state.value)
        }
    }
}
