package dev.tatarde.sono.sleep

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepSegmentRequest

object SleepSubscriber {
    private const val TAG = "SleepSubscriber"

    fun hasPermission(ctx: Context) = ContextCompat.checkSelfPermission(
        ctx, Manifest.permission.ACTIVITY_RECOGNITION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, SleepReceiver::class.java),
        // Play Services fills the event extras, so the intent must be mutable
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    /** Safe to call repeatedly; the Play Services subscription is keyed by the PendingIntent. */
    @Suppress("MissingPermission")
    fun subscribe(ctx: Context) {
        if (!hasPermission(ctx)) return
        ActivityRecognition.getClient(ctx)
            .requestSleepSegmentUpdates(
                pendingIntent(ctx),
                SleepSegmentRequest(SleepSegmentRequest.SEGMENT_AND_CLASSIFY_EVENTS),
            )
            .addOnSuccessListener { Log.i(TAG, "subscribed") }
            .addOnFailureListener { Log.w(TAG, "subscribe failed", it) }
    }
}
