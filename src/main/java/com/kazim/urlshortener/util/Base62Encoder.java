package com.kazim.urlshortener.util;

public final class Base62Encoder {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int BASE = ALPHABET.length();

    private Base62Encoder() {
    }

    public static String encode(long value) {
        if (value == 0) {
            return "0";
        }
        if (value < 0) {
            throw new IllegalArgumentException("Value must be non-negative");
        }
        StringBuilder encoded = new StringBuilder();
        long remaining = value;
        while (remaining > 0) {
            int index = (int) (remaining % BASE);
            encoded.insert(0, ALPHABET.charAt(index));
            remaining /= BASE;
        }
        return encoded.toString();
    }

    public static long decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            throw new IllegalArgumentException("Encoded value must not be empty");
        }
        long result = 0;
        for (char c : encoded.toCharArray()) {
            int index = ALPHABET.indexOf(c);
            if (index < 0) {
                throw new IllegalArgumentException("Invalid base62 character: " + c);
            }
            result = result * BASE + index;
        }
        return result;
    }
}
