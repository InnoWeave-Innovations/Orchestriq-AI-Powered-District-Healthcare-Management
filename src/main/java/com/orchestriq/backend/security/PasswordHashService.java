package com.orchestriq.backend.security;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordHashService {

    public String hashPassword(String password) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-512");

            byte[] hash = digest.digest(
                    password.getBytes(StandardCharsets.UTF_8)
            );

            return "\\x" + HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-512 is unavailable", exception
            );
        }
    }

    public boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }

        String expectedHash = hashPassword(rawPassword)
                .substring(2)
                .toLowerCase(Locale.ROOT);

        String actualHash = storedHash.trim()
                .toLowerCase(Locale.ROOT);

        // Support both Java's \x-prefixed format
        // and SQL's plain hexadecimal format.
        if (actualHash.startsWith("\\x")) {
            actualHash = actualHash.substring(2);
        }

        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                actualHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}