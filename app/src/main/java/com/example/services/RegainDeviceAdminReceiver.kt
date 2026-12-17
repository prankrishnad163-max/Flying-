package com.example.services

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class RegainDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FLYING Strict Uninstall Protection enabled.", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Disabling Device Admin allows FLYING to be uninstalled even during active Strict Mode focus sessions."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FLYING Uninstall Protection disabled.", Toast.LENGTH_SHORT).show()
    }
}
