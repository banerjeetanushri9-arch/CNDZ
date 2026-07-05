package com.signaldetector.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import com.signaldetector.model.SignalData
import com.signaldetector.model.SignalQuality
import com.signaldetector.utils.SignalQualityClassifier

/**
 * Low-level data source that wraps Android's [TelephonyManager] and [CellInfo] APIs.
 *
 * Responsibilities:
 *  - Read raw telephony data from the OS
 *  - Translate it into a clean [SignalData] domain object
 *  - Handle all API-level checks and null safety internally
 *
 * This class intentionally has NO knowledge of coroutines, UI, or lifecycle.
 * It is a pure data-access layer intended to be called by [SignalRepository].
 *
 * Future extension points:
 *  - Add NR (5G SA) support when API 30+ fields stabilise
 *  - Integrate with GPS/Location for cell tower mapping
 */
class TelephonyDataSource(private val context: Context) {

    private val telephonyManager: TelephonyManager by lazy {
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    }

    /**
     * Reads a fresh snapshot of cellular data from the device.
     *
     * Requires READ_PHONE_STATE + ACCESS_FINE_LOCATION permissions.
     * Returns null if the minimum data could not be read (e.g. no SIM).
     *
     * The [SuppressLint] is intentional — callers must ensure permissions are
     * granted before invoking this function.
     */
    @SuppressLint("MissingPermission")
    fun readSignalData(): SignalData {
        val operatorName  = readOperatorName()
        val networkType   = readNetworkType()
        val cellInfoList  = readCellInfoList()

        // --- LTE fields from the first registered LTE cell ---
        val lteCellInfo  = cellInfoList?.filterIsInstance<CellInfoLte>()?.firstOrNull()
        val lteSignal    = lteCellInfo?.cellSignalStrength
        val lteIdentity  = lteCellInfo?.cellIdentity

        val rsrp         = lteSignal?.rsrp?.takeIf { it != Int.MAX_VALUE }
        val rsrq         = lteSignal?.rsrq?.takeIf { it != Int.MAX_VALUE }
        val sinr         = readSinr(lteSignal)
        val dbm          = lteSignal?.dbm?.takeIf { it != Int.MAX_VALUE }
                           ?: readGeneralDbm(cellInfoList)
        val cellId       = lteIdentity?.ci?.takeIf { it != Int.MAX_VALUE }
        val mcc          = readMcc(lteIdentity)
        val mnc          = readMnc(lteIdentity)

        // --- 5G NR fields (API 29+) ---
        var nrSsRsrp: Int? = null
        var nrSsRsrq: Int? = null
        var nrSsSinr: Int? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nrCellInfo = cellInfoList?.filterIsInstance<CellInfoNr>()?.firstOrNull()
            val nrSignal   = nrCellInfo?.cellSignalStrength as? CellSignalStrengthNr
            nrSsRsrp = nrSignal?.ssRsrp?.takeIf { it != Int.MAX_VALUE }
            nrSsRsrq = nrSignal?.ssRsrq?.takeIf { it != Int.MAX_VALUE }
            nrSsSinr = nrSignal?.ssSinr?.takeIf { it != Int.MAX_VALUE }

            // If NR identity info is available, prefer it over LTE for MCC/MNC
            // (Cell ID for NR is a 36-bit NCI, reported separately)
        }

        val quality = SignalQualityClassifier.classify(
            rsrp = nrSsRsrp ?: rsrp,   // prefer NR RSRP when on 5G
            dbm  = dbm
        )

        return SignalData(
            operatorName     = operatorName,
            networkType      = networkType,
            signalStrengthDbm = dbm,
            rsrp             = rsrp,
            rsrq             = rsrq,
            sinr             = sinr,
            cellId           = cellId,
            mcc              = mcc,
            mnc              = mnc,
            nrSsRsrp         = nrSsRsrp,
            nrSsRsrq         = nrSsRsrq,
            nrSsSinr         = nrSsSinr,
            timestampMs      = System.currentTimeMillis(),
            signalQuality    = quality
        )
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Network operator name (may be empty string on no-SIM devices). */
    @SuppressLint("MissingPermission")
    private fun readOperatorName(): String? {
        val name = telephonyManager.networkOperatorName
        return name.takeIf { it.isNotBlank() }
    }

