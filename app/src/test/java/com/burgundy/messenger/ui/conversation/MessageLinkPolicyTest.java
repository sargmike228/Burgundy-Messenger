package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.*;

public final class MessageLinkPolicyTest {
    @Test public void acceptsExpectedMessageLinkSchemes() {
        assertTrue(MessageLinkPolicy.isAllowed("https://example.com/path?q=1"));
        assertTrue(MessageLinkPolicy.isAllowed("http://example.com"));
        assertTrue(MessageLinkPolicy.isAllowed("tg://resolve?domain=example"));
        assertTrue(MessageLinkPolicy.isAllowed("mailto:person@example.com"));
        assertTrue(MessageLinkPolicy.isAllowed("tel:+1 (212) 555-0199"));
    }

    @Test public void rejectsUnexpectedSchemesAndMalformedLinks() {
        assertFalse(MessageLinkPolicy.isAllowed("javascript:alert(1)"));
        assertFalse(MessageLinkPolicy.isAllowed("file:///etc/passwd"));
        assertFalse(MessageLinkPolicy.isAllowed("content://private/item"));
        assertFalse(MessageLinkPolicy.isAllowed("intent://evil"));
        assertFalse(MessageLinkPolicy.isAllowed("https:///missing-host"));
        assertFalse(MessageLinkPolicy.isAllowed("tg:without-authority"));
        assertFalse(MessageLinkPolicy.isAllowed(""));
        assertFalse(MessageLinkPolicy.isAllowed(null));
    }

    @Test public void rejectsCredentialedHttpLinksAndHeaderInjection() {
        assertFalse(MessageLinkPolicy.isAllowed("https://user:pass@example.com"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:a@example.com%0D%0ABcc:x@y.com"));
        assertFalse(MessageLinkPolicy.isAllowed("tel:12345\n123"));
    }

    @Test public void phoneNumbersAreNormalizedBeforeLaunchingDialer() {
        assertEquals("+12125550199", MessageLinkPolicy.normalizePhoneNumber("+1 (212) 555-0199"));
        assertEquals("442079460123", MessageLinkPolicy.normalizePhoneNumber("44 20 7946 0123"));
        assertTrue(MessageLinkPolicy.isAllowed("tel:+1 (212) 555-0199"));
        assertFalse(MessageLinkPolicy.isAllowed("tel:()---."));
        assertFalse(MessageLinkPolicy.isAllowed("tel:+12+345678"));
        assertFalse(MessageLinkPolicy.isAllowed("tel:+1234567890123456"));
        assertNull(MessageLinkPolicy.normalizePhoneNumber("+44 ext 123"));
    }

    @Test public void emailEntitiesRejectHeadersMalformedDomainsAndWhitespace() {
        assertEquals("Person@example.com", MessageLinkPolicy.normalizeEmailAddress("Person@EXAMPLE.COM"));
        assertTrue(MessageLinkPolicy.isAllowed("mailto:person@example.com"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:person@example.com?subject=Hi"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:.person@example.com"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:person@-example.com"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:person@example.c"));
        assertFalse(MessageLinkPolicy.isAllowed("mailto:person@example.com%0d%0abcc:x@y.com"));
    }
}
