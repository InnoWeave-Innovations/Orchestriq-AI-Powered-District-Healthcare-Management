
package com.orchestriq.backend.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordHashService {

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder(12);

    // Generate new passwords using BCrypt

    public String hashPassword(String password) {

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Password cannot be empty"
            );
        }

        return passwordEncoder.encode(password);
    }

    // Verify BCrypt and legacy SHA-512 passwords

    public boolean matches(
            String rawPassword,
            String storedHash
    ) {

        if (rawPassword == null || storedHash == null) {
            return false;
        }

        String actualHash = storedHash.trim();

        // BCrypt password verification

        if (actualHash.startsWith("$2a$")
                || actualHash.startsWith("$2b$")
                || actualHash.startsWith("$2y$")) {

            return passwordEncoder.matches(
                    rawPassword,
                    actualHash
            );
        }

        // Legacy SHA-512 password verification

        return matchesLegacySHA512(
                rawPassword,
                actualHash
        );
    }

    private boolean matchesLegacySHA512(
            String rawPassword,
            String storedHash
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-512");

            byte[] hash = digest.digest(
                    rawPassword.getBytes(StandardCharsets.UTF_8)
            );

            String expectedHash =
                    HexFormat.of().formatHex(hash)
                            .toLowerCase(Locale.ROOT);

            String actualHash = storedHash
                    .toLowerCase(Locale.ROOT);

            // Support PostgreSQL bytea hexadecimal format

            if (actualHash.startsWith("\\x")) {
                actualHash = actualHash.substring(2);
            }

            return MessageDigest.isEqual(
                    expectedHash.getBytes(StandardCharsets.UTF_8),
                    actualHash.getBytes(StandardCharsets.UTF_8)
            );

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-512 is unavailable",
                    exception
            );
        }
    }
}