    /**
     * Translates [TelephonyManager.getDataNetworkType] constant to a human-readable label.
     * Falls back to [TelephonyManager.getNetworkType] for voice-only connections.
     */
    @SuppressLint("MissingPermission")
    private fun readNetworkType(): String {
        // Prefer data network type; fall back to voice network type
        val typeInt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            telephonyManager.dataNetworkType.takeIf { it != TelephonyManager.NETWORK_TYPE_UNKNOWN }
                ?: telephonyManager.networkType
        } else {
            @Suppress("DEPRECATION")
            telephonyManager.networkType
        }
        return networkTypeLabel(typeInt)
    }

    /** Maps TelephonyManager network type constants to human-readable labels. */
    private fun networkTypeLabel(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_EDGE,
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN -> "2G"

        TelephonyManager.NETWORK_TYPE_UMTS,
        TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_EVDO_B,
        TelephonyManager.NETWORK_TYPE_EHRPD,
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"

        TelephonyManager.NETWORK_TYPE_LTE -> "LTE"

        TelephonyManager.NETWORK_TYPE_NR  -> "5G"

        TelephonyManager.NETWORK_TYPE_UNKNOWN -> "Unknown"
        else -> "Unknown"
    }

    /**
     * Fetches the CellInfo list from [TelephonyManager].
     * Returns null when unavailable (no SIM, airplane mode, no permission).
     */
    @SuppressLint("MissingPermission")
    private fun readCellInfoList() = try {
        telephonyManager.allCellInfo
    } catch (e: SecurityException) {
        null
    } catch (e: Exception) {
        null
    }

    /**
     * Reads SINR from [CellSignalStrengthLte.rssnr].
     * The raw value is in tenths of a dB; Android reports it in dB directly on API 29+.
     * Values of [Int.MAX_VALUE] indicate the field is not supported by the modem.
     */
    private fun readSinr(lteSignal: CellSignalStrengthLte?): Int? {
        lteSignal ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                lteSignal.rssnr.takeIf { it != Int.MAX_VALUE }
            } else {
                @Suppress("DEPRECATION")
                lteSignal.rssnr.takeIf { it != Int.MAX_VALUE }
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Falls back to dBm from the strongest registered cell when LTE dBm is unavailable.
     */
    private fun readGeneralDbm(cellInfoList: List<android.telephony.CellInfo>?): Int? {
        return cellInfoList
            ?.mapNotNull { it.cellSignalStrength?.dbm?.takeIf { v -> v != Int.MAX_VALUE } }
            ?.minOrNull()   // lower (more negative) = weakest; use best (highest)
            ?.let { dbm ->
                // Return the best (strongest = least negative) signal
                cellInfoList
                    .mapNotNull { it.cellSignalStrength?.dbm?.takeIf { v -> v != Int.MAX_VALUE } }
                    .maxOrNull()
            }
    }

    /** Reads MCC from LTE cell identity; handles both pre- and post-API-28 APIs. */
    private fun readMcc(identity: CellIdentityLte?): String? {
        identity ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            identity.mccString
        } else {
            @Suppress("DEPRECATION")
            identity.mcc.toString().takeIf { identity.mcc != Int.MAX_VALUE }
        }
    }

    /** Reads MNC from LTE cell identity; handles both pre- and post-API-28 APIs. */
    private fun readMnc(identity: CellIdentityLte?): String? {
        identity ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            identity.mncString
        } else {
            @Suppress("DEPRECATION")
            identity.mnc.toString().takeIf { identity.mnc != Int.MAX_VALUE }
        }
    }
}
