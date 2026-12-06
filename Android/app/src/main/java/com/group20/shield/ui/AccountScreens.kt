package com.group20.shield.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group20.shield.BuildConfig
import com.group20.shield.Screen
import com.group20.shield.ShieldViewModel
import com.group20.shield.data.DeviceRow
import com.group20.shield.data.DocumentFileRow
import com.group20.shield.data.EventRow
import com.group20.shield.data.SessionRow
import com.group20.shield.domain.Band
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFormat = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

private fun stamp(millis: Long): String = timeFormat.format(Date(millis))

@Composable
fun HomeScreen(vm: ShieldViewModel) {
    val docs = remember(vm.dataVersion) { vm.documents() }
    val files = remember(vm.dataVersion) { vm.files() }
    val notes = remember(vm.dataVersion) { vm.notes() }
    val openContext = LocalContext.current
    Page {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = ShieldColors.Cyan, modifier = Modifier.width(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("S.H.I.E.L.D.", style = MaterialTheme.typography.headlineSmall, fontSize = 18.sp)
        }
        androidx.compose.foundation.text.selection.SelectionContainer { Text(vm.accountEmail(), style = MaterialTheme.typography.titleMedium) }
        Text(vm.deviceLabel(), fontSize = 12.sp, color = ShieldColors.Muted)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Documents", (docs.size + files.size).toString(), Modifier.weight(1f))
            StatCard("Notes", notes.size.toString(), Modifier.weight(1f))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Documents")
            Spacer(Modifier.weight(1f))
            if (vm.canEditDocuments()) {
                TextButton(onClick = { vm.newDocument() }) {
                    Text("Add", color = ShieldColors.Cyan, fontSize = 14.sp)
                }
            }
        }
        if (docs.isEmpty()) {
            Text(
                if (vm.canEditDocuments()) "Nothing saved yet. Tap Add to store an ID, a card or a note."
                else "Nothing here yet.",
                fontSize = 13.sp,
                color = ShieldColors.Muted
            )
        }
        docs.forEach { doc ->
            DocumentCard(
                title = doc.title,
                value = doc.body,
                sensitive = doc.sensitive,
                showDelete = vm.canEditDocuments(),
                onDelete = { vm.deleteDocument(doc.id) }
            )
        }
        files.forEach { file ->
            FileDocumentCard(
                file = file,
                showActions = vm.canEditDocuments(),
                onOpen = { vm.openPdf(file.id) },
                onDelete = { vm.deleteFile(file.id) }
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Notes")
            Spacer(Modifier.weight(1f))
            if (vm.canEditDocuments()) TextButton(onClick = { vm.newDocument(true) }) { Text("Add", color = ShieldColors.Cyan, fontSize = 14.sp) }
        }
        notes.forEach { note ->
            InfoCard(title = note.title, body = note.body, accent = ShieldColors.Surface)
            if (vm.canEditDocuments()) TextButton(onClick = { vm.deleteDocument(note.id) }) { Text("Delete note", color = ShieldColors.Red, fontSize = 12.sp) }
        }

        if (!vm.isRestricted) {
            TextButton(onClick = { vm.refreshAccount() }) { Text("Refresh account", color = ShieldColors.Cyan) }
            Spacer(Modifier.height(6.dp))
            InfoCard(
                title = "Security & Access",
                body = "Devices, recent activity, privacy information and restricted access.",
                icon = Icons.Filled.Security,
                accent = ShieldColors.CardRaised,
                onClick = { vm.go(Screen.SECURITY) }
            )
        }

        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            "Sign out",
            { vm.signOut() },
            color = ShieldColors.CardRaised,
            textColor = ShieldColors.Text
        )
        Feedback(vm)
    }
}

