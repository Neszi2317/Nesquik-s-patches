package fr.nesquik.detox;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.os.*;
import com.urbandroid.ddc.model.Challenge;
import com.urbandroid.ddc.receiver.StartDetoxReceiver;
import com.urbandroid.ddc.service.ChallengeService;
import com.urbandroid.ddc.service.DdcAccessibilityService;
import java.security.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(
    sdk = 37,
    manifest = Config.NONE,
    instrumentedPackages = {"fr.nesquik.detox", "com.urbandroid.ddc"},
    shadows = {
      SessionTest.Keys.class,
      SessionTest.Network.class,
      SessionTest.Reader.class,
      SessionTest.Block.class,
      SessionTest.Access.class,
      SessionTest.Service.class
    })
public class SessionTest {
  @Implements(value = Identity.class, isInAndroidSdk = false)
  public static class Keys {
    @Implementation
    protected static SecretKey key(Store s) {
      return secret;
    }

    @Implementation
    protected static void install(String self, byte[] data) {
      secret = new SecretKeySpec(data, "AES");
    }
  }

  @Implements(value = Delivery.class, isInAndroidSdk = false)
  public static class Network {
    @Implementation
    protected static void kick(Context c) {}
  }

  @Implements(value = Engine.class, isInAndroidSdk = false)
  public static class Reader {
    @Implementation
    protected static Challenge current(Context c) {
      return host;
    }
  }

  @Implements(value = StartDetoxReceiver.class, isInAndroidSdk = false)
  public static class Block {
    @Implementation
    protected void onReceive(Context c, Intent i) {
      assertEquals("com.urbandroid.ddc.START_DETOX", i.getAction());
      assertEquals(java.util.Collections.singleton("time_extra"), i.getExtras().keySet());
      starts++;
      long end =
          org.robolectric.shadows.ShadowSystem.currentTimeMillis()
              + i.getLongExtra("time_extra", -1);
      host = session(end);
      running = true;
      Ui.confirmed(c);
    }
  }

  @Implements(value = DdcAccessibilityService.class, isInAndroidSdk = false)
  public static class Access {
    @Implementation
    protected static boolean isAccessibilityEnabled(Context c) {
      return permission;
    }
  }

  @Implements(value = ChallengeService.class, isInAndroidSdk = false)
  public static class Service {
    @Implementation
    protected static boolean isRunning() {
      return running;
    }
  }

  private static Challenge session(long end) {
    return new Challenge() {
      @Override
      public long getEndTime() {
        return end;
      }
    };
  }

  static SecretKey secret;
  static Challenge host;
  static boolean running, permission;
  static int starts;
  Context c;
  Store db;
  String self, peer, packet, id;
  long end;

  @Before
  public void setup() throws Exception {
    android.os.SystemClock.setCurrentTimeMillis(1795800000000L);
    java.lang.reflect.Field singleton = Store.class.getDeclaredField("instance");
    singleton.setAccessible(true);
    Store previous = (Store) singleton.get(null);
    if (previous != null && previous.db.isOpen()) previous.db.close();
    singleton.set(null, null);
    c = RuntimeEnvironment.getApplication();
    db = Store.get(c);
    for (String table : new String[] {"cfg", "peers", "inbox", "tx", "sent"})
      db.db.delete(table, null, null);
    Identity.pair(db, Wire.code(), true);
    self = db.get("self");
    peer = db.get("peer");
    permission = true;
    running = false;
    host = null;
    starts = 0;
    long now = org.robolectric.shadows.ShadowSystem.currentTimeMillis();
    end = now + 60000;
    id = Wire.nonce();
    packet = Wire.seal(secret, peer, self, id, "start", now, end);
    ((org.robolectric.shadows.ShadowPowerManager)
            org.robolectric.shadow.api.Shadow.extract(c.getSystemService(PowerManager.class)))
        .setIgnoringBatteryOptimizations(c.getPackageName(), true);
  }

