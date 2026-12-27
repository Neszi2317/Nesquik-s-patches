// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;

import java.io.*;
import java.util.Locale;
import java.util.zip.CRC32;

/** Immutable after publication. An offset points to flags, ASCII key, zero.
 * No hash-only verdicts. A host with paths has a separate directory entry. */
public final class RuleIndex {
    static final int MAGIC = 0x4e535702, DOMAIN = 1, PATHS = 2, MAX_DATA = 96 << 20;
    static final int SEED = 0x811c9dc5;
    final byte[] table, data;
    final boolean exactCase;

    RuleIndex(byte[] table, byte[] data, boolean exactCase) {
        this.table = table;
        this.data = data;
        this.exactCase = exactCase;
    }

    static int step(int h, int c) { return (h ^ c) * 16777619; }
    static int hash(String key, int start, int end) {
        int h = SEED;
        for (int i = start; i < end; i++) h = step(h, key.charAt(i));
        return h;
    }
    static int get(byte[] a, int p) {
        return (a[p]&255) | ((a[p+1]&255)<<8) | ((a[p+2]&255)<<16) | (a[p+3]<<24);
    }
    static int slot(int hash, int bytes) { return ((hash ^ (hash >>> 16)) << 2) & (bytes-1); }

    private int find(int hash, String host, int start, int end, String path, int length) {
        int p = slot(hash, table.length);
        for (int probe = 0; probe < 512; probe++, p = (p+4) & (table.length-1)) {
            int offset = get(table,p);
            if (offset == 0) return 0;
            int k = offset + 1;
            int i = start;
            while (i < end && data[k] == host.charAt(i)) { k++; i++; }
            if (i != end) continue;
            i = 0;
            while (i < length && data[k] == path.charAt(i)) { k++; i++; }
            if (i == length && data[k] == 0) return data[offset];
        }
        throw new IllegalStateException("Invalid probe chain");
    }

    public static RuleIndex read(InputStream source) throws IOException {
        DataInputStream in = new DataInputStream(source);
        if (in.readInt() != MAGIC) throw new IOException("Unknown local filter format");
        int t = in.readInt(), n = in.readInt(), mode = in.readInt();
        if (t < 64 || t > (32 << 20) || (t & (t-1)) != 0 || n < 4 || n > MAX_DATA ||
                (mode & ~1) != 0) throw new IOException("Invalid local filter size");
        byte[] table = new byte[t], data = new byte[n];
        in.readFully(table);
        in.readFully(data);
        CRC32 crc = new CRC32();
        crc.update(mode);
        crc.update(table);
        crc.update(data);
        if (crc.getValue() != in.readLong() || in.read() != -1) throw new IOException("Damaged local filter");
        return new RuleIndex(table,data,mode == 1);
    }

    // Chromium supplies canonical HTTP(S) URLs. Only normalize unreserved escapes:
    // decoding %2F, %3F or %26 would change path or query boundaries.
    static String escapes(String s) {
        int first = s.indexOf('%');
        if (first < 0) return s;
        StringBuilder b = new StringBuilder(s.length()).append(s,0,first);
        for (int i = first; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i+2 < s.length()) {
                int hi = Character.digit(s.charAt(i+1),16), lo = Character.digit(s.charAt(i+2),16);
                if (hi >= 0 && lo >= 0) {
                    int v = hi*16+lo;
                    if ((v >= 'a' && v <= 'z') || (v >= 'A' && v <= 'Z') ||
                            (v >= '0' && v <= '9') || "-._~".indexOf(v) >= 0) b.append((char)v);
                    else b.append('%').append(Character.toUpperCase(s.charAt(i+1))).append(Character.toUpperCase(s.charAt(i+2)));
                    i += 2;
                    continue;
                }
            }
            b.append(c);
        }
        return b.toString();
    }

    static String pathKey(String path, boolean exact) {
        String s = escapes(path);
        return exact ? s : s.toLowerCase(Locale.ROOT);
    }

    private boolean pathMatches(int h, String host, int start, String path) {
        boolean query = false;
        for (int i=0; i<path.length(); i++) {
            char c = path.charAt(i);
            if (i != 0 && (c=='/' || c=='?' || c=='#' || (query && c=='&')) &&
                    find(h,host,start,host.length(),path,i) != 0) return true;
            if (c=='?') query = true;
            h = step(h,c);
        }
        return !path.isEmpty() && find(h,host,start,host.length(),path,path.length()) != 0;
    }

    static int scheme(String url) {
        if (url == null) return 0;
        if (url.regionMatches(true,0,"https://",0,8)) return 8;
        return url.regionMatches(true,0,"http://",0,7) ? 7 : 0;
    }

    public boolean matches(String url) {
        int begin = scheme(url);
        if (begin == 0) return false;
        int end = begin;
        while (end < url.length()) {
            char c = url.charAt(end);
            if (c=='/' || c=='?' || c=='#' || c=='\\') break;
            if (c=='@') begin = end+1;
            end++;
        }
        if (begin == end) return false;
        boolean ipv6 = url.charAt(begin)=='[';
        int stop = begin;
        if (ipv6) {
            stop = url.indexOf(']',begin)+1;
            if (stop == 0 || stop > end) return false;
        } else {
            while (stop < end && url.charAt(stop)!=':') stop++;
            while (stop > begin && url.charAt(stop-1)=='.') stop--;
        }
        String host = escapes(url.substring(begin,stop)).toLowerCase(Locale.ROOT);
        boolean numeric = true;
        for (int i=0;i<host.length();i++) {
            char c = host.charAt(i);
            if (c!='.' && (c<'0' || c>'9')) { numeric=false; break; }
        }
        int start = 0;
        while (start < host.length()) {
            int h = hash(host,start,host.length());
            int flags = find(h,host,start,host.length(),null,0);
            if ((flags & DOMAIN)!=0) return true;
            if ((flags & PATHS)!=0 && end < url.length()) {
                boolean reddit = host.length()-start==10 && host.endsWith("reddit.com");
                String path = pathKey(url.substring(end), exactCase && !reddit);
                if (pathMatches(h,host,start,path)) return true;
            }
            if (numeric || ipv6) break;
            int dot = host.indexOf('.',start);
            if (dot < 0) break;
            start = dot+1;
        }
        return false;
    }
}