@Composable
private fun DocumentCard(
    title: String,
    value: String,
    sensitive: Boolean,
    showDelete: Boolean,
    onDelete: () -> Unit
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShieldColors.Card, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
            if (sensitive) {
                Spacer(Modifier.width(8.dp))
                Text("private", fontSize = 10.sp, color = ShieldColors.Amber)
            }
            Spacer(Modifier.weight(1f))
            if (showDelete) {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = ShieldColors.Red, fontSize = 12.sp)
                }
            }
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun FileDocumentCard(
    file: DocumentFileRow,
    showActions: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShieldColors.Card, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(file.title, style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
            if (file.sensitive) {
                Spacer(Modifier.width(8.dp))
                Text("private", fontSize = 10.sp, color = ShieldColors.Amber)
            }
            Spacer(Modifier.weight(1f))
            if (showActions) {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = ShieldColors.Red, fontSize = 12.sp)
                }
            }
        }
        Text(
            "PDF · " + (if (file.pages > 1) "${file.pages} pages · " else "") + humanSize(file.size),
            fontSize = 12.sp,
            color = ShieldColors.Muted
        )
        TextButton(onClick = onOpen) {
            Text("Open", color = ShieldColors.Cyan, fontSize = 13.sp)
        }
    }
}

@Composable
fun AddDocumentScreen(vm: ShieldViewModel) {
    val context = LocalContext.current
    val workScope = rememberCoroutineScope()
    var pendingCapture by remember { mutableStateOf<File?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val page = pendingCapture
        pendingCapture = null
        if (saved && page != null && page.length() > 0L) {
            vm.addCapturedPage(page.absolutePath)
        } else {
            page?.delete()
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        workScope.launch {
            val copied = withContext(Dispatchers.IO) { copyPickedFile(context, uri) }
            if (copied != null) vm.attachPdf(copied.absolutePath, copied.name)
            else vm.reportError("That PDF could not be read, or is larger than 20 MB.")
        }
    }

    Page {
        TopBar(if (vm.addingNote) "Add a note" else "Add a document", onBack = { vm.clearAttachments(); vm.backToHome() })
        Text(
            if (vm.addingNote) "Write a note and save it to your SHIELD account. Private notes are hidden in restricted access." else "Saved to your online SHIELD account. Document bodies are encrypted with a server-held key. Scan pages or attach a PDF up to 20 MB.",
            fontSize = 12.sp,
            color = ShieldColors.Muted
        )
        if (!vm.addingNote) PrimaryButton(
            "Scan a page with the camera",
            {
                val page = newCaptureFile(context)
                pendingCapture = page
                runCatching { camera.launch(fileUri(context, page)) }
                    .onFailure {
                        pendingCapture = null
                        vm.reportError("No camera app is available on this device.")
                    }
            },
            color = ShieldColors.Blue,
            textColor = ShieldColors.Text
        )
        if (!vm.addingNote) PrimaryButton(
            "Choose a PDF file",
            {
                runCatching { picker.launch(arrayOf("application/pdf")) }
                    .onFailure { vm.reportError("No file picker is available on this device.") }
            },
            color = ShieldColors.CardRaised,
            textColor = ShieldColors.Text
        )

        val pages = vm.capturedPages.size
        val picked = vm.pickedPdfPath
        if (pages > 0 || picked != null) {
            InfoCard(
                title = "Attached to this document",
                body = when {
                    picked != null -> "A PDF is ready. Save to upload it to your account."
                    pages == 1 -> "1 page captured. Scan more pages, or save."
                    else -> "$pages pages captured. They become one PDF when you save."
                },
                accent = ShieldColors.Surface
            )
            TextButton(onClick = { vm.clearAttachments() }) {
                Text("Clear the attachment", color = ShieldColors.Amber, fontSize = 13.sp)
            }
        }

        ShieldField(vm.docTitle, { vm.docTitle = it }, if (vm.addingNote) "Note title" else "Name, e.g. PAN card")
        ShieldField(
            vm.docValue, { vm.docValue = it },
            if (vm.addingNote) "Note" else "Details (optional if you attach a scan or PDF)",
            supporting = "Number, expiry, issuer — whatever you need to look up later."
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text("Private", fontSize = 15.sp)
                Text(
                    "Hidden in a limited session.",
                    fontSize = 12.sp,
                    color = ShieldColors.Muted
                )
            }
            Switch(
                checked = vm.docSensitive,
                onCheckedChange = { vm.docSensitive = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ShieldColors.Midnight,
                    checkedTrackColor = ShieldColors.Cyan
                )
            )
        }
        Feedback(vm)
        PrimaryButton(if (vm.addingNote) "Save note" else "Save document", { vm.saveDocument() }, busy = vm.busy)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .background(ShieldColors.Card, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, fontSize = 12.sp, color = ShieldColors.Muted)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), fontSize = 11.sp, color = ShieldColors.Muted, letterSpacing = 1.sp)
}

