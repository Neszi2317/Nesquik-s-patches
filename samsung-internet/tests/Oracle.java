// SPDX-License-Identifier: MPL-2.0
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

class Oracle {
    static Method callback;
    static boolean stock;
    static int stockCalls;

    static void check(String url, boolean expect) throws Exception {
        boolean actual = (boolean) callback.invoke(null, url);
        if (expect != actual) throw new AssertionError(url + " -> " + actual);
    }

    // Loopback only. Feed each Location back to the extracted callback manually.
    static void redirect() throws Exception {
        var server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var hits=new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/", e -> {
            String path=e.getRequestURI().getPath();
            if (path.startsWith("/go")) {
                String host=path.equals("/go-deny")?"127.0.0.1":"localhost";
                e.getResponseHeaders().set("Location","http://"+host+":"+server.getAddress().getPort()+"/dest");
                e.sendResponseHeaders(302,-1);
            } else {
                hits.incrementAndGet();
                e.sendResponseHeaders(204,-1);
            }
            e.close();
        });
        server.start();
        try {
            for(String suffix:new String[]{"deny","allow"}) {
                String source="http://localhost:"+server.getAddress().getPort()+"/go-"+suffix;
                check(source,false);
                var c=(java.net.HttpURLConnection)java.net.URI.create(source).toURL().openConnection(java.net.Proxy.NO_PROXY);
                c.setInstanceFollowRedirects(false);
                if(c.getResponseCode()!=302) throw new AssertionError();
                String target=c.getHeaderField("Location");
                c.disconnect();
                if(!(boolean)callback.invoke(null,target)) {
                    var dest=(java.net.HttpURLConnection)java.net.URI.create(target).toURL().openConnection(java.net.Proxy.NO_PROXY);
                    if(dest.getResponseCode()!=204) throw new AssertionError();
                    dest.disconnect();
                }
                if(hits.get()!=(suffix.equals("deny")?0:1)) throw new AssertionError();
            }
            System.out.println("Loopback 302: denied 0 hits, allowed 1 hit");
        } finally {server.stop(0);}
    }

    public static void main(String[] args) throws Exception {
        stock = Boolean.parseBoolean(args[0]);
        String terrace = "com.sec.terrace.browser.net.TerraceUrlFilter";
        Class<?> filter = Class.forName(terrace);
        Class<?> delegate = Class.forName(terrace + "$TerraceUrlFilterDelegate$Delegate");
        Class<?> factory = Class.forName(terrace + "$TerraceUrlFilterDelegate$DelegateFactory");
        ClassLoader loader = Oracle.class.getClassLoader();
        Object stub = Proxy.newProxyInstance(loader, new Class[]{delegate}, (p, m, a) -> {
            if (m.getName().equals("isUrlFilterSupported")) return stock;
            stockCalls++;
            return "https://stock.test/".equals(a[0]);
        });
        Object provider = Proxy.newProxyInstance(loader, new Class[]{factory}, (p,m,a) -> stub);
        filter.getMethod("setDelegateFactory", factory).invoke(null, provider);
        Class<?> bridge = Class.forName("com.sec.terrace.browser.browsing_data.TinUrlFilterBridge");
        Object instance = bridge.getMethod("create", long.class).invoke(null, 0L);
        boolean enabled = (boolean)bridge.getMethod("isUrlFilterSupported").invoke(instance);
        callback = filter.getDeclaredMethod("isBlockedUrl", String.class);
        callback.setAccessible(true);
        if (args[1].equals("empty")) {
            if (enabled != stock) throw new AssertionError("Empty list changed gate");
            check("https://example.org/", false);
            return;
        }
        Class<?> local=Class.forName("fr.nesquik.sbrowser.blocker.WebsiteFilter");
        var blocked=local.getMethod("blocked",String.class);
        if (!(boolean)blocked.invoke(null,"https://allowed.test/")) throw new AssertionError("Open before init");
        local.getMethod("start",android.content.Context.class).invoke(null,new android.content.Context());
        var latch=local.getDeclaredField("ready");
        latch.setAccessible(true);
        if (!((java.util.concurrent.CountDownLatch)latch.get(null)).await(3,java.util.concurrent.TimeUnit.SECONDS))
            throw new AssertionError("Loader timeout");
        if (args[1].equals("corrupt")) {
            check("https://allowed.test/", true);
            check("about:blank", false);
            return;
        }
        if (!enabled) throw new AssertionError("Native gate disabled");
        check("https://stock.test/", stock);
        if (stockCalls != (stock ? 1 : 0)) throw new AssertionError("Stock decision");
        if (args[1].equals("list")) {
            int count=0;
            try(var in=new BufferedReader(new FileReader(args[2]))) {
                String rule;
                while((rule=in.readLine())!=null) {
                    count++;
                    if(rule.startsWith("*."))rule=rule.substring(2);
                    if(!(boolean)callback.invoke(null,"https://"+rule)) throw new AssertionError("Rule "+count);
                }
            }
            check("https://www.reddit.com/",false);
            check("https://www.reddit.com/r/nesquik_bench_test_42",false);
            System.out.println("Passed all "+count+" entries via DEX, stock="+stock);
            return;
        }
        int calls = stockCalls;
        check("https://example.org/", true);
        if (calls != stockCalls) throw new AssertionError("Unexpected stock check");
        if (args[1].equals("stream")) {
            var input = new BufferedReader(new InputStreamReader(System.in));
            for (String line; (line = input.readLine()) != null;)
                System.out.println(callback.invoke(null, line));
            return;
        }
        String[] deny = {"https://a.b.EXAMPLE.org.:443/x", "http://user:pw@example.org/",
            "http://example.net/else", "https://old.reddit.com/R/EXAMPLE/comments/1",
            "https://reddit.com/r/second", "https://example.com/BLOCKED?x", "https://example.com/blocked/a",
            "https://blocked.test/", "http://foo.blocked.test/a", "http://[::1]:8080/x",
            "https://127.0.0.1/", "https://query.test/path?x=1&b=2"};
        String[] allow = {"https://example.org.allowed.test/", "https://notexample.org/",
            "https://example.org@allowed.test/", "https://example.com/blocked-other",
            "https://www.reddit.com/r/example_other", "https://query.test/path?x=12",
            "https://allowed.test/?x=example.org", "about:blank", "file:///example.org", null};
        for (String u : deny) check(u, true);
        for (String u : allow) check(u, false);
        redirect();
        System.out.println("Pass: native gate, stock delegation and " + (deny.length + allow.length) + " URL cases.");
    }
}
