package com.signaldetector.model

/**
 * Immutable data class representing a complete snapshot of cellular signal information
 * at a specific point in time.
 *
 * All fields are nullable to gracefully represent situations where the device does not
 * expose a particular value (e.g., no SIM, airplane mode, unsupported API level, etc.).
 *
 * Designed to be forward-compatible: additional fields (GPS coords, NR fields, etc.)
 * can be appended without breaking existing consumers.
 */
data class SignalData(

    // ── Operator / Network ──────────────────────────────────────────────────────
    /** Human-readable operator name as registered in the network (e.g. "Jio", "Airtel"). */
    val operatorName: String?,

    /** Technology generation string: "2G", "3G", "LTE", "5G", or "Unknown". */
    val networkType: String?,

    // ── General Signal ──────────────────────────────────────────────────────────
    /** Raw signal strength in dBm (ASU-based, general). Negative values. */
    val signalStrengthDbm: Int?,

    // ── LTE-specific ────────────────────────────────────────────────────────────
    /** LTE Reference Signal Received Power in dBm. Typical range: -140 to -44. */
    val rsrp: Int?,

    /** LTE Reference Signal Received Quality in dB. Typical range: -19.5 to -3. */
    val rsrq: Int?,

    /**
     * LTE Signal-to-Interference-plus-Noise Ratio in dB.
     * Exposed via CellSignalStrengthLte.rssnr (range -200 to +300, unit 0.1 dB).
     * May be [Int.MAX_VALUE] when unavailable.
     */
    val sinr: Int?,

    // ── Cell Identity ───────────────────────────────────────────────────────────
    /** Unique cell tower identifier. May be unavailable without location permission. */
    val cellId: Int?,

    /** Mobile Country Code — identifies the country of the operator. */
    val mcc: String?,

    /** Mobile Network Code — identifies the operator within the country. */
    val mnc: String?,

    // ── 5G (NR) fields — populated when connected to NR ─────────────────────────
    /** NR SS-RSRP in dBm (API 29+). */
    val nrSsRsrp: Int? = null,

    /** NR SS-RSRQ in dB (API 29+). */
    val nrSsRsrq: Int? = null,

    /** NR SS-SINR in dB (API 29+). */
    val nrSsSinr: Int? = null,

    // ── Meta ─────────────────────────────────────────────────────────────────────
    /** Unix timestamp (ms) when this snapshot was captured. */
    val timestampMs: Long,

    /** Classified quality label derived from RSRP or dBm. */
    val signalQuality: SignalQuality
)

/**
 * Enum representing discrete signal quality levels.
 * Thresholds are based on 3GPP / industry standards for LTE RSRP.
 */
enum class SignalQuality(val label: String, val colorHex: String) {
    EXCELLENT("Excellent", "#4CAF50"),   // RSRP > -80 dBm
    GOOD("Good", "#8BC34A"),             // RSRP -80 to -90 dBm
    FAIR("Fair", "#FFC107"),             // RSRP -90 to -100 dBm
    WEAK("Weak", "#FF9800"),             // RSRP -100 to -110 dBm
    VERY_WEAK("Very Weak", "#F44336"),   // RSRP -110 to -120 dBm
    NO_SIGNAL("No Signal", "#9E9E9E");   // RSRP < -120 dBm or null
}
