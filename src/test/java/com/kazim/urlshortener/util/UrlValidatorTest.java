package com.kazim.urlshortener.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com",
            "http://example.com/path",
            "https://sub.domain.co.uk/page?q=1",
            "https://example.com:8080/api"
    })
    void acceptsValidUrls(String url) {
        assertTrue(UrlValidator.isValid(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "ftp://example.com",
            "not-a-url",
            "http://",
            "javascript:alert(1)"
    })
    void rejectsInvalidUrls(String url) {
        assertFalse(UrlValidator.isValid(url));
    }

    @Test
    void normalizeTrimsWhitespace() {
        assertEquals("https://example.com", UrlValidator.normalize("  https://example.com  "));
    }

    private static void assertEquals(String expected, String actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}
