package fr.nesquik.detox;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** One user-visible connection. Each reconnect also reads missed messages from the relay. */
public final class Stream extends android.app.Service {
  static volatile boolean live;
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  private volatile boolean stopped;
  private volatile HttpsURLConnection socket;
  private Thread worker;
  private volatile boolean monitorRegistered;
  private final Object networkGate = new Object();
  private long generation;

  private void networkChanged() {
    synchronized (networkGate) {
      generation++;
      networkGate.notifyAll();
    }
  }

  private boolean hasNetwork() {
    if (!monitorRegistered) return true;
    try {
      return getSystemService(ConnectivityManager.class).getActiveNetwork() != null;
    } catch (RuntimeException unavailable) {
      return true;
    }
  }

  private final ConnectivityManager.NetworkCallback callback =
      new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(Network n) {
          if (stopped) return;
          Delivery.reconnected(Stream.this);
          networkChanged();
        }

        @Override
        public void onLost(Network n) {
          networkChanged();
          HttpsURLConnection h = socket;
          if (h != null) h.disconnect();
        }
      };

  static void ensure(Context c) {
    if (Build.VERSION.SDK_INT < 26) return;
    try {
      if (live || !Store.get(c).enabled()) return;
      try {
        Delivery.schedule(c);
      } catch (RuntimeException ignored) {
      }
      c.startForegroundService(new Intent(c, Stream.class));
    } catch (RuntimeException ignored) {
      // A periodic job and the next visible activity can still catch up.
    }
  }

  static void poll(Context c) {
    try {
      read(c, null);
    } catch (Exception ignored) {
    }
  }

  static String message(JSONObject event) throws Exception {
    if (!"message".equals(event.optString("event"))) return "";
    String body = event.optString("message");
    return body.startsWith("DD2.") && body.length() <= 512 ? body : "";
  }

  private static void read(Context context, Stream owner) throws Exception {
    Context c = context.getApplicationContext();
    Store s = Store.get(c);
    String self = s.get("self");
    if (!s.enabled() || !self.matches(Wire.TOPIC)) return;
    String cursor = s.get("cursor");
    if (!cursor.matches("[a-zA-Z0-9_-]{8,40}")) cursor = "all";
    String url = Wire.ROOT + self + "/json?since=" + cursor + (owner == null ? "&poll=1" : "");
    HttpsURLConnection h = (HttpsURLConnection) new URL(url).openConnection();
    if (owner != null) owner.socket = h;
    try {
      h.setInstanceFollowRedirects(false);
      h.setUseCaches(false);
      h.setConnectTimeout(8000);
      h.setReadTimeout(owner == null ? 9000 : 95000);
      h.setRequestProperty("Accept-Encoding", "identity");
      int status = h.getResponseCode();
      if (status == 400 && self.equals(s.get("self"))) s.set("cursor", "");
      if (status != 200) throw new IOException("relay");
      try (BufferedReader in =
          new BufferedReader(new InputStreamReader(h.getInputStream(), StandardCharsets.UTF_8))) {
        if (owner != null && !owner.stopped) {
          live = true;
          Delivery.kick(c);
        }
        String line;
        while ((owner == null || !owner.stopped) && (line = in.readLine()) != null) {
          String packet, eventId;
          try {
            if (line.length() > 8192) continue;
            JSONObject event = new JSONObject(line);
            packet = message(event);
            if (packet.isEmpty()) continue;
            eventId = event.optString("id");
          } catch (Exception bad) {
            continue;
          }
          MAIN.post(
              () -> {
                try {
                  if (!s.enabled() || !self.equals(s.get("self"))) return;
                  Push.accept(c, packet);
                  if (eventId.matches("[a-zA-Z0-9_-]{8,40}")) s.set("cursor", eventId);
                } catch (Exception | LinkageError rejected) {
                }
              });
        }
      }
    } finally {
      if (owner != null) {
        owner.socket = null;
        live = false;
      }
      h.disconnect();
    }
  }

  private void listen() {
    int delay = 2;
    while (!stopped) {
      long epoch;
      synchronized (networkGate) {
        while (!stopped && !hasNetwork()) {
          // No timer, wake lock or DNS retry in airplane mode. The network callback resumes us.
          try {
            networkGate.wait();
          } catch (InterruptedException ignored) {
          }
          delay = 2;
        }
        if (stopped) break;
        epoch = generation;
      }
      long before = SystemClock.elapsedRealtime();
      try {
        read(this, this);
      } catch (Exception ignored) {
      }
      if (stopped) break;
      if (SystemClock.elapsedRealtime() - before > 60000) delay = 2;
      synchronized (networkGate) {
        if (!stopped && epoch == generation && hasNetwork()) {
          try {
            networkGate.wait(delay * 1000L);
          } catch (InterruptedException ignored) {
          }
        }
        delay = epoch == generation ? Math.min(120, delay * 2) : 2;
      }
    }
  }

  @Override
  public int onStartCommand(Intent i, int flags, int id) {
    String channel = "detox-listener";
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel(channel, Ui.title(this), NotificationManager.IMPORTANCE_LOW));
    PendingIntent open =
        PendingIntent.getActivity(
            this, 12, new Intent(this, Devices.class), PendingIntent.FLAG_IMMUTABLE);
    Notification n =
        new Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle(Ui.title(this))
            .setContentText(Ui.t(this, "Listening for sessions", "Écoute des sessions activée"))
            .setContentIntent(open)
            .setOngoing(true)
            .build();
    startForeground(0x444403, n);
    if (!Store.get(this).enabled()) {
      stopSelf();
      return START_NOT_STICKY;
    }
    if (worker == null) {
      Engine.restore(this, false);
      worker = new Thread(this::listen, "DetoxStream");

      try {
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(callback);
        monitorRegistered = true;
      } catch (RuntimeException ignored) {
      }
      worker.start();
    }
    return START_STICKY;
  }

  @Override
  public void onDestroy() {
    stopped = true;
    networkChanged();
    live = false;
    try {
      getSystemService(ConnectivityManager.class).unregisterNetworkCallback(callback);
    } catch (RuntimeException ignored) {
    }
    if (worker != null) worker.interrupt();
    HttpsURLConnection h = socket;
    if (h != null) new Thread(h::disconnect).start();
    super.onDestroy();
  }

  @Override
  public IBinder onBind(Intent intent) {
    return null;
  }
}
