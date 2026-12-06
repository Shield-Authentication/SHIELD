package com.group20.shield

import android.content.Context
import android.util.Base64
import com.group20.shield.crypto.KeystoreCipher
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.util.TimeZone
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val status: Int, message: String): Exception(message)
class Remote(private val context: Context) {
    companion object { const val ORIGIN = BuildConfig.SHIELD_API_ORIGIN }
    private val prefs = context.getSharedPreferences("shield_remote", Context.MODE_PRIVATE)
    var token: String? = null
    fun saveToken(value: String?) {
        token=value
        if(value==null) prefs.edit().remove("token").apply()
        else prefs.edit().putString("token", Base64.encodeToString(KeystoreCipher.encrypt(value.toByteArray()),Base64.NO_WRAP)).apply()
    }
    fun restoreToken() { token=runCatching { prefs.getString("token",null)?.let { String(KeystoreCipher.decrypt(Base64.decode(it,Base64.NO_WRAP))) } }.getOrNull() }
    fun deviceBody(): JSONObject {
        val cm=context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps=cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val transport=when {
            caps==null -> "offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            else -> "other"
        }
        return JSONObject().put("publicKey",DeviceKey.publicKey()).put("label",Build.MANUFACTURER+" "+Build.MODEL)
            .put("deviceVerificationAvailable",DeviceKey.available(context))
            .put("context",JSONObject().put("transport",transport).put("vpn",caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true).put("timezone",TimeZone.getDefault().id).put("sdk",Build.VERSION.SDK_INT).put("model",Build.MANUFACTURER+" "+Build.MODEL))
    }
    fun uploadPdf(title:String,bytes:ByteArray,pages:Int,sensitive:Boolean):JSONObject {
        val c=URL(ORIGIN+"/api/files").openConnection() as HttpURLConnection
        try {
            c.connectTimeout=20000;c.readTimeout=90000;c.instanceFollowRedirects=false
            c.requestMethod="POST";c.doOutput=true;c.setFixedLengthStreamingMode(bytes.size)
            token?.let{c.setRequestProperty("Authorization","Bearer $it")}
            c.setRequestProperty("Content-Type","application/pdf")
            c.setRequestProperty("X-SHIELD-Title",java.net.URLEncoder.encode(title,"UTF-8"))
            c.setRequestProperty("X-SHIELD-Pages",pages.toString());c.setRequestProperty("X-SHIELD-Sensitive",if(sensitive)"1"else"0")
            c.outputStream.use{it.write(bytes)}
            val status=c.responseCode;val text=(if(status in 200..299)c.inputStream else c.errorStream)?.bufferedReader()?.use{it.readText()}?:""
            val result=runCatching{JSONObject(text)}.getOrElse{throw ApiException(status,"The upload could not be completed.")}
            if(status !in 200..299)throw ApiException(status,result.optString("error","Upload failed."))
            return result
        }finally{c.disconnect()}
    }
    fun downloadFile(id:String):ByteArray {
        val c=URL(ORIGIN+"/api/file?id="+java.net.URLEncoder.encode(id,"UTF-8")).openConnection() as HttpURLConnection
        try {
            c.connectTimeout=20000;c.readTimeout=90000;c.instanceFollowRedirects=false
            token?.let{c.setRequestProperty("Authorization","Bearer $it")}
            if(c.responseCode !in 200..299){val text=c.errorStream?.bufferedReader()?.use{it.readText()}?:"";throw ApiException(c.responseCode,runCatching{JSONObject(text).optString("error")}.getOrDefault("Could not open document."))}
            return c.inputStream.use{it.readBytes()}
        }finally{c.disconnect()}
    }
    fun call(path: String, body: JSONObject?=null): JSONObject {
        val c=(URL(ORIGIN+"/api/"+path).openConnection() as HttpURLConnection)
        try {
            c.connectTimeout=20000;c.readTimeout=25000;c.instanceFollowRedirects=false
            c.setRequestProperty("Accept","application/json")
            token?.let { c.setRequestProperty("Authorization","Bearer $it") }
            if(body!=null){c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use { it.write(body.toString().toByteArray()) }}
            val status=c.responseCode
            val text=(if(status in 200..299)c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }?:""
            val result=runCatching { JSONObject(text) }.getOrElse { throw ApiException(status,"The service could not be reached. Check your connection and try again.") }
            if(status !in 200..299)throw ApiException(status,result.optString("error","Request failed."))
            return result
        } finally { c.disconnect() }
    }
}
