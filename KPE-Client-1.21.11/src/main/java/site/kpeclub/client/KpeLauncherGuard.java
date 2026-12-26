package site.kpeclub.client;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Verifies that KPE Client was launched by KPE Launcher using a short-lived,
 * per-launch HMAC-SHA256 attestation passed through the process environment.
 */
public final class KpeLauncherGuard {
    private static final long MAX_TOKEN_AGE_SECONDS = 600L;
    private static final String EXPECTED_BRAND = "KPEClient";

    private static final byte[] M1 = new byte[] {
        -55, -115, 81, -9, -43, 45, 91, 122,
        98, 84, 14, 50, 63, 5, 37, -46,
        -108, 8, -31, 62, 89, 44, -41, 25,
        -1, -59, -10, 17, -19, -127, -106, -123
    };
    private static final byte[] M2 = new byte[] {
        41, 1, -14, -21, 22, -102, 65, -75,
        23, 21, 16, -127, -122, 38, -39, 103,
        70, 109, 118, -121, 2, -34, 93, 82,
        -11, -42, -111, 87, 42, 127, -120, -70
    };

    private static volatile boolean verified = false;

    private KpeLauncherGuard() {}

    public static boolean isVerified() {
        return verified;
    }

    public static void verifyOrThrow() {
        if (verified) {
            return;
        }
        if (!verifyInternal()) {
            throw new IllegalStateException(
                    "KPE Client can only be launched using KPE Launcher. "
                    + "Please launch Minecraft with KPE Launcher.");
        }
        verified = true;
    }

    private static boolean verifyInternal() {
        try {
            String brand = System.getProperty("minecraft.launcher.brand");
            if (!EXPECTED_BRAND.equals(brand)) {
                return false;
            }
            String tsStr = System.getenv("KPE_LAUNCH_TS");
            String nonce = System.getenv("KPE_LAUNCH_NONCE");
            String sig = System.getenv("KPE_LAUNCH_SIG");
            if (tsStr == null || nonce == null || sig == null) {
                return false;
            }
            if (nonce.length() != 32 || sig.length() != 64) {
                return false;
            }
            long ts = Long.parseLong(tsStr.trim());
            long now = System.currentTimeMillis() / 1000L;
            if (Math.abs(now - ts) > MAX_TOKEN_AGE_SECONDS) {
                return false;
            }

            byte[] key = new byte[M1.length];
            for (int i = 0; i < M1.length; i++) {
                key[i] = (byte) (M1[i] ^ M2[i]);
            }
            String payload = "kpe-launch-v1|" + ts + "|" + nonce + "|" + EXPECTED_BRAND;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] expectedBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            byte[] actualBytes = hexToBytes(sig);
            if (actualBytes == null || actualBytes.length != expectedBytes.length) {
                return false;
            }
            return MessageDigest.isEqual(expectedBytes, actualBytes);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        if ((len & 1) != 0) return null;
        byte[] out = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = Character.digit(hex.charAt(i), 16);
            int lo = Character.digit(hex.charAt(i + 1), 16);
            if (hi < 0 || lo < 0) return null;
            out[i / 2] = (byte) ((hi << 4) | lo);
        }
        return out;
    }
}
