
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

    private final BCryptPasswordEncoder bcrypt =
            new BCryptPasswordEncoder(12);

    // New passwords use BCrypt
    public String hashPassword(String password) {
        return bcrypt.encode(password);
    }

    public boolean matches(String rawPassword, String storedHash) {

        if (rawPassword == null || storedHash == null) {
            return false;
        }

        if (isBcryptHash(storedHash)) {
            return bcrypt.matches(rawPassword, storedHash);
        }

        return matchesLegacyPassword(rawPassword, storedHash);
    }

    public boolean needsRehash(String storedHash) {
        return !isBcryptHash(storedHash);
    }

    private boolean isBcryptHash(String hash) {

        return hash.startsWith("$2a$")
                || hash.startsWith("$2b$")
                || hash.startsWith("$2y$");
    }

    // Backward compatibility with existing SHA-512 accounts
    private boolean matchesLegacyPassword(
            String rawPassword,
            String storedHash) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-512");

            byte[] hash = digest.digest(
                    rawPassword.getBytes(StandardCharsets.UTF_8)
            );

            String expectedHash =
                    HexFormat.of().formatHex(hash);

            String actualHash = storedHash.trim()
                    .toLowerCase(Locale.ROOT);

            if (actualHash.startsWith("\\x")) {
                actualHash = actualHash.substring(2);
            }

            return MessageDigest.isEqual(
                    expectedHash.getBytes(StandardCharsets.UTF_8),
                    actualHash.getBytes(StandardCharsets.UTF_8)
            );

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-512 is unavailable", exception
            );
        }
    }
}
