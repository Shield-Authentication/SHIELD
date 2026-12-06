package com.group20.shield

import android.app.Application
import android.os.Build
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.group20.shield.data.*
import com.group20.shield.domain.*
import com.group20.shield.platform.DeviceAuth
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class Screen { WELCOME, EMAIL, PASSWORD, OTP, BIOMETRIC, HOME, SECURITY, DEVICES, ACTIVITY, PRIVACY, DURESS_SETUP, ADD_DOCUMENT, DEMO, RECOVERY, GENERATOR, GENERATOR_SETUP, PDF_VIEW, BACKUP }
private fun JSONArray.objects()=(0 until length()).map { getJSONObject(it) }
private fun JSONArray.strings()=(0 until length()).map { getString(it) }

/** Selected app UI backed by the remote SHIELD authority. Reads used by Compose are cached. */
class ShieldViewModel(app:Application):AndroidViewModel(app) {
    private val api=Remote(app)
    private var flow:JSONObject?=null
    var screen by mutableStateOf(Screen.EMAIL);private set
    var session by mutableStateOf<SessionRow?>(null);private set
    var decision by mutableStateOf<RiskDecision?>(null);private set
    var requiredSteps by mutableStateOf<List<AuthStep>>(emptyList());private set
    var currentStep by mutableStateOf<AuthStep?>(null);private set
    var challengeId by mutableStateOf<String?>(null);private set
    var busy by mutableStateOf(false);private set
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var whyOpen by mutableStateOf(false)
    var biometricTick by mutableStateOf(0);private set
    var codeAttemptsLeft by mutableStateOf<Int?>(null);private set
    var dataVersion by mutableStateOf(0);private set
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var code by mutableStateOf("")
    var setupPassword by mutableStateOf("")
    var setupConfirm by mutableStateOf("")
    var currentPassword by mutableStateOf("")
    var newCredential by mutableStateOf("")
    var confirmCredential by mutableStateOf("")
    var setupPin by mutableStateOf("")
    var setupPinConfirm by mutableStateOf("")
    var generatorPin by mutableStateOf("")
    var generatedCode by mutableStateOf<String?>(null); private set
    var generatorExpiresAt by mutableStateOf(0L); private set
    var generatorConfigured by mutableStateOf(false); private set
    var recoveryInput by mutableStateOf("")
    var recoveryKey by mutableStateOf<String?>(null)
    var docTitle by mutableStateOf("")
    var docValue by mutableStateOf("")
    var docSensitive by mutableStateOf(true)
    var openedPdf by mutableStateOf<File?>(null);private set
    var addingNote by mutableStateOf(false);private set
    var backupPassphrase by mutableStateOf("")
    var backupConfirm by mutableStateOf("")
    var backupStatus by mutableStateOf("");private set
    var restorePreview by mutableStateOf<SafetyCopy?>(null);private set
    var capturedPages by mutableStateOf(emptyList<String>());private set
    var pickedPdfPath by mutableStateOf<String?>(null);private set
    var pendingRequests by mutableStateOf<List<JSONObject>>(emptyList());private set
    var signInReasons by mutableStateOf<List<String>>(emptyList());private set
    private var docsCache=emptyList<DocumentRow>()
    private var filesCache=emptyList<DocumentFileRow>()
    private var notesCache=emptyList<NoteRow>()
    private var devicesCache=emptyList<DeviceRow>()
    private var activityCache=emptyList<EventRow>()
    private var sessionsCache=emptyList<SessionRow>()
    private var duressConfigured=false
    val isRestricted get()=session?.scope==Scope.RESTRICTED
    val canUsePasswordAlternative get()=flow?.optJSONArray("completed")?.strings()?.contains("PASSWORD")!=true

