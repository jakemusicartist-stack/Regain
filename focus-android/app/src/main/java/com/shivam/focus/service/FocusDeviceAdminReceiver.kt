package com.shivam.focus.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Optional local uninstall protection guard.
 * Protects against casual one-tap uninstalls while Uninstall Protection is active.
 */
class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Regain Uninstall Protection is active. Disable it inside Regain -> Blocks -> Uninstall Protection or use the 10s Emergency Hold-to-Exit."
    }
}
