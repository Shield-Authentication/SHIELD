package com.group20.shield

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

object DeviceKey {
    private const val ALIAS="shield_remote_device_v1"
    private fun store()=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun bytes32(a: ByteArray)=SignatureEncoding.fixed32(a)
    private fun url(a: ByteArray)=Base64.encodeToString(a,Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    fun publicKey(): String {
        var s=store()
        if(!s.containsAlias(ALIAS)) {
            val b=KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256).setUserAuthenticationRequired(true)
            // Platform verification unlocks signing briefly; no private key leaves Keystore.
            if(Build.VERSION.SDK_INT>=30)b.setUserAuthenticationParameters(30,KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            else { @Suppress("DEPRECATION") b.setUserAuthenticationValidityDurationSeconds(30) }
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC,"AndroidKeyStore").apply { initialize(b.build());generateKeyPair() }
            s=store()
        }
        val key=s.getCertificate(ALIAS).publicKey as ECPublicKey
        return JSONObject().put("kty","EC").put("crv","P-256").put("x",url(bytes32(key.w.affineX.toByteArray()))).put("y",url(bytes32(key.w.affineY.toByteArray()))).toString()
    }
    fun sign(nonce: String): String {
        val s=Signature.getInstance("SHA256withECDSA");s.initSign(store().getKey(ALIAS,null) as PrivateKey);s.update(nonce.toByteArray())
        return Base64.encodeToString(SignatureEncoding.raw(s.sign()),Base64.NO_WRAP)
    }
    fun available(c: Context): Boolean = BiometricManager.from(c).canAuthenticate(
        if(Build.VERSION.SDK_INT>=30)BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else BiometricManager.Authenticators.BIOMETRIC_STRONG)==BiometricManager.BIOMETRIC_SUCCESS
    fun prompt(a: FragmentActivity, result: (Boolean)->Unit) {
        if(!available(a)){result(false);return}
        var done=false
        val p=BiometricPrompt(a,ContextCompat.getMainExecutor(a),object:BiometricPrompt.AuthenticationCallback(){
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult){if(!done){done=true;result(true)}}
            override fun onAuthenticationError(code:Int,text:CharSequence){if(!done){done=true;result(false)}}
        })
        val b=BiometricPrompt.PromptInfo.Builder().setTitle("Confirm it’s you").setSubtitle("Verify to continue to SHIELD")
        if(Build.VERSION.SDK_INT>=30)b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        else {b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG);b.setNegativeButtonText("Cancel")}
        p.authenticate(b.build())
    }
}
