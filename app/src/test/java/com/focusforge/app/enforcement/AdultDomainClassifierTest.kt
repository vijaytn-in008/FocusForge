package com.focusforge.app.enforcement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultDomainClassifierTest {

    @Test
    fun `detects adult TLDs and unambiguous adult domains and subdomains`() {
        assertTrue(AdultDomainClassifier.isLikelyAdultDomain("videos.example.xxx"))
        assertTrue(AdultDomainClassifier.isLikelyAdultDomain("cdn1.pornhub.com"))
        assertTrue(AdultDomainClassifier.isLikelyAdultDomain("nsfw-media.mirror.net"))
        assertTrue(AdultDomainClassifier.isLikelyAdultDomain("m.xvideos.com"))
    }

    @Test
    fun `does not false positive on safe domains`() {
        assertFalse(AdultDomainClassifier.isLikelyAdultDomain("essex.gov.uk"))
        assertFalse(AdultDomainClassifier.isLikelyAdultDomain("sussex.ac.uk"))
        assertFalse(AdultDomainClassifier.isLikelyAdultDomain("cambridge.org"))
        assertFalse(AdultDomainClassifier.isLikelyAdultDomain("developer.android.com"))
    }

    @Test
    fun `extracts registrable root domain for subdomain blocking`() {
        assertEquals("badsite.com", AdultDomainClassifier.extractRegistrableRoot("cdn1.media.badsite.com"))
        assertEquals("badsite.co.uk", AdultDomainClassifier.extractRegistrableRoot("sub.badsite.co.uk"))
        assertEquals("example.org", AdultDomainClassifier.extractRegistrableRoot("example.org"))
    }

    @Test
    fun `detects CleanBrowsing 0_0_0_0 sinkhole DNS response`() {
        // Minimal valid DNS A-record response with answer 0.0.0.0
        val dnsQueryAndAnswer = byteArrayOf(
            0x12, 0x34,             // TxID
            0x81.toByte(), 0x80.toByte(), // QR=1, RD=1, RA=1, RCODE=0
            0x00, 0x01,             // QDCOUNT = 1
            0x00, 0x01,             // ANCOUNT = 1
            0x00, 0x00,             // NSCOUNT = 0
            0x00, 0x00,             // ARCOUNT = 0
            // Question: a.com
            0x01, 'a'.code.toByte(), 0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(), 0x00,
            0x00, 0x01,             // QTYPE A
            0x00, 0x01,             // QCLASS IN
            // Answer: pointer to offset 12 (0xC0 0x0C), TYPE A, CLASS IN, TTL 60, RDLEN 4, 0.0.0.0
            0xC0.toByte(), 0x0C,
            0x00, 0x01,
            0x00, 0x01,
            0x00, 0x00, 0x00, 0x3C,
            0x00, 0x04,
            0x00, 0x00, 0x00, 0x00
        )
        assertTrue(DnsPacketParser.isSinkholeIpResponse(dnsQueryAndAnswer))

        // Change last byte to 1 (0.0.0.1) -> not a 0.0.0.0 sinkhole
        val nonZeroAnswer = dnsQueryAndAnswer.copyOf().apply { this[lastIndex] = 1 }
        assertFalse(DnsPacketParser.isSinkholeIpResponse(nonZeroAnswer))
    }
}
