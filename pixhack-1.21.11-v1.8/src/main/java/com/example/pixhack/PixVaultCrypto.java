package com.example.pixhack;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * PixVault-1.8: Eigene mehrstufige S-Box / Feistel / ARX + 512-Runden SHA-256 Ableitung.
 * Fest gebunden an den exakten Minecraft-Namen und exakt an PixHack Version 1.8.0.
 * In einer spaeteren Version (z. B. 1.9.0 / 2.0.0) sind v1.8-Codes automatisch ungueltig.
 */
public final class PixVaultCrypto {
    public static final String BOUND_VERSION = "1.8.0";

    private static final int[] SBOX = {
        0xE, 0x4, 0xD, 0x1, 0x2, 0xF, 0xB, 0x8,
        0x3, 0xA, 0x6, 0xC, 0x5, 0x9, 0x0, 0x7
    };

    // Verschleierter Pepper (XOR 0x5A) — steht nicht im Klartext in der JAR
    private static final byte[] OBF_PEPPER = { (byte) 0x2A, (byte) 0x02, (byte) 0x7B, (byte) 0x63, (byte) 0x2C, (byte) 0x11, (byte) 0x05, (byte) 0x6B, (byte) 0x62, (byte) 0x7E, (byte) 0x14, (byte) 0x35, (byte) 0x02, (byte) 0x2E, (byte) 0x79, (byte) 0x6D };
    private static final int XOR_MASK = 0x5A;

    private PixVaultCrypto() {}

    private static String recoverPepper() {
        byte[] out = new byte[OBF_PEPPER.length];
        for (int i = 0; i < OBF_PEPPER.length; i++) {
            out[i] = (byte) ((OBF_PEPPER[i] & 0xFF) ^ XOR_MASK);
        }
        return new String(out, StandardCharsets.US_ASCII);
    }

    private static int subNibbles32(int x) {
        int out = 0;
        for (int i = 0; i < 8; i++) {
            int nib = (x >>> (i * 4)) & 0xF;
            out |= (SBOX[nib] << (i * 4));
        }
        return out;
    }

    private static byte[] feistelMix(byte[] stateBytes, int roundIdx) {
        int[] words = new int[8];
        for (int i = 0; i < 8; i++) {
            int off = i * 4;
            words[i] = ((stateBytes[off] & 0xFF) << 24)
                | ((stateBytes[off + 1] & 0xFF) << 16)
                | ((stateBytes[off + 2] & 0xFF) << 8)
                | (stateBytes[off + 3] & 0xFF);
        }

        int rc = 0x9E3779B9 * (roundIdx + 1);
        int addC = roundIdx * 0x85EBCA6B;

        for (int i = 0; i < 8; i++) {
            int a = words[i];
            int b = words[(i + 1) % 8];
            int c = words[(i + 3) % 8];
            int f = subNibbles32(b ^ rc);
            f = f + Integer.rotateLeft(c, (i * 5 + 3) % 31);
            words[i] = Integer.rotateLeft(a ^ f, 7) + addC;
        }

        byte[] out = new byte[32];
        for (int i = 0; i < 8; i++) {
            int w = words[i];
            int off = i * 4;
            out[off]     = (byte) (w >>> 24);
            out[off + 1] = (byte) (w >>> 16);
            out[off + 2] = (byte) (w >>> 8);
            out[off + 3] = (byte) w;
        }
        return out;
    }

    public static String derive30BitCode(String exactMinecraftName) {
        return derive30BitCodeForVersion(exactMinecraftName, BOUND_VERSION);
    }

    public static String derive30BitCodeForVersion(String exactMinecraftName, String version) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String seed = "PIXVAULT::" + version + "::" + exactMinecraftName + "::" + recoverPepper() + "::" + exactMinecraftName.length();
            byte[] state = md.digest(seed.getBytes(StandardCharsets.UTF_8));
            byte[] verBytes = version.getBytes(StandardCharsets.UTF_8);
            byte[] finalTag = "::FINAL::".getBytes(StandardCharsets.UTF_8);

            for (int r = 0; r < 512; r++) {
                byte[] mixed = feistelMix(state, r);
                if ((r & 15) == 0) {
                    md.reset();
                    md.update(mixed);
                    md.update(verBytes);
                    md.update((byte) (r & 0xFF));
                    state = md.digest();
                } else {
                    state = mixed;
                }
            }

            md.reset();
            md.update(state);
            md.update(finalTag);
            md.update(verBytes);
            byte[] finalDigest = md.digest();

            int[] folded = new int[4];
            for (int i = 0; i < 32; i++) {
                folded[i % 4] ^= (finalDigest[i] & 0xFF);
            }

            StringBuilder bits = new StringBuilder(32);
            for (int i = 0; i < 4; i++) {
                String bin = Integer.toBinaryString(folded[i] & 0xFF);
                for (int pad = bin.length(); pad < 8; pad++) {
                    bits.append('0');
                }
                bits.append(bin);
            }
            return bits.substring(0, 30);
        } catch (Exception e) {
            return "";
        }
    }

    public static String deriveLicenseFileToken(String exactMinecraftName) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String payload = "PIXVAULT_TOKEN::" + BOUND_VERSION + "::" + exactMinecraftName + "::" + derive30BitCode(exactMinecraftName);
            byte[] digest = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return BOUND_VERSION + ":" + sb;
        } catch (Exception e) {
            return "";
        }
    }

    // Zeitkonstanter Vergleich gegen Timing-Angriffe
    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= (a.charAt(i) ^ b.charAt(i));
        }
        return diff == 0;
    }
}
