package app.phonecare.diagnostics.permissions

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Per-feature permission handling.
 *
 * Rules enforced here:
 *  - nothing is requested at launch; the UI calls request() from a feature card
 *  - a rationale is shown before the system dialog
 *  - "denied" and "denied permanently" are different states, because they need
 *    different UI: one can retry, the other can only deep-link to app settings
 *  - every permission has a manual fallback elsewhere in the app
 */
class PermissionManager(private val activity: Activity) {

    enum class State { GRANTED, NOT_REQUESTED, DENIED, PERMANENTLY_DENIED }

    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(permission: String): State {
        val granted = activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        if (granted) return State.GRANTED

        val askedBefore = prefs.getBoolean(key(permission), false)
        if (!askedBefore) return State.NOT_REQUESTED

        // After a first denial Android returns false for shouldShowRequestPermissionRationale
        // only when the user selected "don't ask again" (or policy blocked it).
        val canAskAgain = activity.shouldShowRequestPermissionRationale(permission)
        return if (canAskAgain) State.DENIED else State.PERMANENTLY_DENIED
    }

    fun markRequested(permission: String) {
        prefs.edit().putBoolean(key(permission), true).apply()
    }

    /** Call after the system dialog resolves. */
    fun onResult(permission: String, granted: Boolean) {
        markRequested(permission)
        if (!granted) {
            // Keep a record so a permanent denial can be explained instead of re-prompted.
            prefs.edit().putBoolean("$KEY_PREFIX${permission}_denied", true).apply()
        }
    }

    fun request(permission: String, requestCode: Int) {
        markRequested(permission)
        activity.requestPermissions(arrayOf(permission), requestCode)
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
    }

    fun openNetworkSettings() {
        // The user makes the change; the app only navigates.
        activity.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openWifiCallingSettings(): Boolean {
        val intent = Intent("android.settings.WIFI_CALLING_SETTINGS")
        return runCatching {
            activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrElse {
            // Not every OEM exposes this screen; fall back to general network settings.
            openNetworkSettings()
            false
        }
    }

    /** Everything the app can turn on, with the reason a user would care. */
    enum class Feature(val label: String, val unlocks: String) {
        CELLULAR("Cellular readings", "signal strength, band, carrier, SIM slots"),
        WIFI_IDENTITY("Wi-Fi name and link details", "network name, negotiated rate, channel width"),
    }

    fun permissionsFor(feature: Feature): List<String> = when (feature) {
        Feature.CELLULAR -> CELLULAR_PERMISSIONS.toList()
        Feature.WIFI_IDENTITY -> WIFI_PERMISSIONS.toList()
    }

    fun isEnabled(feature: Feature): Boolean =
        permissionsFor(feature).all { activity.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun missingPermissions(): List<String> =
        (CELLULAR_PERMISSIONS.toList() + WIFI_PERMISSIONS.toList())
            .distinct()
            .filter { activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    fun enabledCount(): Int = Feature.entries.count { isEnabled(it) }

    /**
     * Location can be granted to the app and still be switched off for the whole device, which is
     * the most common reason a phone shows no cell identity or Wi-Fi name. The UI has to say that
     * out loud, otherwise the user is stuck retrying a permission they already gave.
     */
    fun locationServicesEnabled(): Boolean {
        val manager = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.isLocationEnabled
            } else {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        }.getOrDefault(false)
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    /** Per-app storage figures need the "usage access" special permission, not a runtime dialog. */
    fun usageAccessGranted(): Boolean {
        val appOps = activity.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                activity.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                activity.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activity.startActivity(intent) }
            .onFailure { openAppSettings() }
    }

    /** The real size of this app's own data, or null without usage access. */
    fun appStorageBytes(): Long? {
        if (!usageAccessGranted()) return null
        return runCatching {
            val manager = activity.getSystemService(Context.STORAGE_STATS_SERVICE)
                as? android.app.usage.StorageStatsManager ?: return null
            val stats = manager.queryStatsForPackage(
                android.os.storage.StorageManager.UUID_DEFAULT,
                activity.packageName,
                Process.myUserHandle(),
            )
            stats.appBytes + stats.dataBytes + stats.cacheBytes
        }.getOrNull()
    }

    private fun key(permission: String) = "$KEY_PREFIX$permission"

    companion object {
        private const val PREFS = "phonecare.permissions"
        private const val KEY_PREFIX = "asked_"

        const val REQUEST_ALL = 1000
        const val REQUEST_LOCATION = 1001
        const val REQUEST_PHONE_STATE = 1002

        val CELLULAR_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
        )

        /** Location gates the SSID; nearby-devices is what Android 13+ wants for Wi-Fi details. */
        val WIFI_PERMISSIONS: Array<String> = buildList {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()

        fun rationale(permission: String): String = when (permission) {
            Manifest.permission.ACCESS_FINE_LOCATION ->
                "Android only exposes the serving cell's signal strength and the Wi-Fi network name to apps with location access. " +
                    "PhoneCare does not request a location fix and does not store coordinates. Without it, the cellular card stays empty."
            Manifest.permission.ACCESS_COARSE_LOCATION ->
                "Declared alongside fine location because Android 12+ refuses the precise request otherwise. " +
                    "PhoneCare never turns either into coordinates."
            Manifest.permission.READ_PHONE_STATE ->
                "Needed to read the carrier name, network type and SIM slots. Without it you still get link tests and Wi-Fi signal."
            Manifest.permission.NEARBY_WIFI_DEVICES ->
                "Android 13+ treats the connected network's name as a nearby device. This app never scans for networks."
            else -> "This permission is required for the feature you just opened."
        }
    }
}