@Composable
fun SecurityScreen(vm: ShieldViewModel) {
    Page {
        TopBar("Security & Access", onBack = { vm.backToHome() })
        MenuRow("Backup & restore", "Optional encrypted copy of documents and notes", Icons.Filled.Shield) { vm.go(Screen.BACKUP) }
        MenuRow("Code generator", if (vm.generatorConfigured) "Authenticator PIN configured" else "Set up your authenticator PIN", Icons.Filled.Lock) { vm.go(Screen.GENERATOR_SETUP) }
        MenuRow("Trusted devices", "Review devices, remove trust, sign out", Icons.Filled.Devices) { vm.go(Screen.DEVICES) }
        MenuRow("Recent security activity", "Sign-ins, step-ups and security actions", Icons.Filled.History) { vm.go(Screen.ACTIVITY) }
        MenuRow("Privacy & sign-in data", "What we look at, and what we never collect", Icons.Filled.PrivacyTip) { vm.go(Screen.PRIVACY) }
        MenuRow(
            "Restricted access",
            if (remember(vm.dataVersion) { vm.hasDuress() }) "Credential configured" else "Not configured",
            Icons.Filled.Lock
        ) { vm.go(Screen.DURESS_SETUP) }
        Divider()
        TextButton(onClick = { vm.signOutOtherSessions() }) {
            Text("Sign out all other sessions", color = ShieldColors.Cyan)
        }
        Spacer(Modifier.height(4.dp))
        PrimaryButton("Sign out", { vm.signOut() }, color = ShieldColors.CardRaised, textColor = ShieldColors.Text)
        Feedback(vm)
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShieldColors.Card, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = ShieldColors.Cyan, modifier = Modifier.width(22.dp))
        Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = ShieldColors.Muted)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = ShieldColors.Muted, modifier = Modifier.width(18.dp))
    }
}

@Composable
fun DevicesScreen(vm: ShieldViewModel) {
    val devices = remember(vm.dataVersion) { vm.devices() }
    val sessions = remember(vm.dataVersion) { vm.sessions() }
    Page {
        TopBar("Trusted devices", onBack = { vm.go(Screen.SECURITY) })
        if (devices.isEmpty()) {
            Text("No devices yet.", fontSize = 13.sp, color = ShieldColors.Muted)
        }
        devices.forEach { device ->
            DeviceCard(
                device = device,
                sessions = sessions.filter { it.deviceId == device.id },
                onRemoveTrust = { vm.removeTrust(device.id) },
                onTrust = { vm.trustDevice(device.id) },
                onSignOut = { vm.signOutDevice(device.id) },
                onReport = { vm.reportNotMe(device.id) }
            )
        }
        Text(
            "Removing trust changes future sign-ins only. Use Sign out to end an active session.",
            fontSize = 12.sp,
            color = ShieldColors.Muted
        )
        Feedback(vm)
    }
}