    init { task { withContext(Dispatchers.IO){api.restoreToken()};if(api.token!=null){acceptSession(call("session"));if(loadVault())screen=Screen.HOME} } }
    private suspend fun call(path:String,b:JSONObject?=null)=withContext(Dispatchers.IO){api.call(path,b)}
    private fun task(work:suspend()->Unit){
        if(busy)return
        busy=true;error=null
        viewModelScope.launch {try{work()}catch(e:Exception){
            if(e is CancellationException)throw e
            if(e is ApiException&&e.status==401&&api.token!=null){withContext(Dispatchers.IO){api.saveToken(null)};clearAccount();screen=Screen.EMAIL}
            error=if(e is ApiException)e.message else if(e is IllegalArgumentException)e.message else "Could not complete this action. Check your connection and try again."
        }finally{busy=false}}
    }
    private fun normalizedEmail()=java.text.Normalizer.normalize(email,java.text.Normalizer.Form.NFKC).replace(Regex("[\\u200B-\\u200D\\uFEFF]"),"").trim().lowercase(java.util.Locale.ROOT)
    private suspend fun body():JSONObject { email=normalizedEmail();return withContext(Dispatchers.IO){api.deviceBody()}.put("email",email) }
    private fun clearAccount(){clearBackup();openedPdf=null;generatorPin="";generatedCode=null;generatorConfigured=false;session=null;docsCache=emptyList();filesCache=emptyList();notesCache=emptyList();devicesCache=emptyList();sessionsCache=emptyList();activityCache=emptyList();pendingRequests=emptyList();duressConfigured=false;dataVersion++;clearExportCopies()}
    private fun clearExportCopies(){File(getApplication<Application>().cacheDir,"exports").listFiles()?.forEach{it.delete()}}
    private suspend fun acceptSession(s:JSONObject){
        if(s.has("token"))withContext(Dispatchers.IO){api.saveToken(s.getString("token"))}
        email=s.optString("email",email)
        session=SessionRow(s.getString("sessionId"),email,s.optString("deviceId"),Scope.valueOf(s.getString("scope")),System.currentTimeMillis(),System.currentTimeMillis(),null)
        flow=null;currentStep=null;requiredSteps=emptyList();password="";code=""
    }
    fun createAccount(){
        if(setupPassword!=setupConfirm){error="The two passwords don't match.";return}
        if(!Regex("[0-9]{6}").matches(setupPin)||setupPin!=setupPinConfirm){error="Choose and confirm a separate six-digit authenticator PIN.";return}
        task {
            val r=call("register",body().put("password",setupPassword).put("seedExamples",true).put("authenticatorPin",setupPin))
            acceptSession(r.getJSONObject("session"));recoveryKey=r.getString("recoveryKey")
            setupPassword="";setupConfirm="";setupPin="";setupPinConfirm="";generatorConfigured=true;notice="Account created online. Your example documents are fictional."
            if(loadVault())screen=Screen.HOME
        }
    }
    private fun applyFlow(f:JSONObject){
        flow=f;generatedCode=null;generatorPin="";generatorConfigured=f.optBoolean("generatorConfigured",generatorConfigured);requiredSteps=f.getJSONArray("steps").strings().map{AuthStep.valueOf(it)}
        currentStep=AuthStep.valueOf(f.getString("nextStep"));challengeId=f.getString("flowId")
        signInReasons=f.getJSONArray("reasons").strings()
        decision=RiskDecision(Band.valueOf(f.getString("band")),requiredSteps,emptyList(),0,"server-policy-v2")
        screen=when(currentStep){AuthStep.PASSWORD->Screen.PASSWORD;AuthStep.CODE->Screen.OTP;else->Screen.BIOMETRIC}
        if(screen==Screen.BIOMETRIC)biometricTick++
    }
    fun beginSignIn()=task {
        withContext(Dispatchers.IO){api.saveToken(null)};clearAccount()
        applyFlow(call("start",body()).getJSONObject("flow"));password="";code="";notice=null
    }
    private suspend fun verify(step:String,value:String){
        val f=flow?:throw IllegalArgumentException("Please start sign-in again.")
        val r=call("verify",JSONObject().put("flowId",f.getString("flowId")).put("step",step).put("value",value))
        password="";code=""
        if(r.has("session")){acceptSession(r.getJSONObject("session"));if(loadVault())screen=Screen.HOME}
        else applyFlow(r.getJSONObject("flow"))
    }
    fun submitPassword()=task {verify("PASSWORD",password)}
    fun submitCode()=task {verify("CODE",code)}
    fun onBiometricOutcome(outcome:DeviceAuth.Result,bound:Boolean){
        if(outcome!=DeviceAuth.Result.SUCCESS){error="Device verification was not completed. No access was granted.";return}
        task {val nonce=flow?.getString("nonce")?:throw IllegalArgumentException("Start again.");val signature=withContext(Dispatchers.Default){DeviceKey.sign(nonce)};verify("BIOMETRIC",signature)}
    }
    fun usePasswordInstead()=task {applyFlow(call("start",body().put("passwordAlternative",true)).getJSONObject("flow"))}
    fun retryBiometric(){if(!busy){error=null;biometricTick++}}
    fun openWhy(){whyOpen=true}
    fun dismissWhy(){whyOpen=false}
    fun restart(message:String?=null){if(busy)return;flow=null;decision=null;currentStep=null;requiredSteps=emptyList();challengeId=null;password="";code="";error=message;notice=null;screen=Screen.EMAIL}
    fun signOut()=task {call("logout",JSONObject());withContext(Dispatchers.IO){api.saveToken(null)};clearAccount();flow=null;requiredSteps=emptyList();currentStep=null;password="";code="";screen=Screen.EMAIL;notice="You have been signed out."}

