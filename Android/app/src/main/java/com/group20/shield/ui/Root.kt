package com.group20.shield.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.group20.shield.Screen
import com.group20.shield.ShieldViewModel
import com.group20.shield.domain.Explanation
import kotlinx.coroutines.delay

@Composable
fun ShieldRoot(vm: ShieldViewModel) {
    // Hardware back navigates instead of closing the app mid-flow.
    BackHandler(
        enabled = vm.screen != Screen.HOME && vm.screen != Screen.EMAIL && vm.screen != Screen.WELCOME
    ) { vm.navigateBack() }

    // Foreground session ticker: enforces the 30-minute idle timeout and ends
    // the UI session if the row was revoked elsewhere.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, vm.session?.id) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (vm.session != null) { delay(30_000); vm.checkSession() }
        }
    }

    Surface(color = ShieldColors.Midnight, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            when (vm.screen) {
                Screen.WELCOME -> WelcomeScreen(vm)
                Screen.EMAIL -> EmailScreen(vm)
                Screen.PASSWORD -> PasswordScreen(vm)
                Screen.OTP -> OtpScreen(vm)
                Screen.BIOMETRIC -> BiometricScreen(vm)
                Screen.HOME -> HomeScreen(vm)
                Screen.SECURITY -> SecurityScreen(vm)
                Screen.DEVICES -> DevicesScreen(vm)
                Screen.ACTIVITY -> ActivityScreen(vm)
                Screen.PRIVACY -> PrivacyScreen(vm)
                Screen.DURESS_SETUP -> DuressSetupScreen(vm)
                Screen.ADD_DOCUMENT -> AddDocumentScreen(vm)
                Screen.DEMO -> DemoScreen(vm)
                Screen.RECOVERY -> RecoveryScreen(vm)
                Screen.GENERATOR -> GeneratorScreen(vm)
                Screen.GENERATOR_SETUP -> GeneratorSetupScreen(vm)
                Screen.PDF_VIEW -> PdfScreen(vm)
                Screen.BACKUP -> BackupScreen(vm)
            }
            if (vm.whyOpen) WhyDialog(vm)
            vm.recoveryKey?.let { key ->
                AlertDialog(onDismissRequest = {}, title = { Text("Save your recovery key") },
                    text = { SelectionContainer { Text("Keep this private. It is shown only once.\n\n" + key) } },
                    confirmButton = { TextButton(onClick = { vm.recoveryKey = null }) { Text("I saved it") } })
            }
        }
    }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
fun Brand(subtitle: String? = null) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Shield,
                contentDescription = null,
                tint = ShieldColors.Cyan,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("S.H.I.E.L.D.", style = MaterialTheme.typography.headlineSmall)
        }
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp)
        }
    }
}

@Composable
fun Feedback(vm: ShieldViewModel) {
    vm.error?.let { Text(it, color = ShieldColors.Red, fontSize = 14.sp) }
    vm.notice?.let { Text(it, color = ShieldColors.Green, fontSize = 14.sp) }
}

@Composable
private fun WhyDialog(vm: ShieldViewModel) {
    val decision = vm.decision
    Dialog(onDismissRequest = { vm.dismissWhy() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .background(ShieldColors.Card, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Why am I being asked?", style = MaterialTheme.typography.headlineSmall, fontSize = 18.sp)
            if (decision != null) {
                Text(if (decision.band == com.group20.shield.domain.Band.LOW) "Your device and sign-in context are familiar." else "We need additional verification for this sign-in.", style = MaterialTheme.typography.bodyLarge, fontSize = 15.sp)
                if (vm.signInReasons.isNotEmpty()) {
                    Divider()
                    vm.signInReasons.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("•", color = ShieldColors.Cyan, fontSize = 15.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium, fontSize = 14.sp)
                        }
                    }
                }
                Divider()
                Text(
                    "The SHIELD service considers your registered device, connection context, recent attempts and your reports. No biometric image is uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 12.sp
                )
            }
            TextButton(
                onClick = { vm.dismissWhy() },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Got it", color = ShieldColors.Cyan)
            }
        }
    }
}