  private void deliver(String body) {
    try {
      Push.accept(c, body);
    } catch (GeneralSecurityException | IllegalArgumentException rejected) {
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private void send() {
    deliver(packet);
  }

  private String state() {
    return db.one("SELECT state FROM inbox WHERE peer=? AND id=?", peer, id);
  }

  @Test
  public void duplicateAndProcessReopen() throws Exception {
    send();
    send();
    assertEquals(1, starts);
    assertEquals("active", state());
    assertTrue(Math.abs(host.getEndTime() - end) < 1500);
    assertEquals("0", db.one("SELECT count(*) FROM tx WHERE kind='start'"));
    db.db.close();
    java.lang.reflect.Field f = Store.class.getDeclaredField("instance");
    f.setAccessible(true);
    f.set(null, null);
    db = Store.get(c);
    send();
    assertEquals(1, starts);
    assertEquals("active", state());
  }

  @Test
  public void activeSessionKept() {
    host = session(end + 7200000);
    running = true;
    long before = host.getEndTime();
    send();
    assertEquals(0, starts);
    assertEquals(before, host.getEndTime());
    assertEquals("busy", state());
  }

  @Test
  public void deniedBackgroundThenForeground() throws Exception {
    ((org.robolectric.shadows.ShadowPowerManager)
            org.robolectric.shadow.api.Shadow.extract(c.getSystemService(PowerManager.class)))
        .setIgnoringBatteryOptimizations(c.getPackageName(), false);
    send();
    assertEquals("tap", state());
    assertEquals(0, starts);
    Engine.apply(c, Wire.open(secret, packet, self, peer, end - 60000), true);
    assertEquals(1, starts);
    ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
    assertEquals("active", state());
  }

  @Test
  public void invalidExpiredAndRevoked() throws Exception {
    deliver(
        packet.substring(0, 40) + (packet.charAt(40) == 'a' ? "b" : "a") + packet.substring(41));
    assertEquals("", state());
    deliver(Wire.seal(secret, self, peer, id, "start", end - 60000, end));
    assertEquals("", state());
    long now = org.robolectric.shadows.ShadowSystem.currentTimeMillis();
    deliver(Wire.seal(secret, peer, self, id, "start", now - 9000, now - 1));
    assertEquals("", state());
    db.set("enabled", "0");
    db.remove(peer);
    send();
    assertEquals(0, starts);
    assertEquals("", state());
  }

  @Test
  public void missingPermissionsDoNotStart() {
    permission = false;
    send();
    assertEquals("tap", state());
    assertEquals(0, starts);
  }

  @Test
  public void automaticAndDisabled() {
    host = session(end);
    db.set("enabled", "0");
    Ui.confirmed(c);
    assertEquals("0", db.one("SELECT count(*) FROM sent"));
    db.set("enabled", "1");
    Ui.confirmed(c);
    Ui.confirmed(c);
    assertEquals("1", db.one("SELECT count(*) FROM sent"));
  }

  @Test
  public void twoDatabasesBothWays() throws Exception {
    java.lang.reflect.Field instance = Store.class.getDeclaredField("instance");
    instance.setAccessible(true);
    db.db.delete("cfg", null, null);
    db.db.delete("peers", null, null);
    String code = Wire.code();
    Identity.pair(db, code, true);
    Context otherContext =
        new ContextWrapper(c) {
          @Override
          public Context getApplicationContext() {
            return this;
          }

          @Override
          public java.io.File getNoBackupFilesDir() {
            java.io.File dir = new java.io.File(c.getNoBackupFilesDir(), "second");
            dir.mkdirs();
            return dir;
          }
        };
    instance.set(null, null);
    Store other = Store.get(otherContext);
    for (String t : new String[] {"cfg", "peers", "tx", "inbox", "sent"})
      other.db.delete(t, null, null);
    Identity.pair(other, code, false);
    assertEquals(db.get("peer"), other.get("self"));
    boolean relay = Wire.ROOT.startsWith("https://localhost:");
    java.lang.reflect.Method flush = Delivery.class.getDeclaredMethod("flush", Context.class);
    flush.setAccessible(true);
    for (int i = 0; i < 2; i++) {
      Store from = i == 0 ? db : other, to = i == 0 ? other : db;
      instance.set(null, from);
      host = session(end);
      running = true;
      Ui.confirmed(c);
      String msg = from.one("SELECT packet FROM tx WHERE kind='start'");
      assertFalse(msg.isEmpty());
      ShadowLooper.idleMainLooper(5, java.util.concurrent.TimeUnit.SECONDS);
      assertEquals(end, host.getEndTime());
      if (relay) assertEquals(false, flush.invoke(null, c));
      instance.set(null, to);
      host = null;
      running = false;
      if (relay) {
        Stream.poll(c);
        ShadowLooper.idleMainLooper();
        assertEquals(i + 1, starts);
        assertFalse(to.get("cursor").isEmpty());
      }
      Push.accept(c, msg);
      Push.accept(c, msg);
      ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
      assertEquals(i + 1, starts);
      assertEquals(end, host.getEndTime(), 1000);
      assertEquals("0", to.one("SELECT count(*) FROM tx WHERE kind='start'"));
      String ack = to.one("SELECT packet FROM tx WHERE kind='ack' ORDER BY rowid DESC LIMIT 1");
      if (relay) assertEquals(false, flush.invoke(null, c));
      instance.set(null, from);
      if (relay) {
        Stream.poll(c);
        ShadowLooper.idleMainLooper();
        assertEquals("active", from.one("SELECT state FROM sent ORDER BY rowid DESC LIMIT 1"));
      }
      Push.accept(c, ack);
      assertEquals("active", from.one("SELECT state FROM sent ORDER BY rowid DESC LIMIT 1"));
      assertEquals("0", from.one("SELECT count(*) FROM tx WHERE kind='start'"));
      end += 60000;
    }
    instance.set(null, db);
    other.db.close();
  }

  @Test
  public void settingsLockedDuringSession() {
    host = session(end);
    running = true;
    assertTrue(Devices.locked(c));
    assertTrue(db.enabled());
  }

  @Test
  public void resumeAfterPermissionAndProcessRestart() throws Exception {
    permission = false;
    send();
    assertEquals("tap", state());
    db.db.close();
    java.lang.reflect.Field f = Store.class.getDeclaredField("instance");
    f.setAccessible(true);
    f.set(null, null);
    permission = true;
    db = Store.get(c);
    Engine.restore(c, false);
    ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
    assertEquals(1, starts);
    assertEquals("active", state());
    assertEquals(self, db.get("self"));
  }

  @Test
  public void bootOnlyStartsWhenEnabled() {
    Boot boot = new Boot();
    Intent intent = new Intent(Intent.ACTION_BOOT_COMPLETED);
    db.set("enabled", "0");
    boot.onReceive(c, intent);
    assertNull(Shadows.shadowOf((Application) c).getNextStartedService());
    db.set("enabled", "1");
    boot.onReceive(c, intent);
    Intent started = Shadows.shadowOf((Application) c).getNextStartedService();
    assertEquals(Stream.class.getName(), started.getComponent().getClassName());
  }

  @Test
  public void disabledIntervalNeverReplayed() throws Exception {
    db.set("enabled", "0");
    send();
    assertEquals(0, starts);
    db.set("since", String.valueOf(end - 30000));
    db.set("enabled", "1");
    send();
    assertEquals(0, starts);
  }

  private final class Builder extends com.google.android.material.dialog.MaterialAlertDialogBuilder {
    android.widget.RadioGroup group;
    Builder(){super(c);}
    @Override public Context getContext(){return c;}
    @Override public Builder setView(android.view.View view){
      group=(android.widget.RadioGroup)view;
      return this;
    }
  }

  @Test public void manualLocalThenBoth() {
    Builder first=new Builder();
    int[] count={0};
    DialogInterface.OnClickListener nativeClick=(dialog,which)->{
      count[0]++; host=session(end); Ui.confirmed(c);
    };
    DialogInterface.OnClickListener click=Scope.decorate(first,nativeClick);
    assertNotNull(first.group);
    assertTrue(((android.widget.RadioButton)first.group.getChildAt(0)).isChecked());
    first.group.getChildAt(1).performClick();
    click.onClick(null,-1);
    assertEquals(1,count[0]);
    assertEquals("0",db.one("SELECT count(*) FROM tx"));
    assertTrue(db.enabled());
    assertFalse(Scope.localOnly());
    Builder second=new Builder();
    host=null;
    Scope.decorate(second,nativeClick).onClick(null,-1);
    assertEquals(2,count[0]);
    assertEquals("1",db.one("SELECT count(*) FROM tx WHERE kind='start'"));
  }

  @Test public void localDefaultAndOverride() {
    db.set("manualLocal","1");
    Builder b=new Builder();
    DialogInterface.OnClickListener cb=Scope.decorate(b,(d,w)->{ host=session(end); Ui.confirmed(c); });
    assertTrue(((android.widget.RadioButton)b.group.getChildAt(1)).isChecked());
    b.group.getChildAt(0).performClick(); cb.onClick(null,-1);
    assertEquals("1",db.one("SELECT count(*) FROM tx WHERE kind='start'"));
    assertEquals("1",db.get("manualLocal"));
  }

  @Test public void cancelledDialogDoesNotAffectAutomaticStart() {
    Builder b=new Builder();
    Scope.decorate(b,(d,w)->fail("cancelled"));
    b.group.getChildAt(1).performClick();
    assertFalse(Scope.localOnly());
    assertEquals("0",db.one("SELECT count(*) FROM tx"));
    host=session(end); Ui.confirmed(c);
    assertEquals("1",db.one("SELECT count(*) FROM tx WHERE kind='start'"));
  }

  @Test public void noSelectorWhenDisabled() {
    db.set("enabled","0");
    Builder b=new Builder(); DialogInterface.OnClickListener orig=(d,w)->{};
    assertSame(orig,Scope.decorate(b,orig)); assertNull(b.group);
  }

  @Test public void exceptionDoesNotLeakChoice() {
    try {
      Scope.invoke(true,(d,w)->{ assertTrue(Scope.localOnly()); throw new IllegalStateException(); },null,-1);
      fail("native exception swallowed");
    } catch (IllegalStateException expected) {}
    assertFalse(Scope.localOnly());
    host=session(end); Ui.confirmed(c);
    assertEquals("1",db.one("SELECT count(*) FROM tx WHERE kind='start'"));
  }

  @Test public void localSelectionKeepsReceiverEnabled() throws Exception {
    Scope.invoke(true,(d,w)->{host=session(end); Ui.confirmed(c);},null,-1);
    assertEquals("0",db.one("SELECT count(*) FROM tx"));
    host=null; running=false;
    send();
    assertEquals(1,starts);
    assertEquals("0",db.one("SELECT count(*) FROM tx WHERE kind='start'"));
  }

  @Test public void airplaneModeWaitsWithoutRetryTimer() throws Exception {
    android.net.ConnectivityManager cm = c.getSystemService(android.net.ConnectivityManager.class);
    Shadows.shadowOf(cm).setActiveNetworkInfo(null);
    assertNull(cm.getActiveNetwork());
    org.robolectric.android.controller.ServiceController<Stream> service=Robolectric.buildService(Stream.class).create();
    Stream listener=service.get();
    Thread worker=null;
    try {
      listener.onStartCommand(new Intent(),0,1);
      java.lang.reflect.Field field=Stream.class.getDeclaredField("worker");
      field.setAccessible(true);
      worker=(Thread)field.get(listener);
      for(int i=0;i<100 && worker.getState()!=Thread.State.WAITING;i++) Thread.sleep(20);
      assertEquals(Thread.State.WAITING,worker.getState());
      Thread.sleep(2300);
      assertEquals(Thread.State.WAITING,worker.getState());
      assertFalse(Stream.live);
    } finally { service.destroy(); }
    worker.join(3000);
    assertFalse(worker.isAlive());
  }

  @Test public void liveStreamNotRestartedOnResume() {
    Stream.live=true;
    try {
      Stream.ensure(c);
      assertNull(Shadows.shadowOf((Application)c).getNextStartedService());
    } finally { Stream.live=false; }
  }
}
