package dev.tatarde.sono.sleep

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The Sleep API subscription does not survive a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> SleepSubscriber.subscribe(ctx)
        }
    }
}
