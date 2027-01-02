package fr.nesquik.detox;

import android.security.keystore.*;
import java.security.*;
import java.util.Arrays;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

final class Identity {
  private static KeyStore store() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    return ks;
  }

  static SecretKey key(Store s) throws Exception {
    return (SecretKey) store().getKey("detox." + s.get("self"), null);
  }

  static void install(String self, byte[] secret) throws Exception {
    KeyProtection protection =
        new KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build();
    store()
        .setEntry(
            "detox." + self,
            new KeyStore.SecretKeyEntry(new SecretKeySpec(secret, "AES")),
            protection);
  }

  static void forget(String self) throws Exception {
    store().deleteEntry("detox." + self);
  }

  static void pair(Store s, String code, boolean first) throws Exception {
    if (!s.get("self").isEmpty()) throw new IllegalStateException();
    byte[] data = Wire.decode(code);
    String self = Wire.topic(data, first), peer = Wire.topic(data, !first);
    try {
      install(self, data);
    } finally {
      Arrays.fill(data, (byte) 0);
    }
    s.db.beginTransaction();
    try {
      s.set("self", self);
      s.set("peer", peer);
      s.set("enabled", "1");
      s.set("since", String.valueOf(System.currentTimeMillis() - 60000));
      s.db.execSQL(
          "INSERT INTO peers(id,code,name) VALUES(?,?,?)",
          new Object[] {peer, "", first ? "Appareil B" : "Appareil A"});
      s.db.setTransactionSuccessful();
    } finally {
      s.db.endTransaction();
    }
  }
}