    private suspend fun loadVault():Boolean{
        if(!isRestricted){
            val b=body();val r=call("reassess",b)
            if(r.optBoolean("verifyAgain")){
                withContext(Dispatchers.IO){api.saveToken(null)};clearAccount()
                applyFlow(call("start",b).getJSONObject("flow"));notice="Your sign-in context changed. Please verify again.";return false
            }
        }
        val r=call("vault")
        docsCache=r.getJSONArray("documents").objects().map{DocumentRow(it.getString("id"),it.getString("title"),it.getString("body"),it.optInt("sensitive")==1)}
        filesCache=r.getJSONArray("files").objects().map{DocumentFileRow(it.getString("id"),it.getString("title"),it.getString("mime"),it.optLong("size"),it.optInt("pages"),it.optInt("sensitive")==1,it.getLong("created_at"))}
        notesCache=r.getJSONArray("notes").objects().map{NoteRow(it.getString("id"),it.getString("title"),it.getString("body"))}
        pendingRequests=if(!isRestricted)call("pending").getJSONArray("requests").objects()else emptyList()
        dataVersion++;return true
    }
    private suspend fun loadSecurity(){
        val r=call("security");generatorConfigured=r.optBoolean("generatorConfigured");duressConfigured=r.optBoolean("configured")
        devicesCache=r.getJSONArray("devices").objects().map{DeviceRow(it.getString("id"),it.getString("label"),it.optString("model",it.getString("label")),it.optInt("sdk"),it.getString("id"),it.optInt("trusted")==1,it.optInt("flagged")==1,it.optLong("last_seen"),it.optLong("last_seen"))}
        sessionsCache=r.getJSONArray("sessions").objects().map{SessionRow(it.getString("id"),email,it.getString("device_id"),Scope.FULL,it.getLong("created_at"),it.getLong("created_at"),if(it.optInt("revoked")==1)it.getLong("created_at")else null)}
        activityCache=r.getJSONArray("activity").objects().map{EventRow(it.getString("id"),it.getString("type"),it.optString("device_id"),it.optString("band").takeUnless{s->s=="null"||s.isBlank()},it.optString("detail"),it.getLong("created_at"))}
        dataVersion++
    }
    fun checkSession(){if(session!=null&&!busy)task {call("session");if(loadVault()&&screen in listOf(Screen.SECURITY,Screen.DEVICES,Screen.ACTIVITY,Screen.DURESS_SETUP))loadSecurity()}}
    fun refreshAccount()=task {loadVault()}
    fun go(target:Screen){
        if(busy)return
        if(screen==Screen.BACKUP&&target!=Screen.BACKUP)clearBackup()
        if(target==Screen.BACKUP){task {require(!isRestricted){"Sign in normally to use this feature."};loadSecurity();screen=target;notice=null};return}
        if(target in listOf(Screen.SECURITY,Screen.DEVICES,Screen.ACTIVITY,Screen.PRIVACY,Screen.DURESS_SETUP,Screen.GENERATOR_SETUP))task {loadSecurity();notice=null;screen=target}
        else {error=null;notice=null;screen=target}
    }
    fun backToHome()=task {if(loadVault()){screen=Screen.HOME;error=null}}
    fun navigateBack(){if(busy)return;when(screen){Screen.PASSWORD,Screen.OTP,Screen.BIOMETRIC->restart();Screen.DEVICES,Screen.ACTIVITY,Screen.PRIVACY,Screen.DURESS_SETUP,Screen.BACKUP->go(Screen.SECURITY);Screen.PDF_VIEW->backToHome();Screen.ADD_DOCUMENT->{clearAttachments();backToHome()};Screen.SECURITY->backToHome();Screen.GENERATOR->closeGenerator();Screen.GENERATOR_SETUP->go(Screen.SECURITY);Screen.RECOVERY,Screen.DEMO->go(Screen.EMAIL);else->Unit}}
    fun recover()=task {
        if(setupPassword!=setupConfirm)throw IllegalArgumentException("The two passwords don't match.")
        if(!Regex("[0-9]{6}").matches(setupPin)||setupPin!=setupPinConfirm)throw IllegalArgumentException("Choose and confirm a new six-digit authenticator PIN.")
        val r=call("recover",body().put("password",setupPassword).put("recoveryKey",recoveryInput).put("authenticatorPin",setupPin))
        recoveryKey=r.getString("recoveryKey");recoveryInput="";setupPassword="";setupConfirm="";setupPin="";setupPinConfirm="";notice="Password reset. Save your new recovery key and sign in.";screen=Screen.EMAIL
    }
    fun saveDuressCredential()=task {
        if(newCredential!=confirmCredential)throw IllegalArgumentException("The two credentials don't match.")
        call("duress",JSONObject().put("password",currentPassword).put("credential",newCredential));currentPassword="";newCredential="";confirmCredential="";loadSecurity();notice="Restricted credential saved.";screen=Screen.SECURITY
    }
    fun removeDuressCredential()=task {call("duress/remove",JSONObject().put("password",currentPassword));currentPassword="";loadSecurity();notice="Restricted credential removed.";screen=Screen.SECURITY}
    fun hasDuress()=duressConfigured
    private fun securityAction(action:String,deviceId:String?=null)=task {
        val b=JSONObject().put("action",action);deviceId?.let{b.put("deviceId",it)}
        call("action",b);call("session");loadSecurity();notice="Security action completed."
    }
    fun removeTrust(id:String)=securityAction("removeTrust",id)
    fun trustDevice(id:String)=securityAction("trust",id)
    fun signOutDevice(id:String)=securityAction("signoutDevice",id)
    fun reportNotMe(id:String)=securityAction("reportDevice",id)
    fun signOutOtherSessions()=securityAction("signoutOthers")

