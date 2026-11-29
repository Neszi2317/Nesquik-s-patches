package android.util;

public final class Base64 {
    public static byte[] decode(String text, int flags) {
        return ((flags & 8) != 0 ? java.util.Base64.getUrlDecoder() : java.util.Base64.getDecoder()).decode(text);
    }

    public static String encodeToString(byte[] data, int flags) {
        var encoder = (flags & 8) != 0 ? java.util.Base64.getUrlEncoder() : java.util.Base64.getEncoder();
        return ((flags & 1) != 0 ? encoder.withoutPadding() : encoder).encodeToString(data);
    }
}
