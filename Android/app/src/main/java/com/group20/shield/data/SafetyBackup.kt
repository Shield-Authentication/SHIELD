package com.group20.shield.data

import java.io.*
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupItem(val kind: String, val title: String, val sensitive: Boolean, val pages: Int, val content: ByteArray) {
    fun fingerprint(): String {
        val d=MessageDigest.getInstance("SHA-256")
        for(s in listOf(kind,title,sensitive.toString())) { val b=s.toByteArray(Charsets.UTF_8); d.update(java.nio.ByteBuffer.allocate(4).putInt(b.size).array());d.update(b) }
        d.update(content)
        return d.digest().joinToString("") { "%02x".format(it) }
    }
}
data class SafetyCopy(val account: String, val items: List<BackupItem>)

/** Portable content only: never a database, session token, login credential or device key. */
object SafetyBackup {
    const val MAX_BYTES=32*1024*1024
    private val MAGIC="SHIELDCOPY1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS=600000
    private fun key(pass: CharArray,salt:ByteArray):SecretKeySpec {
        val spec=PBEKeySpec(pass,salt,ITERATIONS,256)
        return try { SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES") } finally { spec.clearPassword() }
    }
    private fun validate(copy:SafetyCopy) {
        require(copy.account.isNotBlank()&&copy.account.length<=320) { "Invalid backup account." }
        require(copy.items.size<=100) { "A backup can contain at most 100 items." }
        require(copy.items.sumOf { it.content.size.toLong()+it.title.toByteArray().size+32 }<=MAX_BYTES-2048) { "A safety copy supports up to 32 MB. Reduce the documents selected for your account first." }
        copy.items.forEach {
            require(it.kind in listOf("NOTE","DOCUMENT","FILE")&&it.title.isNotBlank()&&it.title.length<=120&&it.pages in 0..1000) { "Invalid backup item." }
            require(it.content.isNotEmpty()&&it.content.size<=if(it.kind=="FILE")20*1024*1024 else 1024*1024) { "An item exceeds the supported size." }
            if(it.kind=="FILE")require(it.content.take(5).toByteArray().contentEquals("%PDF-".toByteArray())) { "Invalid PDF in backup." }
        }
    }
    fun write(copy:SafetyCopy,pass:CharArray,output:OutputStream) {
        require(pass.size>=12) { "Use a backup passphrase of at least 12 characters." };validate(copy)
        val salt=ByteArray(16).also{SecureRandom().nextBytes(it)};val iv=ByteArray(12).also{SecureRandom().nextBytes(it)}
        val header=MAGIC+salt+iv
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key(pass,salt),GCMParameterSpec(128,iv));updateAAD(header) }
        output.write(header)
        DataOutputStream(CipherOutputStream(output,cipher)).use { out ->
            out.writeUTF(copy.account);out.writeInt(copy.items.size)
            copy.items.forEach { out.writeUTF(it.kind);out.writeUTF(it.title);out.writeBoolean(it.sensitive);out.writeInt(it.pages);out.writeInt(it.content.size);out.write(it.content) }
        }
    }
    fun read(input:InputStream,pass:CharArray):SafetyCopy {
        try {
            val source=DataInputStream(input);val header=ByteArray(MAGIC.size+28);source.readFully(header)
            require(header.copyOfRange(0,MAGIC.size).contentEquals(MAGIC))
            val salt=header.copyOfRange(MAGIC.size,MAGIC.size+16);val iv=header.takeLast(12).toByteArray()
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(pass,salt),GCMParameterSpec(128,iv));updateAAD(header) }
            // Authenticate the entire bounded payload before parsing or returning any content.
            val encrypted=ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true) { val n=source.read(buffer);if(n<0)break;require(encrypted.size()+n<=MAX_BYTES+16);encrypted.write(buffer,0,n) }
            val plaintext=cipher.doFinal(encrypted.toByteArray())
            try {
                val data=DataInputStream(ByteArrayInputStream(plaintext));val account=data.readUTF();val count=data.readInt();require(count in 0..100)
                val items=(0 until count).map {
                    val kind=data.readUTF();val title=data.readUTF();val sensitive=data.readBoolean();val pages=data.readInt();val size=data.readInt()
                    require(size in 1..minOf(20*1024*1024,data.available()))
                    BackupItem(kind,title,sensitive,pages,ByteArray(size).also{data.readFully(it)})
                }
                require(data.available()==0)
                return SafetyCopy(account,items).also{validate(it)}
            } finally { plaintext.fill(0) }
        } catch(e:Exception) { throw IllegalArgumentException("Could not unlock this safety copy. Check the passphrase and file; a damaged or unsupported file cannot be restored.",e) }
    }
}
