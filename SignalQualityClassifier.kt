package com.signaldetector.utils

import com.signaldetector.model.SignalQuality

/**
 * Classifies cellular signal quality using industry-standard 3GPP thresholds.
 *
 * Priority order:
 * 1. LTE RSRP (most accurate for LTE/5G-NSA scenarios)
 * 2. General dBm (fallback for 2G/3G or when LTE info is unavailable)
 * 3. No Signal (when no data is available at all)
 *
 * LTE RSRP thresholds (3GPP TS 36.133):
 *   > -80 dBm   → Excellent
 *   -80 to -90  → Good
 *   -90 to -100 → Fair
 *  -100 to -110 → Weak
 *  -110 to -120 → Very Weak
 *   < -120 dBm  → No Signal
 *
 * General dBm thresholds (common RSSI ranges):
 *   > -70 dBm   → Excellent
 *   -70 to -80  → Good
 *   -80 to -90  → Fair
 *   -90 to -100 → Weak
 *  -100 to -110 → Very Weak
 *   < -110 dBm  → No Signal
 */
object SignalQualityClassifier {

    /**
     * Determines signal quality given optional RSRP and general dBm readings.
     *
     * @param rsrp  LTE RSRP in dBm (preferred). Null if not available.
     * @param dbm   General signal strength in dBm (fallback). Null if not available.
     * @return      Classified [SignalQuality] level.
     */
    fun classify(rsrp: Int?, dbm: Int?): SignalQuality {
        return when {
            rsrp != null && isValidRsrp(rsrp) -> classifyByRsrp(rsrp)
            dbm != null && isValidDbm(dbm)    -> classifyByDbm(dbm)
            else                              -> SignalQuality.NO_SIGNAL
        }
    }

    // ── LTE RSRP classification ──────────────────────────────────────────────

    private fun classifyByRsrp(rsrp: Int): SignalQuality = when {
        rsrp > -80  -> SignalQuality.EXCELLENT
        rsrp > -90  -> SignalQuality.GOOD
        rsrp > -100 -> SignalQuality.FAIR
        rsrp > -110 -> SignalQuality.WEAK
        rsrp > -120 -> SignalQuality.VERY_WEAK
        else        -> SignalQuality.NO_SIGNAL
    }

    // ── General dBm classification ───────────────────────────────────────────

    private fun classifyByDbm(dbm: Int): SignalQuality = when {
        dbm > -70  -> SignalQuality.EXCELLENT
        dbm > -80  -> SignalQuality.GOOD
        dbm > -90  -> SignalQuality.FAIR
        dbm > -100 -> SignalQuality.WEAK
        dbm > -110 -> SignalQuality.VERY_WEAK
        else       -> SignalQuality.NO_SIGNAL
    }

    // ── Validity guards ──────────────────────────────────────────────────────

    /** RSRP valid range per 3GPP: -140 to -44 dBm. */
    private fun isValidRsrp(rsrp: Int): Boolean = rsrp in -140..-44

    /** Sanity range for general dBm values reported by Android. */
    private fun isValidDbm(dbm: Int): Boolean = dbm in -140..-30
}
