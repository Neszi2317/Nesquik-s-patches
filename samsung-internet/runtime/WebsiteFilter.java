// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Looper;
import android.util.Log;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** One immutable snapshot per process. Never allow a pending or failed HTTP(S) decision. */
public final class WebsiteFilter {
    private static volatile boolean stockSupported = true;
    private static volatile RuleIndex index;
    private static final AtomicBoolean started = new AtomicBoolean();
    private static final CountDownLatch ready = new CountDownLatch(1);
    private static final String ASSET = "nesquik-web-v2.bin";

    public static boolean rememberSupport(boolean original) {
        stockSupported = original;
        return true;
    }
    public static boolean stockEnabled() { return stockSupported; }

    public static void start(Context context) {
        if (!started.compareAndSet(false,true)) return;
        try {
            AssetManager assets = context.getAssets();
            new Thread(() -> {
                try (InputStream in = assets.open(ASSET, AssetManager.ACCESS_STREAMING)) {
                    index = RuleIndex.read(in);
                } catch (Exception | OutOfMemoryError e) {
                    failure();
                } finally {
                    ready.countDown();
                }
            }, "Nesquik-local-filter").start();
        } catch (Exception | OutOfMemoryError e) {
            failure();
            ready.countDown();
        }
    }

    private static void failure() {
        Log.e("NesquikFilter", "Local index unavailable. HTTP(S) blocked. Repatch the original APK.");
    }

    public static boolean blocked(String url) {
        if (RuleIndex.scheme(url)==0) return false;
        RuleIndex snapshot=index;
        if (snapshot==null && started.get() && Looper.myLooper()!=Looper.getMainLooper()) {
            try {
                ready.await(250,TimeUnit.MILLISECONDS);
                snapshot=index;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (snapshot==null) return true;
        try {
            return snapshot.matches(url);
        } catch (RuntimeException e) {
            failure();
            return true;
        }
    }
}
