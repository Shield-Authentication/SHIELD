package com.group20.shield.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import com.group20.shield.Screen
import com.group20.shield.ShieldViewModel

@Composable
fun BackupScreen(vm:ShieldViewModel) {
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> if(uri!=null)vm.exportBackup(uri) }
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null)vm.inspectBackup(uri) }
    Page {
        TopBar("Backup & restore",onBack={vm.go(Screen.SECURITY)})
        ScreenTitle("Your optional safety copy", "Online sign-in remains the main way to access your account.")
        Text("Save an encrypted file containing your documents, PDFs and notes, including private items. It contains no passwords, PINs, recovery keys or sign-in sessions. Up to 100 items and 32 MB total; each PDF up to 20 MB.",fontSize=13.sp,color=ShieldColors.Muted)
        Text("Restore requires an internet connection and normal sign-in to the same account. Existing items stay; identical copies are skipped. If interrupted, retry the file to finish.",fontSize=13.sp,color=ShieldColors.Muted)
        if(vm.restorePreview==null) {
            ShieldField(vm.backupPassphrase,{vm.backupPassphrase=it},"Backup passphrase",isPassword=true,supporting="For a new copy, choose 12+ characters. For restore, enter the file’s passphrase.")
            ShieldField(vm.backupConfirm,{vm.backupConfirm=it},"Confirm new backup passphrase",isPassword=true,supporting="Needed only when saving a new copy.")
            Text("Keep this passphrase separately from the file. SHIELD cannot recover it. Saving a copy does not happen automatically.",fontSize=12.sp,color=ShieldColors.Amber)
            Feedback(vm)
            if(vm.backupStatus.isNotBlank())Text(vm.backupStatus,color=ShieldColors.Cyan)
            PrimaryButton("Save encrypted safety copy",{runCatching{save.launch("SHIELD-safety-copy.shieldbackup")}.onFailure{vm.reportError("No file picker is available.")}},enabled=vm.backupPassphrase.length>=12&&vm.backupPassphrase==vm.backupConfirm,busy=vm.busy)
            PrimaryButton("Choose a safety copy to restore",{runCatching{open.launch(arrayOf("*/*"))}.onFailure{vm.reportError("No file picker is available.")}},enabled=vm.backupPassphrase.isNotEmpty(),busy=vm.busy,color=ShieldColors.CardRaised,textColor=ShieldColors.Text)
        } else {
            val copy=vm.restorePreview!!
            InfoCard("Ready to restore", "${copy.items.size} items for ${copy.account}. Private markings are preserved. No account data has been changed yet.",accent=ShieldColors.Card)
            Feedback(vm)
            if(vm.backupStatus.isNotBlank())Text(vm.backupStatus,color=ShieldColors.Cyan)
            PrimaryButton("Restore missing items",{vm.restoreBackup()},busy=vm.busy)
            PrimaryButton("Cancel restore",{vm.cancelRestore()},enabled=!vm.busy,color=ShieldColors.CardRaised,textColor=ShieldColors.Text)
        }
    }
}