    fun addCapturedPage(path:String){capturedPages=capturedPages+path;notice="Page ${capturedPages.size} captured. Scan another page, or save the PDF."}
    fun attachPdf(path:String,name:String){clearAttachments();pickedPdfPath=path;if(docTitle.isBlank())docTitle=name.substringBeforeLast('.').take(60);notice="PDF attached. Save to upload it to your account."}
    fun clearAttachments(){capturedPages.forEach{File(it).delete()};pickedPdfPath?.let{File(it).delete()};capturedPages=emptyList();pickedPdfPath=null}
    fun newDocument(note:Boolean=false){if(busy)return;clearAttachments();addingNote=note;docTitle="";docValue="";docSensitive=!note;go(Screen.ADD_DOCUMENT)}
    fun saveDocument()=task {
        if(docTitle.isBlank())throw IllegalArgumentException("Give the item a name.")
        val pdf=withContext(Dispatchers.IO){when{pickedPdfPath!=null->File(pickedPdfPath!!).also{require(it.length()<=20L*1024*1024){"That PDF is larger than 20 MB."}}.readBytes();capturedPages.isNotEmpty()->PdfBuilder.fromImages(capturedPages);else->null}}
        if(pdf!=null){require(pdf.size<=20*1024*1024){"That PDF is larger than 20 MB."};withContext(Dispatchers.IO){api.uploadPdf(docTitle.trim(),pdf,capturedPages.size,docSensitive)}}
        else {if(docValue.isBlank())throw IllegalArgumentException("Add some details, a scan or a PDF.");call("items",JSONObject().put("title",docTitle.trim()).put("kind",if(addingNote)"NOTE" else "DOCUMENT").put("body",docValue.trim()).put("sensitive",docSensitive))}
        clearAttachments();docTitle="";docValue="";if(loadVault())screen=Screen.HOME;notice="Saved to your online account."
    }
    fun deleteDocument(id:String)=task {call("item/delete",JSONObject().put("id",id));loadVault();notice="Document deleted."}
    fun deleteFile(id:String)=deleteDocument(id)
    fun exportFile(id:String,done:(ExportedFile)->Unit)=task {
        val row=filesCache.firstOrNull{it.id==id}?:throw IllegalArgumentException("Document not found.")
        val file=withContext(Dispatchers.IO){val bytes=api.downloadFile(id);val dir=File(getApplication<Application>().cacheDir,"exports").apply{mkdirs()};File(dir,row.title.replace(Regex("[^A-Za-z0-9._ -]"),"_").take(60).ifBlank{"document"}+".pdf").apply{writeBytes(bytes)}}
        done(ExportedFile(file,row.mime))
    }
    fun openGenerator(){if(busy)return;generatorPin="";generatedCode=null;error=null;notice=null;screen=Screen.GENERATOR}
    fun closeGenerator(){if(busy)return;generatorPin="";generatedCode=null;error=null;screen=Screen.OTP}
    fun unlockGenerator()=task {
        val f=flow?:throw IllegalArgumentException("Start sign-in again.")
        val r=call("generator",JSONObject().put("flowId",f.getString("flowId")).put("pin",generatorPin))
        generatedCode=r.getString("code");generatorExpiresAt=r.getLong("expiresAt");generatorPin=""
    }
    fun useGeneratedCode(){if(busy)return;if(System.currentTimeMillis()>=generatorExpiresAt){error="This sign-in expired. Start again.";return};code=generatedCode?:return;generatedCode=null;screen=Screen.OTP;error=null}
    fun saveGeneratorPin()=task {
        if(setupPin!=setupPinConfirm||!Regex("[0-9]{6}").matches(setupPin))throw IllegalArgumentException("Choose and confirm a six-digit PIN.")
        call("generator/setup",JSONObject().put("password",currentPassword).put("pin",setupPin))
        currentPassword="";setupPin="";setupPinConfirm="";loadSecurity();notice="Authenticator PIN saved. You can generate codes on this phone or a new phone.";screen=Screen.SECURITY
    }
    fun openPdf(id:String)=exportFile(id){openedPdf=it.file;screen=Screen.PDF_VIEW}
    fun clearBackup(){backupPassphrase="";backupConfirm="";restorePreview?.items?.forEach{it.content.fill(0)};restorePreview=null;backupStatus=""}
    private suspend fun backupItems():SafetyCopy {
        require(session?.scope==Scope.FULL){"Sign in normally to use this feature."}
        call("security") // Server, not the local scope flag, authorizes full access.
        val vault=call("vault");val items=mutableListOf<BackupItem>();var total=0L
        for((name,kind) in listOf("documents" to "DOCUMENT","notes" to "NOTE","files" to "FILE")) {
            for(row in vault.getJSONArray(name).objects()) {
                if(kind=="FILE")require(total+row.optLong("size")<SafetyBackup.MAX_BYTES-4096){"Your account exceeds the 32 MB safety-copy limit."}
                backupStatus="Reading item ${items.size+1}…"
                val bytes=if(kind=="FILE")withContext(Dispatchers.IO){api.downloadFile(row.getString("id"))} else row.getString("body").toByteArray(Charsets.UTF_8)
                total+=bytes.size+512;require(total<SafetyBackup.MAX_BYTES-2048){"Your account exceeds the 32 MB safety-copy limit."}
                items+=BackupItem(kind,row.getString("title"),row.optInt("sensitive")==1,row.optInt("pages"),bytes)
            }
        }
        return SafetyCopy(accountEmail(),items)
    }
    fun exportBackup(uri:android.net.Uri)=task {
        val pass=backupPassphrase.toCharArray();backupPassphrase="";backupConfirm="";restorePreview=null
        val resolver=getApplication<Application>().contentResolver
        try {
            require(pass.size>=12){"Use a backup passphrase of at least 12 characters."}
            val copy=backupItems();backupStatus="Encrypting safety copy…"
            try { withContext(Dispatchers.IO){resolver.openOutputStream(uri,"wt")?.use{SafetyBackup.write(copy,pass,it)}?:throw IllegalArgumentException("Could not write to that location.")} }
            finally {copy.items.forEach{it.content.fill(0)}}
            notice="Encrypted safety copy saved. Keep the file and its passphrase safe."
        } catch(e:Exception) {withContext(Dispatchers.IO){runCatching{android.provider.DocumentsContract.deleteDocument(resolver,uri)}};throw e}
        finally {pass.fill('\u0000');backupStatus=""}
    }
    fun inspectBackup(uri:android.net.Uri)=task {
        val pass=backupPassphrase.toCharArray();backupPassphrase="";backupConfirm="";restorePreview=null
        try {
            require(session?.scope==Scope.FULL){"Sign in normally to use this feature."};call("security");backupStatus="Unlocking safety copy…"
            val copy=withContext(Dispatchers.IO){getApplication<Application>().contentResolver.openInputStream(uri)?.use{SafetyBackup.read(it,pass)}?:throw IllegalArgumentException("Could not open this file.")}
            if(!copy.account.equals(accountEmail(),true)){copy.items.forEach{it.content.fill(0)};throw IllegalArgumentException("Sign in to the same SHIELD account that created this safety copy.")}
            restorePreview=copy;notice="Safety copy unlocked. Review below before restoring."
        } finally {pass.fill('\u0000');backupStatus=""}
    }
    fun cancelRestore(){if(!busy){clearBackup();notice="Restore cancelled. Your account was not changed."}}
    fun restoreBackup()=task {
        val copy=restorePreview?:throw IllegalArgumentException("Choose and unlock a safety copy first.")
        var added=0
        try {
            val existing=backupItems()
            val fingerprints=existing.items.map{it.fingerprint()}.toMutableSet();val count=existing.items.size
            existing.items.forEach{it.content.fill(0)}
            val missing=copy.items.distinctBy{it.fingerprint()}.filter{it.fingerprint() !in fingerprints}
            require(count+missing.size<=100){"Restoring would exceed the 100-item account limit. Remove unneeded items first."}
            for(item in missing) {
                backupStatus="Restoring ${added+1} of ${missing.size}…"
                if(item.kind=="FILE")withContext(Dispatchers.IO){api.uploadPdf(item.title,item.content,item.pages,item.sensitive)}
                else call("items",JSONObject().put("title",item.title).put("kind",item.kind).put("body",String(item.content,Charsets.UTF_8)).put("sensitive",item.sensitive))
                added++
            }
            clearBackup();notice="Restored $added items. ${copy.items.size-missing.size} identical copies skipped. Existing items were kept.";loadVault()
        } catch(e:Exception) {
            if(added>0)notice="$added items restored before the interruption. Retry this file; identical copies will be skipped."
            throw e
        } finally {backupStatus=""}
    }
    fun reportError(message:String){error=message}
    fun canEditDocuments()=session?.scope==Scope.FULL
    fun documents()=docsCache
    fun files()=filesCache
    fun notes()=notesCache
    fun devices()=devicesCache
    fun activity()=activityCache
    fun sessions()=sessionsCache
    fun accountEmail()=email
    fun deviceLabel()=Build.MANUFACTURER+" "+Build.MODEL
    fun privacyCategories()=listOf("Device: a registered public key, model and Android version.","Network context: connection type, VPN indicator and connection prefix.","Approximate region: hosting-provided country and the device time zone; no GPS.","Account activity: sign-ins, recent failed attempts and session history.","Your reports: devices marked as not you and trust changes.","Account content: notes and documents stored on the SHIELD service. Item bodies are encrypted with a server-held key; this is not end-to-end encryption.")
    fun demoActive()=false
    fun previewPolicy():RiskDecision?=null
    fun resetDemo(){notice="The deployed server selects verification automatically."}
    fun setDemoDeviceKnown(value:Boolean?){}
    fun toggleDemoFlag(which:String,value:Boolean){}
    fun setDemoFailures(count:Int){}
}
