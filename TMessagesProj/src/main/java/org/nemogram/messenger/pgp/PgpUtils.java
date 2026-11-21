package org.nemogram.messenger.pgp;

import java.util.regex.Pattern;

public class PgpUtils {

    public static final String ARMOR_BEGIN = "-----BEGIN PGP MESSAGE-----";
    public static final String ARMOR_END = "-----END PGP MESSAGE-----";

    private static final Pattern KEY_SEPARATORS = Pattern.compile("[\\s:\\-]");
    private static final Pattern HEX_ONLY = Pattern.compile("[0-9A-Fa-f]+");

    private PgpUtils() {
    }

    public static boolean isArmoredMessage(CharSequence text) {
        if (text == null) {
            return false;
        }
        String s = text.toString().trim();
        return s.startsWith(ARMOR_BEGIN) && s.contains(ARMOR_END);
    }

    public static long parseKeyId(String input) {
        if (input == null) {
            return 0;
        }
        String cleaned = KEY_SEPARATORS.matcher(input.trim()).replaceAll("");
        if (cleaned.startsWith("0x") || cleaned.startsWith("0X")) {
            cleaned = cleaned.substring(2);
        }
        if (cleaned.isEmpty() || !HEX_ONLY.matcher(cleaned).matches()) {
            return 0;
        }
        if (cleaned.length() == 40) {
            cleaned = cleaned.substring(cleaned.length() - 16);
        } else if (cleaned.length() != 16) {
            return 0;
        }
        try {
            return Long.parseUnsignedLong(cleaned, 16);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String formatKeyId(long keyId) {
        String hex = Long.toHexString(keyId).toUpperCase();
        while (hex.length() < 16) {
            hex = "0" + hex;
        }
        return "0x" + hex;
    }
}
