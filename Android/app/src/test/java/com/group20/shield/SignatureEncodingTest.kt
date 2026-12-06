package com.group20.shield
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.math.BigInteger
class SignatureEncodingTest {
    @Test fun realJcaSignaturesSurviveConversion() {
        val pair=KeyPairGenerator.getInstance("EC").apply{initialize(ECGenParameterSpec("secp256r1"))}.generateKeyPair()
        repeat(64){n->
            val data="SHIELD-challenge-$n".toByteArray()
            val der=Signature.getInstance("SHA256withECDSA").apply{initSign(pair.private);update(data)}.sign()
            val raw=SignatureEncoding.raw(der);assertEquals(64,raw.size)
            val r=BigInteger(1,raw.copyOfRange(0,32)).toByteArray();val s=BigInteger(1,raw.copyOfRange(32,64)).toByteArray()
            val again=byteArrayOf(48,(r.size+s.size+4).toByte(),2,r.size.toByte())+r+byteArrayOf(2,s.size.toByte())+s
            assertTrue(Signature.getInstance("SHA256withECDSA").apply{initVerify(pair.public);update(data)}.verify(again))
        }
    }
    @Test fun malformedDerIsRejected(){assertThrows(IllegalArgumentException::class.java){SignatureEncoding.raw(byteArrayOf(1,2,3))}}
    @Test fun coordinatesAreLeftPadded(){val b=SignatureEncoding.fixed32(byteArrayOf(7));assertEquals(32,b.size);assertEquals(7,b[31].toInt());assertTrue(b.take(31).all{it==0.toByte()})}
}
