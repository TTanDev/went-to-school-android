package com.ttandev.wenttoschool.ecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EcardCryptoTest {
    @Test
    fun sm3MatchesOfficialVector() {
        val hex = SM2Crypto.sm3("abc".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertEquals("66c7f0f462eeedd9d1f2d46bdc10e4e24167c4875cf2f7a2297da02b8f4ba8e0", hex)
    }

    @Test
    fun signTokenMatchesNestedMd5Formula() {
        val body = """{"merchantId":100001,"userInfoId":100002,"rechMerMapId":100,"custRechNo":"1-101"}"""
        val rand = "abcdefg123456"
        val expected = EcardClient.md5Hex("hgf434h767s3r56f" + EcardClient.md5Hex("123456" + EcardClient.md5Hex(body)))
        assertEquals(expected, EcardClient.signToken(body, rand))
    }

    @Test
    fun sm2CiphertextHas04PrefixAndExactLength() {
        val pub = "0491acf8c37019924eddbeec22867476532f21e3d252e6f2fc422af681dcaffd80" +
            "52bacfe58e0477d293ae78aa5f7b62bb1feaa4cf55f56408e775e7011862b274"
        val plain = "MjAyNTAwMDAwMXwxNzAwMDAwMDAwMDAw".toByteArray(Charsets.UTF_8)
        val ct = SM2Crypto.encryptHex(plain, pub)
        assertTrue(ct.startsWith("04"))
        assertEquals(258, ct.length)
    }
}
