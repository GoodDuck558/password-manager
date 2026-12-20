package com.passwordmanager.util;

/** Creation policy only; existing vaults remain unlockable. */
public final class MasterPasswordPolicy {
    public static final int MIN_LENGTH = 20;

    private MasterPasswordPolicy() {}

    public static void validate(char[] password) {
        if (password == null || Character.codePointCount(password, 0, password.length) < MIN_LENGTH) {
            throw new IllegalArgumentException("Use at least " + MIN_LENGTH + " characters.");
        }
        boolean nonBlank = false;
        boolean varied = false;
        int first = Character.codePointAt(password, 0);
        for (int i = 0; i < password.length;) {
            int cp = Character.codePointAt(password, i);
            nonBlank |= !Character.isWhitespace(cp) && !Character.isSpaceChar(cp);
            varied |= cp != first;
            i += Character.charCount(cp);
        }
        if (!nonBlank || !varied) {
            throw new IllegalArgumentException("Avoid blank or single-character repeated passwords.");
        }
    }
}
