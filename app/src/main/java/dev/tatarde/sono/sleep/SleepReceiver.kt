package dev.tatarde.sono.sleep

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.SleepClassifyEvent
import com.google.android.gms.location.SleepSegmentEvent
import dev.tatarde.sono.data.Repository
import dev.tatarde.sono.domain.ClassifySample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val segments = if (SleepSegmentEvent.hasEvents(intent)) SleepSegmentEvent.extractEvents(intent) else emptyList()
        val classify = if (SleepClassifyEvent.hasEvents(intent)) SleepClassifyEvent.extractEvents(intent) else emptyList()
        if (segments.isEmpty() && classify.isEmpty()) return

        val pending = goAsync()
        val repo = Repository(ctx)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.addClassify(classify.map { ClassifySample(it.timestampMillis, it.confidence, it.motion, it.light) })
                segments.filter { it.status == SleepSegmentEvent.STATUS_SUCCESSFUL }
                    .forEach { repo.addSegment(it.startTimeMillis, it.endTimeMillis) }
                repo.rebuildDerived()
            } catch (e: Exception) {
                Log.e("SleepReceiver", "failed to store sleep events", e)
            } finally {
                pending.finish()
            }
        }
    }
}
