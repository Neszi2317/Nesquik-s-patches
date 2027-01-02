package fr.nesquik.detox;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

public class ProtocolTest {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  static String get(String root, String topic, String query) throws Exception {
    URLConnection h = new URL(root + "/" + topic + "/json?" + query).openConnection();
    h.setReadTimeout(6000);
    try (BufferedReader r =
        new BufferedReader(new InputStreamReader(h.getInputStream(), StandardCharsets.UTF_8))) {
      String line = r.readLine();
      return line == null ? "" : new JSONObject(line).getString("message");
    }
  }

  static void direction(String root, boolean reverse) throws Exception {
    String code = Wire.code();
    byte[] data = Wire.decode(code);
    String a = Wire.topic(data, reverse), b = Wire.topic(data, !reverse);
    SecretKeySpec key = new SecretKeySpec(data, "AES");
    long now = System.currentTimeMillis(), end = now + 120000;
    String id = Wire.nonce(), packet = Wire.seal(key, a, b, id, "start", now, end);
    check(get(root, b, "poll=1&since=all").isEmpty());
    URLConnection stream = new URL(root + "/" + b + "/json?since=all").openConnection();
    stream.setReadTimeout(8000);
    try (BufferedReader reader =
        new BufferedReader(
            new InputStreamReader(stream.getInputStream(), StandardCharsets.UTF_8))) {
      check("open".equals(new JSONObject(reader.readLine()).getString("event")));
      check(Delivery.post(new URL(root + "/" + b), packet) == 200);
      check(packet.equals(new JSONObject(reader.readLine()).getString("message")));
    }
    Thread.sleep(400);
    String received = get(root, b, "poll=1&since=all");
    Wire w = Wire.open(key, received, b, a, System.currentTimeMillis());
    check(end == w.end && w.type.equals("start") && w.nonce.equals(id));
    String ack = Wire.seal(key, b, a, id, "active", System.currentTimeMillis(), end);
    check(Delivery.post(new URL(root + "/" + a), ack) == 200);
    check(
        Wire.open(key, get(root, a, "poll=1&since=all"), a, b, System.currentTimeMillis())
            .type
            .equals("active"));
    for (int i = 0; i < 4; i++) {
      try {
        Wire.open(
            i == 0 ? new SecretKeySpec(Wire.decode(Wire.code()), "AES") : key,
            i == 1 ? packet.substring(0, 30) + "@" + packet.substring(31) : packet,
            i == 2 ? a : b,
            i == 2 ? b : a,
            i == 3 ? end : now);
        throw new AssertionError("invalid accepted");
      } catch (java.security.GeneralSecurityException | IllegalArgumentException good) {
      }
    }
    System.out.println(
        "PASS "
            + (reverse ? "B>A" : "A>B")
            + " local ntfy HTTPS stream, cache replay, end, ACK, wrong key, malformed, reflection,"
            + " expiry");
  }

  public static void main(String[] args) throws Exception {
    direction(args[0], false);
    direction(args[0], true);
  }
}
