package com.group20.shield.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.group20.shield.BuildConfig
import com.group20.shield.Screen
import com.group20.shield.ShieldViewModel
import com.group20.shield.platform.DeviceAuth
import kotlinx.coroutines.delay

@Composable
fun WelcomeScreen(vm: ShieldViewModel) {
    Page {
        Brand("Secure Human Identity with Explainable Login and Duress")
        Spacer(Modifier.height(6.dp))
        ScreenTitle(
            "Create your account",
            "Your account and documents stay connected across your devices. Includes fictional example documents."
        )
        ShieldField(vm.email, { vm.email = it }, "Email", keyboardType = KeyboardType.Email)
        ShieldField(vm.setupPassword, { vm.setupPassword = it }, "Password (12+ characters)", isPassword = true)
        ShieldField(vm.setupConfirm, { vm.setupConfirm = it }, "Confirm password", isPassword = true)
        AuthenticatorPinFields(vm)
        Feedback(vm)
        PrimaryButton("Create account", { vm.createAccount() }, busy = vm.busy)
        TextButton(onClick = { vm.go(Screen.EMAIL) }) {
            Text("I already have an account", color = ShieldColors.Cyan)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmailScreen(vm: ShieldViewModel) {
    Page {
        Brand()
        Spacer(Modifier.height(10.dp))
        ScreenTitle("Sign in", "Enter your email to continue.")
        ShieldField(vm.email, { vm.email = it }, "Email", keyboardType = KeyboardType.Email)
        Feedback(vm)
        PrimaryButton("Continue", { vm.beginSignIn() }, busy = vm.busy)
        TextButton(onClick = { vm.go(Screen.WELCOME) }) {
            Text("New here? Create an account", color = ShieldColors.Cyan)
        }
        TextButton(onClick = { vm.go(Screen.RECOVERY) }) { Text("Forgot your password?", color = ShieldColors.Muted) }
        Spacer(Modifier.height(24.dp))
        if (BuildConfig.DEBUG && vm.demoActive()) {
            Text(
                "Test context active — sign-in bands are being overridden.",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 11.sp,
                color = ShieldColors.Amber
            )
        }
        Text(
            "S.H.I.E.L.D. ${BuildConfig.VERSION_NAME} · test build",
            fontSize = 11.sp,
            color = ShieldColors.Muted,
            modifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = { if (BuildConfig.DEBUG) vm.go(Screen.DEMO) }
            )
        )
        Text(
            "Connected to the SHIELD service · HTTPS",
            fontSize = 11.sp,
            color = ShieldColors.Muted
        )
    }
}

@Composable
fun PasswordScreen(vm: ShieldViewModel) {
    Page {
        TopBar("Sign in", onBack = { vm.restart() })
        StepRail(vm.requiredSteps, vm.currentStep)
        Spacer(Modifier.height(8.dp))
        ScreenTitle("Enter your password")
        ShieldField(vm.password, { vm.password = it }, "Password", isPassword = true)
        WhyRow { vm.openWhy() }
        Feedback(vm)
        PrimaryButton("Continue", { vm.submitPassword() }, busy = vm.busy)
        TextButton(onClick = { vm.restart() }) {
            Text("Start over", color = ShieldColors.Muted)
        }
    }
}

@Composable
fun OtpScreen(vm: ShieldViewModel) {
    val context = LocalContext.current
    Page {
        TopBar("Sign in", onBack = { vm.restart() })
        StepRail(vm.requiredSteps, vm.currentStep)
        Spacer(Modifier.height(8.dp))
        ScreenTitle("Enter the verification code")
        Text(
            "Open the code generator below. No second phone or SMS is needed.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 14.sp
        )
        ShieldField(
            vm.code,
            { entered -> vm.code = entered.filter { it.isDigit() }.take(6) },
            "6-digit code",
            keyboardType = KeyboardType.Number
        )
        vm.codeAttemptsLeft?.let {
            Text("$it attempts left for this code.", color = ShieldColors.Amber, fontSize = 12.sp)
        }
        WhyRow { vm.openWhy() }
        Feedback(vm)
        PrimaryButton("Continue", { vm.submitCode() }, busy = vm.busy)
        PrimaryButton("Open code generator", { vm.openGenerator() }, busy = vm.busy, color = ShieldColors.Blue, textColor = ShieldColors.Text)
        Text("Unlock it with the separate authenticator PIN you chose for your SHIELD account. It automatically generates the code for this sign-in.", fontSize = 12.sp, color = ShieldColors.Muted)
        TextButton(onClick = { vm.restart() }) {
            Text("Start over", color = ShieldColors.Muted)
        }
    }
}

@Composable
fun BiometricScreen(vm: ShieldViewModel) {
    val context = LocalContext.current
    val mode = DeviceAuth.mode(context)

    var promptOpen by androidx.compose.runtime.remember { mutableStateOf(false) }
    fun verifyNow() {
        if (promptOpen || vm.busy) return
        val activity = context as? FragmentActivity ?: return
        promptOpen = true
        try {
            DeviceAuth.prompt(activity, "Confirm it's you", "Verify to continue to your account") { result, bound ->
                promptOpen = false
                vm.onBiometricOutcome(result, bound)
            }
        } catch (e: Exception) {
            promptOpen = false
            vm.reportError("Device verification could not start. Check your Android screen lock or biometric setup.")
        }
    }

    Page {
        TopBar("Sign in", onBack = { vm.restart() })
        StepRail(vm.requiredSteps, vm.currentStep)
        Spacer(Modifier.height(12.dp))
        Icon(
            Icons.Filled.Fingerprint,
            contentDescription = null,
            tint = ShieldColors.Cyan,
            modifier = Modifier.size(48.dp)
        )
        ScreenTitle("Confirm it's you", "Use your ${DeviceAuth.label(context)} to continue on this device.")
        Text(
            "This confirms the person holding this enrolled device. It is not your password, " +
                "and it is never sent anywhere.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp
        )
        if (mode == DeviceAuth.Mode.UNAVAILABLE) {
            Text(
                "This device can't perform a verification prompt. Use your password instead.",
                color = ShieldColors.Amber,
                fontSize = 13.sp
            )
        }
        Feedback(vm)
        if (mode != DeviceAuth.Mode.UNAVAILABLE) {
            PrimaryButton("Verify", { verifyNow() }, busy = vm.busy || promptOpen, color = ShieldColors.Blue, textColor = ShieldColors.Text)
        }
        if (vm.canUsePasswordAlternative) TextButton(onClick = { vm.usePasswordInstead() }) {
            Text("Use password instead", color = ShieldColors.Cyan)
        }
        TextButton(onClick = { vm.restart() }) {
            Text("Start over", color = ShieldColors.Muted)
        }
    }
}

@Composable
fun RecoveryScreen(vm: ShieldViewModel) {
 Page {
  TopBar("Forgot your password?", onBack = { vm.go(Screen.EMAIL) })
  Text("Use the recovery key saved when you created your account. No email service is connected.", fontSize = 13.sp, color = ShieldColors.Muted)
  ShieldField(vm.email, { vm.email = it }, "Email", keyboardType = KeyboardType.Email)
  ShieldField(vm.recoveryInput, { vm.recoveryInput = it }, "Recovery key", isPassword = true)
  ShieldField(vm.setupPassword, { vm.setupPassword = it }, "New password (12+ characters)", isPassword = true)
  ShieldField(vm.setupConfirm, { vm.setupConfirm = it }, "Confirm password", isPassword = true)
  AuthenticatorPinFields(vm)
  Feedback(vm)
  PrimaryButton("Reset password", { vm.recover() }, busy = vm.busy)
 }
}


@Composable
fun AuthenticatorPinFields(vm: ShieldViewModel) {
 ShieldField(vm.setupPin, { vm.setupPin = it.filter(Char::isDigit).take(6) }, "Authenticator PIN (6 digits)", isPassword = true, keyboardType = KeyboardType.NumberPassword,
     supporting = "Choose a separate PIN for SHIELD's generator. This is not your Android screen-lock PIN or the generated code.")
 ShieldField(vm.setupPinConfirm, { vm.setupPinConfirm = it.filter(Char::isDigit).take(6) }, "Confirm authenticator PIN", isPassword = true, keyboardType = KeyboardType.NumberPassword)
}

@Composable
fun GeneratorScreen(vm: ShieldViewModel) {
 var now by androidx.compose.runtime.remember { mutableStateOf(System.currentTimeMillis()) }
 LaunchedEffect(vm.generatedCode) { while(vm.generatedCode != null) { now = System.currentTimeMillis(); delay(1000) } }
 Page {
  TopBar("SHIELD code generator", onBack = { vm.closeGenerator() })
  if (vm.generatedCode == null) {
   ScreenTitle("Unlock your generator", "Enter your separate SHIELD authenticator PIN.")
   ShieldField(vm.generatorPin, { vm.generatorPin = it.filter(Char::isDigit).take(6) }, "Authenticator PIN", isPassword = true, keyboardType = KeyboardType.NumberPassword)
   Feedback(vm)
   PrimaryButton("Unlock generator", { vm.unlockGenerator() }, busy = vm.busy, color = ShieldColors.Blue, textColor = ShieldColors.Text)
   Text("Use the PIN chosen when creating this online account or in Security & Access. No second device is required.", fontSize = 12.sp, color = ShieldColors.Muted)
   if (!vm.generatorConfigured) Text("Older accounts: configure a generator PIN after a normal sign-in, or use your saved recovery key to set one.", fontSize = 12.sp, color = ShieldColors.Amber)
  } else {
   val seconds = ((vm.generatorExpiresAt - now) / 1000).coerceAtLeast(0)
   ScreenTitle("Your verification code")
   androidx.compose.foundation.text.selection.SelectionContainer {
    Text(vm.generatedCode ?: "", fontSize = 42.sp, color = ShieldColors.Cyan, letterSpacing = 6.sp)
   }
   Text(if (seconds > 0) "Expires in ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" else "This sign-in expired. Start again.", color = ShieldColors.Muted)
   Text("Generated automatically by SHIELD for this sign-in only.", fontSize = 13.sp)
   Feedback(vm)
   PrimaryButton("Use this code", { vm.useGeneratedCode() }, enabled = seconds > 0, busy = vm.busy)
  }
 }
}

@Composable
fun GeneratorSetupScreen(vm: ShieldViewModel) {
 Page {
  TopBar("Code generator", onBack = { vm.go(Screen.SECURITY) })
  Text("Set or change the authenticator PIN for your online SHIELD account. It unlocks the generator when verification asks for a code, including on a new phone.", fontSize = 13.sp, color = ShieldColors.Muted)
  ShieldField(vm.currentPassword, { vm.currentPassword = it }, "Your current password", isPassword = true)
  AuthenticatorPinFields(vm)
  Feedback(vm)
  PrimaryButton("Save authenticator PIN", { vm.saveGeneratorPin() }, busy = vm.busy)
 }
}
