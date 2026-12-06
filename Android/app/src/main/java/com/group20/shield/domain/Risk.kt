package com.group20.shield.domain

enum class Band { LOW, MEDIUM, HIGH }

enum class AuthStep { PASSWORD, CODE, BIOMETRIC }

enum class ReasonCode {
    FLAGGED_CONTEXT,
    NEW_DEVICE,
    REGION_CHANGED,
    FAILED_ATTEMPTS,
    TIMEZONE_CHANGED,
    NETWORK_CHANGED,
    UNUSUAL_HOUR,
    LOGIN_VELOCITY,
    TRUST_REMOVED
}

/** A reason that actually contributed positive severity to this decision. */
data class AppliedReason(val code: ReasonCode, val severity: Int)

/**
 * Inputs are nullable on purpose: `null` means "unknown", which contributes
 * nothing and disables the protective discount for that dimension.
 */
data class ContextSignals(
    val deviceKnown: Boolean?,
    val deviceTrusted: Boolean?,
    val trustRemoved: Boolean?,
    val flaggedContext: Boolean?,
    val regionChanged: Boolean?,
    val timezoneChanged: Boolean?,
    val networkChanged: Boolean?,
    val unusualHour: Boolean?,
    val failedLast30Min: Int?,
    val loginsLastHour: Int?,
    val biometricAvailable: Boolean?
)

data class RiskDecision(
    val band: Band,
    val requiredSteps: List<AuthStep>,
    val reasons: List<AppliedReason>,
    val severity: Int,
    val policyVersion: String
)

/**
 * Deterministic multi-signal policy. Fixed rule order, fixed severities, no
 * model in the runtime path: the explanation is derived from the same list of
 * applied reasons that produced the band, so the two cannot disagree.
 */
object RiskPolicy {

    const val VERSION = "policy-v1.0"

    private const val HIGH_THRESHOLD = 5
    private const val MEDIUM_THRESHOLD = 2

    fun evaluate(signals: ContextSignals): RiskDecision {
        var severity = 0
        val reasons = mutableListOf<AppliedReason>()

        fun apply(code: ReasonCode, delta: Int) {
            severity += delta
            reasons += AppliedReason(code, delta)
        }

        // --- risk-increasing rules, in fixed priority order -------------------
        if (signals.flaggedContext == true) apply(ReasonCode.FLAGGED_CONTEXT, 4)
        if (signals.deviceKnown == false) apply(ReasonCode.NEW_DEVICE, 3)
        if (signals.trustRemoved == true) apply(ReasonCode.TRUST_REMOVED, 1)
        if (signals.regionChanged == true) apply(ReasonCode.REGION_CHANGED, 3)
        if (signals.timezoneChanged == true) apply(ReasonCode.TIMEZONE_CHANGED, 2)
        if (signals.networkChanged == true) apply(ReasonCode.NETWORK_CHANGED, 1)
        if (signals.unusualHour == true) apply(ReasonCode.UNUSUAL_HOUR, 1)

        val failures = signals.failedLast30Min ?: 0
        when {
            failures >= 3 -> apply(ReasonCode.FAILED_ATTEMPTS, 3)
            failures >= 1 -> apply(ReasonCode.FAILED_ATTEMPTS, 1)
        }
        if ((signals.loginsLastHour ?: 0) >= 4) apply(ReasonCode.LOGIN_VELOCITY, 1)

        // --- protective discount (never a reason for suspicion) --------------
        if (signals.deviceKnown == true && signals.deviceTrusted == true) {
            severity -= 2
        } else if (signals.deviceKnown == true) {
            severity -= 1
        }

        // --- bands and floors -------------------------------------------------
        var band = when {
            severity >= HIGH_THRESHOLD -> Band.HIGH
            severity >= MEDIUM_THRESHOLD -> Band.MEDIUM
            else -> Band.LOW
        }

        // FR-03 / SR-01: an unknown (or uncheckable) device is never low.
        if (signals.deviceKnown != true && band == Band.LOW) band = Band.MEDIUM
        // SR-06: removing trust must change future behaviour.
        if (signals.trustRemoved == true && band == Band.LOW) band = Band.MEDIUM
        // SR-02: trust cannot cancel a significant suspicious signal.
        if (signals.flaggedContext == true) band = Band.HIGH
        // SR-03: repeated failures escalate.
        if (failures >= 3) band = Band.HIGH
        // FR-02 cannot be satisfied without biometric hardware.
        if (signals.biometricAvailable == false && band == Band.LOW) band = Band.MEDIUM

        val ordered = reasons
            .filter { it.severity > 0 }
            .sortedWith(compareByDescending<AppliedReason> { it.severity }.thenBy { it.code.ordinal })
            .take(3)

        return RiskDecision(
            band = band,
            requiredSteps = stepsFor(band),
            reasons = ordered,
            severity = severity,
            policyVersion = VERSION
        )
    }

    fun stepsFor(band: Band): List<AuthStep> = when (band) {
        Band.LOW -> listOf(AuthStep.BIOMETRIC)
        Band.MEDIUM -> listOf(AuthStep.PASSWORD, AuthStep.CODE)
        Band.HIGH -> listOf(AuthStep.PASSWORD, AuthStep.CODE, AuthStep.BIOMETRIC)
    }
}

/**
 * Plain-language copy for the "Why am I being asked?" sheet. Only codes that
 * contributed positive severity are ever rendered, so a protective feature can
 * never be presented as evidence against the user.
 */
object Explanation {

    private val copy: Map<ReasonCode, String> = mapOf(
        ReasonCode.NEW_DEVICE to "This device hasn't signed in before.",
        ReasonCode.FLAGGED_CONTEXT to "You earlier reported activity like this as not you.",
        ReasonCode.REGION_CHANGED to "This sign-in is from a different region than usual.",
        ReasonCode.TIMEZONE_CHANGED to "Your time zone has changed since your last sign-in.",
        ReasonCode.NETWORK_CHANGED to "You're on a different kind of network than usual.",
        ReasonCode.UNUSUAL_HOUR to "This is an unusual time of day for you to sign in.",
        ReasonCode.FAILED_ATTEMPTS to "Some sign-in attempts failed recently.",
        ReasonCode.LOGIN_VELOCITY to "There have been several sign-ins in a short time.",
        ReasonCode.TRUST_REMOVED to "You removed trust from this device."
    )

    fun summary(decision: RiskDecision): String = when (decision.band) {
        Band.LOW -> "This is your usual device, so a quick biometric check is enough."
        Band.MEDIUM -> "This device hasn't signed in before, so we're confirming it's you."
        Band.HIGH -> "This sign-in looks unusual, so we're asking for stronger proof."
    }

    fun reasons(decision: RiskDecision): List<String> =
        decision.reasons.mapNotNull { copy[it.code] }

    fun shortLabel(decision: RiskDecision): String = when (decision.band) {
        Band.LOW -> "Usual sign-in"
        Band.MEDIUM -> "New or unfamiliar sign-in"
        Band.HIGH -> "Unusual sign-in"
    }
}
