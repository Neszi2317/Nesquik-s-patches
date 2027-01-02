package fr.nesquik.detox;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** One high-entropy secret per pair. Only directional topic names are exposed to the relay. */
final class Wire {
  static final long MAX_SPAN = 90L * 24 * 3600000;
  static final String ROOT = "https://ntfy.sh/";
  static final String TOPIC = "dd2_[a-z0-9]{40}";
  final String sender, nonce, type;
  final long issued, end;

  static String nonce() {
    return UUID.randomUUID().toString();
  }

  static String hex(byte[] data) {
    StringBuilder out = new StringBuilder();
    for (byte b : data) out.append(Integer.toHexString((b & 255) + 256).substring(1));
    return out.toString();
  }

  static String hash(String purpose, byte[] secret) throws GeneralSecurityException {
    MessageDigest digest = MessageDigest.getInstance("SHA-256");
    digest.update(("detox-v2/" + purpose).getBytes(StandardCharsets.US_ASCII));
    return hex(digest.digest(secret));
  }

  static String topic(byte[] secret, boolean first) throws GeneralSecurityException {
    return "dd2_" + hash(first ? "A" : "B", secret).substring(0, 40);
  }

  static String code() throws GeneralSecurityException {
    byte[] secret = new byte[16];
    new SecureRandom().nextBytes(secret);
    return (hex(secret) + hash("check", secret).substring(0, 4))
        .toUpperCase(Locale.ROOT)
        .replaceAll("(.{6})(?!$)", "$1-");
  }

  static byte[] decode(String text) throws GeneralSecurityException {
    if (text.length() > 128) throw new IllegalArgumentException();
    String s = text.replaceAll("[-\\s]", "").toLowerCase(Locale.ROOT);
    if (!s.matches("[a-f0-9]{36}")) throw new IllegalArgumentException();
    byte[] data = new byte[16];
    for (int i = 0; i < 16; i++)
      data[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
    if (!hash("check", data).startsWith(s.substring(32))) throw new IllegalArgumentException();
    return data;
  }

  private Wire(String body, String peer, long now) {
    String[] f = body.split("\\.", -1);
    if (f.length != 5
        || !peer.equals(f[0])
        || !f[1].matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        || !f[2].matches("start|ping|pong|received|active|busy|tap|uncertain")
        || !f[3].matches("[0-9]{1,14}")
        || !f[4].matches("[0-9]{1,14}")) throw new IllegalArgumentException();
    sender = f[0];
    nonce = f[1];
    type = f[2];
    issued = Long.parseLong(f[3]);
    end = Long.parseLong(f[4]);
    if (issued > now + 60000 || end <= now || end <= issued || end - issued > MAX_SPAN)
      throw new IllegalArgumentException();
  }

  static String seal(
      SecretKey key, String self, String to, String id, String type, long now, long end)
      throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, key);
    cipher.updateAAD(("DD2." + to).getBytes(StandardCharsets.US_ASCII));
    String body = String.join(".", self, id, type, Long.toString(now), Long.toString(end));
    Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
    return "DD2."
        + enc.encodeToString(cipher.getIV())
        + "."
        + enc.encodeToString(cipher.doFinal(body.getBytes(StandardCharsets.US_ASCII)));
  }

  static Wire open(SecretKey key, String packet, String self, String peer, long now)
      throws GeneralSecurityException {
    if (packet.length() > 512
        || !packet.matches("DD2\\.[A-Za-z0-9_-]{16}\\.[A-Za-z0-9_-]+")
        || !self.matches(TOPIC)
        || !peer.matches(TOPIC)
        || self.equals(peer)) throw new IllegalArgumentException();
    Base64.Decoder dec = Base64.getUrlDecoder();
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(
        Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, dec.decode(packet.substring(4, 20))));
    cipher.updateAAD(("DD2." + self).getBytes(StandardCharsets.US_ASCII));
    return new Wire(
        new String(cipher.doFinal(dec.decode(packet.substring(21))), StandardCharsets.US_ASCII),
        peer,
        now);
  }
}
