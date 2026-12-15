package com.fatura.storage;

import com.fatura.analytics.TelemetryRegistry;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Local AES-256-GCM Encrypted Vault engine.
 * Derives a 256-bit key in memory using PBKDF2WithHmacSHA256 from the user's PIN + config salt.
 * Encrypted payloads use the prefix: "MONETRA_AES256:<ivBase64>:<cipherTextBase64>".
 */
public final class VaultCrypto {
    public static final String PREFIX = "MONETRA_AES256:";
    private static final int PBKDF2_ITERATIONS = 65536;
    private static final int KEY_LEN_BITS = 256;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private static volatile SecretKey activeSessionKey = null;
    private static final SecureRandom RNG = new SecureRandom();

    private VaultCrypto() {
    }

    public static boolean isUnlocked() {
        return activeSessionKey != null;
    }

    public static synchronized void unlockSession(String pin, String saltBase64) {
        if (pin == null || pin.trim().isEmpty() || saltBase64 == null || saltBase64.trim().isEmpty()) {
            activeSessionKey = null;
            return;
        }
        activeSessionKey = deriveKey(pin.trim(), saltBase64.trim());
    }

    public static synchronized void lockSession() {
        activeSessionKey = null;
    }

    public static SecretKey deriveKey(String pin, String saltBase64) {
        long t0 = System.nanoTime();
        try {
            byte[] salt;
            try {
                salt = Base64.getDecoder().decode(saltBase64);
            } catch (IllegalArgumentException ex) {
                salt = saltBase64.getBytes(StandardCharsets.UTF_8);
            }
            if (salt.length == 0) {
                salt = "MonetraVaultDefaultSalt".getBytes(StandardCharsets.UTF_8);
            }
            char[] chars = pin.toCharArray();
            PBEKeySpec spec = new PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LEN_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] keyBytes = skf.generateSecret(spec).getEncoded();
            Arrays.fill(chars, '\0');
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("AES-256 anahtar türetme hatası: " + ex.getMessage(), ex);
        } finally {
            TelemetryRegistry.recordVaultMs((System.nanoTime() - t0) / 1_000_000.0);
        }
    }

    public static boolean isEncryptedPayload(String text) {
        if (text == null) return false;
        String clean = text.startsWith("\uFEFF") ? text.substring(1) : text;
        return clean.trim().startsWith(PREFIX);
    }

    public static String encryptText(String plainText) {
        SecretKey key = activeSessionKey;
        if (key == null) return plainText;
        return encryptWithKey(plainText, key);
    }

    public static String encryptWithKey(String plainText, SecretKey key) {
        if (plainText == null) plainText = "";
        if (key == null) return plainText;
        long t0 = System.nanoTime();
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            RNG.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return PREFIX
                    + Base64.getEncoder().encodeToString(iv)
                    + ":"
                    + Base64.getEncoder().encodeToString(ct);
        } catch (Exception ex) {
            throw new IllegalStateException("AES-256 şifreleme hatası: " + ex.getMessage(), ex);
        } finally {
            TelemetryRegistry.recordVaultMs((System.nanoTime() - t0) / 1_000_000.0);
        }
    }

    public static String decryptText(String payload) {
        SecretKey key = activeSessionKey;
        if (key == null) {
            throw new IllegalStateException("Şifreli kasa kilitli! Önce PIN kilidini açın.");
        }
        return decryptWithKey(payload, key);
    }

    public static String decryptWithKey(String payload, SecretKey key) {
        if (payload == null) return "";
        String clean = payload.startsWith("\uFEFF") ? payload.substring(1).trim() : payload.trim();
        if (!clean.startsWith(PREFIX)) return payload;
        if (key == null) {
            throw new IllegalStateException("AES-256 çözme için anahtar bulunamadı.");
        }
        try {
            String rest = clean.substring(PREFIX.length());
            int sep = rest.indexOf(':');
            if (sep <= 0) throw new IllegalArgumentException("Bozuk şifreli kasa formatı");
            byte[] iv = Base64.getDecoder().decode(rest.substring(0, sep));
            byte[] ct = Base64.getDecoder().decode(rest.substring(sep + 1));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] pt = cipher.doFinal(ct);
            return new String(pt, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("AES-256 şifre çözme başarısız: " + ex.getMessage(), ex);
        }
    }
}
