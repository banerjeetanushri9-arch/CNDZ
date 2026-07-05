package com.signaldetector.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Utility object for permission-related operations.
 *
 * Centralising permission checks here ensures consistent behaviour across
 * the app and makes it trivial to add new permissions (e.g., BACKGROUND_LOCATION
 * for GPS-based features in future versions).
 */
object PermissionHelper {

    /**
     * All permissions required for full telephony data access.
     *
     * - READ_PHONE_STATE   → operator name, network type, general signal
     * - ACCESS_FINE_LOCATION   → cell identity details (Cell ID, MCC, MNC) via CellInfo
     * - ACCESS_COARSE_LOCATION → minimum for CellInfo list access on some devices
     */
    val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    /**
     * Returns true only when ALL required permissions are currently granted.
     */
    fun hasAllPermissions(context: Context): Boolean =
        REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
        }

    /**
     * Returns a filtered list of permissions that have not yet been granted.
     * Use this to request only the missing ones to avoid triggering redundant dialogs.
     */
    fun getMissingPermissions(context: Context): Array<String> =
        REQUIRED_PERMISSIONS.filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) !=
                    PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
}
