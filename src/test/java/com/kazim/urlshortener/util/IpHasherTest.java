package com.kazim.urlshortener.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class IpHasherTest {

    @Test
    void sameIpAndSaltProducesSameHash() {
        String hash1 = IpHasher.hash("192.168.1.1", "salt");
        String hash2 = IpHasher.hash("192.168.1.1", "salt");
        assertEquals(hash1, hash2);
    }

    @Test
    void differentIpsProduceDifferentHashes() {
        String hash1 = IpHasher.hash("192.168.1.1", "salt");
        String hash2 = IpHasher.hash("192.168.1.2", "salt");
        assertNotEquals(hash1, hash2);
    }

    @Test
    void blankIpUsesUnknownPlaceholder() {
        String hash = IpHasher.hash("", "salt");
        assertEquals(IpHasher.hash("unknown", "salt"), hash);
    }
}
