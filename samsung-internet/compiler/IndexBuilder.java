// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;

import java.io.*;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Patch-time only. Store keys immediately, without a String collection. */
public final class IndexBuilder {
    private byte[] table = new byte[64], data = new byte[4096];
    private int used=1, keys, rules;
    private final boolean exact;

    public IndexBuilder(boolean exact) { this.exact=exact; }

    private static void put(byte[] a, int p, int v) {
        for (int i=0;i<4;i++) a[p+i] = (byte)(v >>> (8*i));
    }

    private void grow() {
        if (table.length >= (32<<20)) throw new IllegalArgumentException("Trop de clés dans l’index");
        table = new byte[table.length*2];
        for (int pos=1;pos<used;) {
            int entry=pos++, h=RuleIndex.SEED;
            while (data[pos]!=0) h=RuleIndex.step(h,data[pos++] & 255);
            pos++;
            int p=RuleIndex.slot(h,table.length);
            while (RuleIndex.get(table,p)!=0) p=(p+4)&(table.length-1);
            put(table,p,entry);
        }
    }

    private boolean insert(String s,int n,int flag) {
        int p=RuleIndex.slot(RuleIndex.hash(s,0,n),table.length);
        for (int probe=0;probe<512;probe++,p=(p+4)&(table.length-1)) {
            int pos=RuleIndex.get(table,p);
            if (pos==0) {
                int next=used+n+2;
                if (next>RuleIndex.MAX_DATA) throw new IllegalArgumentException("Index supérieur à 96 Mio");
                if (next>data.length) data=Arrays.copyOf(data,Math.min(RuleIndex.MAX_DATA,Math.max(next,data.length*2)));
                put(table,p,used);
                data[used++]=(byte)flag;
                for (int i=0;i<n;i++) data[used++]=(byte)s.charAt(i);
                data[used++]=0;
                if (++keys*6 > table.length) grow();
                return true;
            }
            int i=0;
            while (i<n && data[pos+1+i]==s.charAt(i)) i++;
            if (i==n && data[pos+1+i]==0) {
                boolean added=(data[pos]&flag)==0;
                data[pos]|=(byte)flag;
                return added;
            }
        }
        throw new IllegalArgumentException("Trop de collisions dans l’index");
    }

    public void add(String host,String path) {
        if (!path.isEmpty()) insert(host,host.length(),RuleIndex.PATHS);
        String key=path.isEmpty()?host:host+RuleIndex.pathKey(path,exact && !host.equals("reddit.com"));
        if (insert(key,key.length(),RuleIndex.DOMAIN) && ++rules>2000000)
            throw new IllegalArgumentException("Maximum 2 000 000 règles distinctes");
    }

    public int write(File file) throws IOException {
        if (rules==0) return 0;
        // Rehashing can change displacement. Reject an unbounded cluster before shipping.
        int run=0;
        for (int p=0;p<table.length+2048;p+=4) {
            if (RuleIndex.get(table,p&(table.length-1))==0) run=0;
            else if (++run>=512) throw new IllegalArgumentException("Trop de collisions dans l’index");
        }
        CRC32 crc=new CRC32();
        crc.update(exact?1:0);
        crc.update(table);
        crc.update(data,0,used);
        file.getParentFile().mkdirs();
        try (DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeInt(RuleIndex.MAGIC);
            out.writeInt(table.length);
            out.writeInt(used);
            out.writeInt(exact?1:0);
            out.write(table);
            out.write(data,0,used);
            out.writeLong(crc.getValue());
        }
        return rules;
    }
}
