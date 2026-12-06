package com.group20.shield

import com.group20.shield.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SafetyBackupTest {
    private val pass="separate-backup-passphrase".toCharArray()
    private val copy=SafetyCopy("study@example.com",listOf(
        BackupItem("NOTE","Private note",true,0,"Unicode notes: नमस्ते 🔐".toByteArray()),
        BackupItem("DOCUMENT","Ordinary",false,0,"Visible text".toByteArray()),
        BackupItem("FILE","Scan",true,2,"%PDF-1.4\nFake PDF bytes for codec only".toByteArray())
    ))
    private fun encoded(c:SafetyCopy=copy)=ByteArrayOutputStream().also{SafetyBackup.write(c,pass,it)}.toByteArray()
    @Test fun portableRoundTripPreservesContentAndPrivateMarkings() {
        val encrypted=encoded();assertFalse(String(encrypted,Charsets.ISO_8859_1).contains("Private note"))
        val restored=SafetyBackup.read(ByteArrayInputStream(encrypted),pass)
        assertEquals(copy.account,restored.account)
        assertEquals(copy.items.map{it.fingerprint()},restored.items.map{it.fingerprint()})
        assertEquals(2,restored.items.last().pages)
    }
    @Test fun randomSaltAndIvMakeEveryExportDifferent() { assertFalse(encoded().contentEquals(encoded())) }
    @Test fun wrongPassphraseReturnsNoContent() { assertThrows(IllegalArgumentException::class.java){SafetyBackup.read(ByteArrayInputStream(encoded()),"wrong-passphrase".toCharArray())} }
    @Test fun tamperingWithHeaderOrPayloadIsRejected() {
        val bytes=encoded()
        for(i in listOf(0,12,bytes.lastIndex)){val changed=bytes.clone();changed[i]=(changed[i].toInt() xor 1).toByte();assertThrows(IllegalArgumentException::class.java){SafetyBackup.read(ByteArrayInputStream(changed),pass)}}
    }
    @Test fun truncatedAndForeignFilesAreRejected() {
        val bytes=encoded()
        for(b in listOf(bytes.copyOf(bytes.size-1),"not a backup".toByteArray()))assertThrows(IllegalArgumentException::class.java){SafetyBackup.read(ByteArrayInputStream(b),pass)}
    }
    @Test fun invalidItemsAndWeakPassphraseFailBeforeWriting() {
        assertThrows(IllegalArgumentException::class.java){encoded(SafetyCopy(copy.account,listOf(copy.items[0].copy(kind="SESSION"))))}
        assertThrows(IllegalArgumentException::class.java){SafetyBackup.write(copy,"short".toCharArray(),ByteArrayOutputStream())}
        assertThrows(IllegalArgumentException::class.java){encoded(SafetyCopy(copy.account,List(101){copy.items[0]}))}
    }
    @Test fun dedupIncludesKindTitlePrivacyAndContent() {
        val item=copy.items[0]
        assertEquals(item.fingerprint(),item.copy(content=item.content.clone()).fingerprint())
        for(other in listOf(item.copy(kind="DOCUMENT"),item.copy(title="Other"),item.copy(sensitive=false),item.copy(content="changed".toByteArray())))assertNotEquals(item.fingerprint(),other.fingerprint())
    }
}
