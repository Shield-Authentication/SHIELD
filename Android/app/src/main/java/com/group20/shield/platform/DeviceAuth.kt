package com.group20.shield.platform
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.fragment.app.FragmentActivity
import com.group20.shield.DeviceKey

/** The server verifies a Keystore signature after this OS prompt. Failure never completes a step. */
object DeviceAuth {
 enum class Mode { BIOMETRIC, DEVICE_CREDENTIAL, UNAVAILABLE }
 enum class Result { SUCCESS, FAILED, UNAVAILABLE }
 fun mode(context:Context):Mode {
  val m=BiometricManager.from(context)
  return when {
   m.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)==BiometricManager.BIOMETRIC_SUCCESS->Mode.BIOMETRIC
   Build.VERSION.SDK_INT>=30&&m.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS->Mode.DEVICE_CREDENTIAL
   else->Mode.UNAVAILABLE
  }
 }
 fun label(context:Context)=when(mode(context)){Mode.BIOMETRIC->"biometric check";Mode.DEVICE_CREDENTIAL->"device lock check";else->"device check"}
 fun prompt(activity:FragmentActivity,title:String,subtitle:String,onResult:(Result,Boolean)->Unit){
  if(mode(activity)==Mode.UNAVAILABLE){onResult(Result.UNAVAILABLE,false);return}
  try{DeviceKey.publicKey();DeviceKey.prompt(activity){ok->onResult(if(ok)Result.SUCCESS else Result.FAILED,ok)}}catch(e:Exception){onResult(Result.UNAVAILABLE,false)}
 }
}
