package com.group20.shield

/** Android/JCA ECDSA emits ASN.1 DER; WebCrypto verification expects P-256 r||s. */
object SignatureEncoding {
    fun fixed32(a:ByteArray):ByteArray = ByteArray(32).also {
        require(a.size<=33 && (a.size!=33 || a[0]==0.toByte()))
        val significant=if(a.size==33)a.copyOfRange(1,33)else a
        significant.copyInto(it,32-significant.size)
    }
    fun raw(der:ByteArray):ByteArray {
        require(der.size in 8..72 && der[0]==48.toByte() && (der[1].toInt() and 255)==der.size-2)
        var i=2
        require(der[i++]==2.toByte());val rn=der[i++].toInt() and 255
        require(rn in 1..33 && i+rn+2<=der.size)
        val r=der.copyOfRange(i,i+rn);i+=rn
        require(der[i++]==2.toByte());val sn=der[i++].toInt() and 255
        require(sn in 1..33 && i+sn==der.size)
        return fixed32(r)+fixed32(der.copyOfRange(i,i+sn))
    }
}
