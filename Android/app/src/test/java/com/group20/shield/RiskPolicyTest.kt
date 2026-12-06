package com.group20.shield

import com.group20.shield.domain.AuthStep
import com.group20.shield.domain.Band
import com.group20.shield.domain.ContextSignals
import com.group20.shield.domain.Explanation
import com.group20.shield.domain.ReasonCode
import com.group20.shield.domain.RiskPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskPolicyTest {

    private fun signals(
        deviceKnown: Boolean? = true,
        deviceTrusted: Boolean? = true,
        trustRemoved: Boolean? = null,
        flaggedContext: Boolean? = null,
        regionChanged: Boolean? = null,
        timezoneChanged: Boolean? = null,
        networkChanged: Boolean? = null,
        unusualHour: Boolean? = null,
        failedLast30Min: Int? = 0,
        loginsLastHour: Int? = 0,
        biometricAvailable: Boolean? = true
    ) = ContextSignals(
        deviceKnown, deviceTrusted, trustRemoved, flaggedContext, regionChanged,
        timezoneChanged, networkChanged, unusualHour, failedLast30Min, loginsLastHour,
        biometricAvailable
    )

    @Test
    fun familiarTrustedDeviceIsLowAndNeedsOnlyBiometric() {
        val decision = RiskPolicy.evaluate(signals())
        assertEquals(Band.LOW, decision.band)
        assertEquals(listOf(AuthStep.BIOMETRIC), decision.requiredSteps)
        assertTrue(decision.reasons.isEmpty())
    }

    @Test
    fun newDeviceIsNeverLowAndNeverNeedsOnlyBiometric() {
        val decision = RiskPolicy.evaluate(
            signals(deviceKnown = false, deviceTrusted = false)
        )
        assertEquals(Band.MEDIUM, decision.band)
        assertEquals(listOf(AuthStep.PASSWORD, AuthStep.CODE), decision.requiredSteps)
        assertTrue(decision.reasons.any { it.code == ReasonCode.NEW_DEVICE })
    }

    @Test
    fun newDeviceWithRegionChangeAndFailuresIsHigh() {
        val decision = RiskPolicy.evaluate(
            signals(
                deviceKnown = false,
                deviceTrusted = false,
                regionChanged = true,
                failedLast30Min = 3
            )
        )
        assertEquals(Band.HIGH, decision.band)
        assertEquals(listOf(AuthStep.PASSWORD, AuthStep.CODE, AuthStep.BIOMETRIC), decision.requiredSteps)
        val codes = decision.reasons.map { it.code }
        assertTrue(codes.contains(ReasonCode.FAILED_ATTEMPTS))
        assertTrue(codes.contains(ReasonCode.NEW_DEVICE))
    }

    @Test
    fun trustedDeviceCannotCancelAFlaggedContext() {
        val decision = RiskPolicy.evaluate(signals(flaggedContext = true))
        assertEquals(Band.HIGH, decision.band)
    }

    @Test
    fun threeFailuresEscalateEvenOnATrustedDevice() {
        val decision = RiskPolicy.evaluate(signals(failedLast30Min = 3))
        assertEquals(Band.HIGH, decision.band)
    }

    @Test
    fun removingTrustChangesFutureBehaviour() {
        val decision = RiskPolicy.evaluate(
            signals(deviceTrusted = false, trustRemoved = true)
        )
        assertEquals(Band.MEDIUM, decision.band)
        assertTrue(decision.reasons.any { it.code == ReasonCode.TRUST_REMOVED })
    }

    @Test
    fun allUnknownSignalsDoNotCrashAndAreNotLow() {
        val decision = RiskPolicy.evaluate(
            signals(
                deviceKnown = null,
                deviceTrusted = null,
                trustRemoved = null,
                flaggedContext = null,
                regionChanged = null,
                timezoneChanged = null,
                networkChanged = null,
                unusualHour = null,
                failedLast30Min = null,
                loginsLastHour = null,
                biometricAvailable = null
            )
        )
        assertEquals(Band.MEDIUM, decision.band)
    }

    @Test
    fun lowRiskFallsBackToMediumWhenBiometricsAreUnavailable() {
        val decision = RiskPolicy.evaluate(signals(biometricAvailable = false))
        assertEquals(Band.MEDIUM, decision.band)
    }

    @Test
    fun explanationsAreCappedAtThreeAndNeverIncludeProtectiveSignals() {
        val decision = RiskPolicy.evaluate(
            signals(
                deviceKnown = false,
                deviceTrusted = false,
                regionChanged = true,
                timezoneChanged = true,
                networkChanged = true,
                unusualHour = true,
                failedLast30Min = 1,
                loginsLastHour = 6
            )
        )
        assertTrue(decision.reasons.size <= 3)
        assertTrue(decision.reasons.all { it.severity > 0 })
        val lines = Explanation.reasons(decision)
        assertEquals(decision.reasons.size, lines.size)
        assertFalse(lines.any { it.contains("Trusted", ignoreCase = true) })
    }
}
