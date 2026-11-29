package com.personalguard.dns.dns

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsValidatorTest {

    @Test
    fun acceptsValidPrivateDnsHostnames() {
        assertTrue(DnsValidator.isValidHostname("family.adguard-dns.com"))
        assertTrue(DnsValidator.isValidHostname("dns.quad9.net"))
        assertTrue(DnsValidator.isValidHostname("  Family.Cloudflare-DNS.com  "))
        assertTrue(DnsValidator.isValidHostname("a1b2c3.dns.nextdns.io"))
    }

    @Test
    fun rejectsInvalidHostnames() {
        assertFalse(DnsValidator.isValidHostname(""))
        assertFalse(DnsValidator.isValidHostname("   "))
        assertFalse(DnsValidator.isValidHostname("localhost"))
        assertFalse(DnsValidator.isValidHostname("1.1.1.1"))
        assertFalse(DnsValidator.isValidHostname("https://dns.quad9.net"))
        assertFalse(DnsValidator.isValidHostname("dns.quad9.net/dns-query"))
        assertFalse(DnsValidator.isValidHostname("dns.quad9.net:853"))
        assertFalse(DnsValidator.isValidHostname("-bad.example.com"))
        assertFalse(DnsValidator.isValidHostname("bad-.example.com"))
        assertFalse(DnsValidator.isValidHostname("bad host.com"))
    }
}
