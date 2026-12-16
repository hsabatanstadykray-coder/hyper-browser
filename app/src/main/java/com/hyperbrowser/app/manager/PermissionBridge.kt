package com.hyperbrowser.app.manager

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Small bridge that lets non-UI components request Android runtime permissions
 * through the currently resumed Activity.
 */
class PermissionBridge {
    var launcher: ((Array<String>, (Map<String, Boolean>) -> Unit) -> Unit)? = null

    fun request(permissions: Array<String>, onResult: (Map<String, Boolean>) -> Unit) {
        val launcher = this.launcher
        if (launcher == null) {
            onResult(emptyMap())
        } else {
            launcher.invoke(permissions, onResult)
        }
    }

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
