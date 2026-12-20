


package com.passwordmanager.config;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

public final class AppConfig {
    private AppConfig() {}

    public static Path getVaultPath() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        Path basePath;
        if (os.startsWith("windows")) {
            basePath = getAbsoluteEnvPath("APPDATA");
            if (basePath == null) basePath = getUserHome();
        } else {
            basePath = getAbsoluteEnvPath("XDG_DATA_HOME");
            if (basePath == null) basePath = getUserHome().resolve(".local").resolve("share");
        }
        return basePath.resolve("PasswordManager").resolve("vault.dat").normalize();
    }

    private static Path getAbsoluteEnvPath(String variable) {
        String value = System.getenv(variable);
        // Unset and empty use the platform default. Whitespace-only is invalid.
        if (value == null || value.isEmpty()) return null;
        return requireAbsolutePath(value, variable);
    }

    private static Path getUserHome() {
        return requireAbsolutePath(System.getProperty("user.home"), "user.home");
    }

    private static Path requireAbsolutePath(String value, String source) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(source + " is unavailable or blank.");
        }
        try {
            Path path = Path.of(value);
            if (!path.isAbsolute()) {
                throw new IllegalStateException(source + " must contain an absolute path.");
            }
            return path;
        } catch (InvalidPathException e) {
            throw new IllegalStateException(source + " contains an invalid path.", e);
        }
    }
}

