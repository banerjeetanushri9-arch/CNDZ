package com.signaldetector.repository

import com.signaldetector.data.TelephonyDataSource
import com.signaldetector.model.SignalData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.delay

/**
 * Repository that owns the data-fetch policy for signal information.
 *
 * Responsibilities:
 *  - Decide HOW and HOW OFTEN data is fetched
 *  - Expose a [Flow] of [SignalData] to the ViewModel
 *  - Switch execution to [Dispatchers.IO] to avoid blocking the main thread
 *
 * The [SignalViewModel] calls [getSignalStream] once; the resulting Flow is
 * collected in a coroutine that is cancelled when the ViewModel is cleared.
 *
 * This layer is intentionally thin — it delegates all OS calls to [TelephonyDataSource].
 * In future versions, it can merge data from multiple sources (e.g., GPS, a local
 * cell-tower Room database) before emitting to the UI.
 *
 * @param dataSource  The low-level telephony accessor.
 * @param pollIntervalMs  How often (in ms) a fresh read is triggered. Default = 5 000 ms.
 */
class SignalRepository(
    private val dataSource: TelephonyDataSource,
    private val pollIntervalMs: Long = POLL_INTERVAL_MS
) {

    companion object {
        /** Default refresh interval: 5 seconds. */
        const val POLL_INTERVAL_MS = 5_000L
    }

    /**
     * Returns a cold [Flow] that emits a new [SignalData] snapshot every [pollIntervalMs].
     *
     * The flow never completes on its own — it runs until the collecting coroutine is
     * cancelled (which happens automatically when the ViewModel is cleared).
     *
     * Execution is pinned to [Dispatchers.IO] so telephony reads don't block the UI thread.
     */
    fun getSignalStream(): Flow<SignalData> = flow {
        while (true) {
            val snapshot = dataSource.readSignalData()
            emit(snapshot)
            delay(pollIntervalMs)
        }
    }.flowOn(Dispatchers.IO)
}