@Composable
private fun DeviceCard(
    device: DeviceRow,
    sessions: List<SessionRow>,
    onRemoveTrust: () -> Unit,
    onTrust: () -> Unit,
    onSignOut: () -> Unit,
    onReport: () -> Unit
) {
    val active = sessions.any { it.isActive }
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShieldColors.Card, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(device.label, style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
        Text(
            device.model.ifBlank { "Unknown model" } + if (device.sdk > 0) " · Android API ${device.sdk}" else "",
            fontSize = 12.sp,
            color = ShieldColors.Muted
        )
        Text(
            (if (device.trusted) "Trusted device" else "Not trusted") +
                (if (device.flagged) " · reported as not you" else "") +
                (if (active) " · session active" else ""),
            fontSize = 12.sp,
            color = if (device.trusted) ShieldColors.Green else ShieldColors.Amber
        )
        Text("Last seen ${stamp(device.lastSeen)}", fontSize = 11.sp, color = ShieldColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (device.trusted) {
                TextButton(onClick = onRemoveTrust) { Text("Remove trust", color = ShieldColors.Amber, fontSize = 13.sp) }
            } else {
                TextButton(onClick = onTrust) { Text("Trust again", color = ShieldColors.Green, fontSize = 13.sp) }
            }
            if (active) {
                TextButton(onClick = onSignOut) { Text("Sign out", color = ShieldColors.Cyan, fontSize = 13.sp) }
                TextButton(onClick = onReport) { Text("This wasn't me", color = ShieldColors.Red, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
fun ActivityScreen(vm: ShieldViewModel) {
    val events = remember(vm.dataVersion) { vm.activity() }
    Page {
        TopBar("Recent security activity", onBack = { vm.go(Screen.SECURITY) })
        if (events.isEmpty()) Text("No activity yet.", fontSize = 13.sp, color = ShieldColors.Muted)
        events.forEach { EventRowItem(it, vm) }
        Text(
            "Passwords, codes and the restricted credential are never written to this log.",
            fontSize = 11.sp,
            color = ShieldColors.Muted
        )
        Feedback(vm)
    }
}

@Composable
private fun EventRowItem(event: EventRow, vm: ShieldViewModel) {
    var expanded by remember(event.id) { mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxWidth().background(ShieldColors.Surface, RoundedCornerShape(12.dp)).clickable { expanded = !expanded }.padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(labelFor(event.type), fontSize = 14.sp, color = ShieldColors.Text)
                Text(stamp(event.createdAt), fontSize = 11.sp, color = ShieldColors.Muted)
            }
            event.band?.let { name -> runCatching { Band.valueOf(name) }.getOrNull()?.let { BandChip(it) } }
        }
        if (expanded) {
            val device = vm.devices().firstOrNull { it.id == event.deviceId }
            device?.let { Text(it.label, fontSize = 12.sp, color = ShieldColors.Muted) }
            val detail = runCatching { org.json.JSONObject(event.codes ?: "{}") }.getOrNull()
            detail?.optString("method")?.takeIf { it.isNotBlank() }?.let { method ->
                Text(method.replace("BIOMETRIC", "Device verification").replace("PASSWORD", "Password").replace("CODE", "Code"), fontSize = 12.sp)
            }
            if (event.type == "SIGN_IN" && device != null && vm.sessions().any { it.deviceId == device.id && it.isActive }) {
                Row {
                    TextButton(onClick = { vm.signOutDevice(device.id) }) { Text("Sign out", color = ShieldColors.Cyan, fontSize = 12.sp) }
                    TextButton(onClick = { vm.reportNotMe(device.id) }) { Text("This wasn't me", color = ShieldColors.Red, fontSize = 12.sp) }
                }
            }
        }
    }
}

private fun labelFor(type: String): String = when (type) {
    "SIGN_IN" -> "Sign-in verified"
    "DEVICE_REPORTED" -> "Device reported as not you"
    "ACCOUNT_CREATED" -> "Account created"
    "SIGN_IN_STARTED" -> "Sign-in started"
    "PASSWORD_OK" -> "Password verified"
    "PASSWORD_FAILED" -> "Password not accepted"
    "CODE_OK" -> "Verification code accepted"
    "CODE_FAILED" -> "Verification code not accepted"
    "BIOMETRIC_OK" -> "Device verification passed"
    "BIOMETRIC_FAILED" -> "Device verification failed"
    "AUTH_SUCCESS_FULL" -> "Signed in"
    "AUTH_SUCCESS_RESTRICTED" -> "Signed in (limited session)"
    "AUTH_ABANDONED" -> "Sign-in abandoned"
    "TRUST_REMOVED" -> "Trust removed from a device"
    "SESSION_REVOKED" -> "A session was signed out"
    "OTHER_SESSIONS_REVOKED" -> "Other sessions were signed out"
    "NOT_ME_REPORTED" -> "Reported as not you"
    "SIGNED_OUT" -> "Signed out"
    "DURESS_CONFIGURED" -> "Restricted credential set"
    "DURESS_REMOVED" -> "Restricted credential removed"
    "RESTRICTED_BLOCKED_ACCESS" -> "Blocked access attempt"
    "STEP_DOWNGRADED" -> "Password used instead of the device check"
    "TRUST_GRANTED" -> "Trust restored on a device"
    "SESSION_EXPIRED" -> "Session ended after inactivity"
    "LOCKOUT_REJECTED" -> "Sign-in refused during a pause"
    "BIOMETRIC_UNAVAILABLE" -> "Device check unavailable, remaining steps used"
    "BIOMETRIC_UNBOUND" -> "Device verification passed (binding not verified)"
    "DOCUMENT_ADDED" -> "Document saved"
    "DOCUMENT_DELETED" -> "Document deleted"
    else -> type.lowercase().replace('_', ' ')
}

@Composable
fun PrivacyScreen(vm: ShieldViewModel) {
    val categories = vm.privacyCategories()
    Page {
        TopBar("Privacy & sign-in data", onBack = { vm.go(Screen.SECURITY) })
        ScreenTitle("What we look at", "Information used by SHIELD to protect your account.")
        categories.forEach { InfoCard(title = "•", body = it, accent = ShieldColors.Card) }
        InfoCard(
            title = "What we never collect",
            body = "No GPS, contacts, messages, browsing history or advertising identifier. Biometric images stay on your phone. Account and sign-in data are sent to your SHIELD backend over HTTPS.",
            accent = ShieldColors.CardRaised,
            icon = Icons.Filled.Lock
        )
        InfoCard(
            title = "Connection context and privacy",
            body = "The hosting network supplies approximate country and connection information. No third-party threat-intelligence lookup is used. A changed connection alone is not proof of misuse.",
            accent = ShieldColors.Surface
        )
        Feedback(vm)
    }
}

@Composable
fun DuressSetupScreen(vm: ShieldViewModel) {
    val configured = remember(vm.dataVersion) { vm.hasDuress() }
    Page {
        TopBar("Restricted access", onBack = { vm.go(Screen.SECURITY) })
        Text(
            "Set a second credential for situations where you're forced to sign in. Using it at the " +
                "sign-in screen opens your account in a limited form: sensitive documents, devices, " +
                "activity and these settings are not available.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp
        )
        Text(
            "The sign-in looks ordinary. There is no banner, badge or warning, and the app never " +
                "says that a limited session is active. Signing out and signing in with your normal " +
                "password returns full access.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp
        )
        if (configured) {
            Text("A restricted credential is configured on this account.", color = ShieldColors.Green, fontSize = 13.sp)
        }
        ShieldField(vm.currentPassword, { vm.currentPassword = it }, "Your current password", isPassword = true)
        ShieldField(
            vm.newCredential, { vm.newCredential = it },
            "New restricted credential (8+ characters)", isPassword = true,
            supporting = "Use something different from your password. A PIN or phrase you can type under pressure."
        )
        ShieldField(vm.confirmCredential, { vm.confirmCredential = it }, "Confirm credential", isPassword = true)
        Feedback(vm)
        PrimaryButton("Save restricted credential", { vm.saveDuressCredential() }, busy = vm.busy)
        if (configured) {
            PrimaryButton(
                "Remove restricted credential",
                { vm.removeDuressCredential() },
                color = ShieldColors.CardRaised,
                textColor = ShieldColors.Red
            )
        }
    }
}

@Composable
fun DemoScreen(vm: ShieldViewModel) {
 Page {
  TopBar("Sign-in context", onBack = { vm.go(Screen.EMAIL) })
  Text("The SHIELD server selects verification automatically from real device and sign-in context.", color = ShieldColors.Muted)
 }
}
