package com.kazim.urlshortener.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Base62EncoderTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "1, 1",
            "61, z",
            "62, 10",
            "3843, zz"
    })
    void encodeKnownValues(long input, String expected) {
        assertEquals(expected, Base62Encoder.encode(input));
    }

    @Test
    void roundTripEncodeDecode() {
        long[] values = {0, 1, 62, 1000, 1_000_000, Long.MAX_VALUE};
        for (long value : values) {
            assertEquals(value, Base62Encoder.decode(Base62Encoder.encode(value)));
        }
    }

    @Test
    void decodeInvalidCharacterThrows() {
        assertThrows(IllegalArgumentException.class, () -> Base62Encoder.decode("abc!"));
    }

    @Test
    void encodeNegativeThrows() {
        assertThrows(IllegalArgumentException.class, () -> Base62Encoder.encode(-1));
    }
}
