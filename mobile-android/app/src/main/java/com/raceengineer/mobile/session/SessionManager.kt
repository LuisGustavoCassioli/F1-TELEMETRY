package com.raceengineer.mobile.session

import com.raceengineer.mobile.data.local.AppDatabase
import com.raceengineer.mobile.data.local.RadioMessageEntity
import com.raceengineer.mobile.data.local.SessionEntity
import com.raceengineer.mobile.engineer.EngineerEvent
import com.raceengineer.mobile.telemetry.VehicleTelemetryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Manages automatic session identification and throttled persistence of session summaries
 * and relevant radio messages into Room (never persists raw 60Hz UDP packets).
 */
class SessionManager(
    private val db: AppDatabase,
    private val scope: CoroutineScope
) {
    @Volatile
    private var lastSessionSyncMs: Long = 0L

    fun syncSessionIfNeeded(state: VehicleTelemetryState, force: Boolean = false) {
        val uid = state.sessionUid ?: return
        if (uid == "0") return
        val now = System.currentTimeMillis()
        if (!force && (now - lastSessionSyncMs) < 5_000L) return
        lastSessionSyncMs = now

        val entity = SessionEntity(
            sessionUid = uid,
            trackName = state.session?.trackName ?: "Aguardando Pista",
            sessionTypeName = state.session?.sessionTypeName ?: "Sessão",
            teamName = state.participant?.teamName,
            weatherName = state.session?.weatherName,
            bestLapTimeMs = state.bestValidLapTimeMs,
            startedAtMs = now,
            updatedAtMs = now
        )
        scope.launch(Dispatchers.IO) {
            try {
                db.sessionDao().upsert(entity)
            } catch (_: Exception) {}
        }
    }

    fun persistRadioEvent(event: EngineerEvent) {
        scope.launch(Dispatchers.IO) {
            try {
                db.radioMessageDao().insert(
                    RadioMessageEntity(
                        id = event.id,
                        eventKey = event.eventKey,
                        category = event.category.name,
                        priority = event.priority.name,
                        message = event.message,
                        triggerCondition = event.triggerCondition,
                        timestampMs = event.timestampEpochMs
                    )
                )
            } catch (_: Exception) {}
        }
    }

    fun clearRadioMessages() {
        scope.launch(Dispatchers.IO) {
            try {
                db.radioMessageDao().clearAll()
            } catch (_: Exception) {}
        }
    }
}
