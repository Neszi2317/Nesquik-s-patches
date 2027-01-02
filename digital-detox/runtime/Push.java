package fr.nesquik.detox;

import android.content.Context;

/** Invoked on the main looper only, after reading the HTTPS stream. */
final class Push {
  static void accept(Context c, String packet) throws Exception {
    Store s = Store.get(c);
    if (!s.enabled()) return;
    long now = System.currentTimeMillis();
    Wire w = Wire.open(Identity.key(s), packet, s.get("self"), s.get("peer"), now);
    if (w.issued < Long.parseLong(s.get("since"))) return;
    s.db.execSQL("UPDATE peers SET last=? WHERE id=?", new Object[] {now, w.sender});
    if (w.type.equals("ping")) {
      reply(c, w, "pong");
      return;
    }
    if (w.type.equals("start")) {
      s.db.execSQL(
          "INSERT OR IGNORE INTO inbox VALUES(?,?,?,?,?)",
          new Object[] {w.sender, w.nonce, packet, w.end, "received"});
      String original = s.one("SELECT packet FROM inbox WHERE peer=? AND id=?", w.sender, w.nonce);
      if (!original.equals(packet)) return;
      Engine.apply(c, w, false);
      return;
    }
    String state =
        s.one(
            "SELECT state FROM sent WHERE peer=? AND id=? AND until=?",
            w.sender,
            w.nonce,
            "" + w.end);
    if (state.isEmpty() || state.equals("active") || state.equals("busy") || state.equals("pong"))
      return;
    if (w.type.equals("pong") != state.equals("ping")) return;
    if (state.equals("tap") && w.type.equals("received")) return;
    s.db.execSQL(
        "UPDATE sent SET state=? WHERE peer=? AND id=?", new Object[] {w.type, w.sender, w.nonce});
    // A 'tap' or 'received' receipt is nonterminal. Retrying allows a lost final ACK to be
    // recovered.
    if (w.type.equals("active") || w.type.equals("busy") || w.type.equals("pong"))
      s.db.delete("tx", "peer=? AND id=?", new String[] {w.sender, w.nonce});
    if (!w.type.equals("pong")) Ui.notice(c, Ui.status(c, w.type), false);
  }

  static void reply(Context c, Wire w, String type) throws Exception {
    long now = System.currentTimeMillis();
    if (now >= w.end) return;
    Store s = Store.get(c);
    if (!s.enabled() || !w.sender.equals(s.get("peer"))) return;
    Delivery.enqueue(
        s,
        w.sender,
        w.nonce,
        "ack",
        Wire.seal(Identity.key(s), s.get("self"), w.sender, w.nonce, type, now, w.end),
        w.end);
    Delivery.kick(c);
  }
}
