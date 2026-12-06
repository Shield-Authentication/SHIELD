package com.group20.shield.data

enum class Scope { FULL, RESTRICTED }

data class UserRow(
    val id: String,
    val email: String,
    val pwHash: ByteArray,
    val pwSalt: ByteArray,
    val duressHash: ByteArray?,
    val duressSalt: ByteArray?,
    val totpSecret: ByteArray,
    val authPin: String,
    val lastCountry: String?,
    val lastTz: String?,
    val lastTransport: String?,
    val createdAt: Long
) {
    // Data classes with ByteArray need explicit equals/hashCode to avoid the
    // default reference comparison. Kept simple: identity comparisons are never
    // used for credentials in this codebase.
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = id.hashCode()
}

data class DeviceRow(
    val id: String,
    val label: String,
    val model: String,
    val sdk: Int,
    val fingerprint: String,
    val trusted: Boolean,
    val flagged: Boolean,
    val firstSeen: Long,
    val lastSeen: Long
)

data class SessionRow(
    val id: String,
    val userId: String,
    val deviceId: String,
    val scope: Scope,
    val createdAt: Long,
    val lastActive: Long,
    val revokedAt: Long?
) {
    val isActive: Boolean get() = revokedAt == null

    fun touch(): SessionRow = copy(lastActive = System.currentTimeMillis())
}

data class AuthTxRow(
    val id: String,
    val userId: String,
    val deviceFp: String,
    val band: String,
    val requiredSteps: List<String>,
    val completedSteps: List<String>,
    val codes: List<String>,
    val severity: Int,
    val policyVersion: String,
    val challengeId: String?,
    val expiresAt: Long,
    val state: String
)

data class EventRow(
    val id: String,
    val type: String,
    val deviceId: String?,
    val band: String?,
    val codes: String?,
    val createdAt: Long
)

data class DocumentRow(
    val id: String,
    val title: String,
    val body: String,
    val sensitive: Boolean
)

data class DocumentFileRow(
    val id: String,
    val title: String,
    val mime: String,
    val size: Long,
    val pages: Int,
    val sensitive: Boolean,
    val createdAt: Long
)

/** A decrypted copy of a stored file, handed to the UI only to open it. */
data class ExportedFile(val file: java.io.File, val mime: String)

data class NoteRow(
    val id: String,
    val title: String,
    val body: String
)

data class ChallengeRow(
    val id: String,
    val userId: String,
    val deviceId: String,
    val attempts: Int,
    val consumed: Boolean,
    val expiresAt: Long
)
