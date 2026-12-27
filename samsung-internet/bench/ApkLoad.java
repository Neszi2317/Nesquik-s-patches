// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;
import java.util.*;
import java.util.zip.*;
import java.io.*;

public class ApkLoad {
    public static void main(String[] args) throws Exception {
        for(String file:args)try(ZipFile apk=new ZipFile(file)) {
            var entry=apk.getEntry("assets/nesquik-web-v2.bin");
            long[] times=new long[11];
            for(int i=0;i<times.length;i++){
                long t=System.nanoTime();
                try(InputStream in=apk.getInputStream(entry)){
                    RuleIndex snapshot=RuleIndex.read(in);
                    times[i]=System.nanoTime()-t;
                    if(snapshot.matches("https://unused.invalid/"))throw new AssertionError();
                }
            }
            Arrays.sort(times);
            System.out.printf(Locale.ROOT,"%s,%d,%d,%.3f,%.3f%n",file,entry.getSize(),entry.getCompressedSize(),times[5]/1e6,times[10]/1e6);
        }
    }
}
