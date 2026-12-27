// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;
import fr.nesquik.patches.sbrowser.DomainRules;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.function.Predicate;
import java.util.zip.*;

public class Benchmark {
    static long now(){ return System.nanoTime(); }
    static long heap() throws Exception {
        System.gc(); Thread.sleep(100);
        return Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
    }
    static void measure(String name, Predicate<String> test, String[] urls, boolean[] expected) {
        final int count=200000;
        long[] times=new long[count];
        long sum=0;
        for(int i=-100000;i<count;i++) {
            int k=i & (urls.length-1);
            long start=now();
            boolean decision=test.test(urls[k]);
            long elapsed=now()-start;
            if (expected[k]!=decision) throw new AssertionError("Mismatch at case "+k);
            if(i>=0){ times[i]=elapsed; sum+=elapsed; }
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"%s,%.1f,%d,%d,%d,%d%n",name,sum/(double)count,times[count/2],times[count*95/100],times[count*99/100],times[count-1]);
    }
    static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceFirst("^\\*\\.","").replaceFirst("/$","");
    }
    static RuleIndex load(File f) throws Exception {
        try(var in=new FileInputStream(f)){return RuleIndex.read(in);}
    }
    public static void main(String[] args) throws Exception {
        File input=new File(args[0]), output=new File(args[1]);
        List<String> lines=Files.readAllLines(input.toPath());
        int n=lines.size();
        String[] urls=new String[16384];
        boolean[] expected=new boolean[urls.length];
        Random random=new Random(42);
        for (int k=0;k<urls.length;k++) {
            String s=normalize(lines.get(random.nextInt(n)));
            expected[k]=(k%4<2);
            urls[k]=switch(k%4){
                case 0 -> "https://"+s;
                case 1 -> "http://a.b."+s+"/next?q=1";
                case 2 -> "https://www.allowed"+k+".example.invalid/"+s;
                default -> "https://www.reddit.com/r/nesquik_bench_test_"+k;
            };
        }
        long begin=now();
        int unique=DomainRules.INSTANCE.compile(List.of(),input,false,output);
        double build=(now()-begin)/1e6;
        heap();
        long before=heap();
        begin=now();
        RuleIndex index=load(output);
        double loadTime=(now()-begin)/1e6;
        long mem=(long)index.table.length+index.data.length;
        long[] loads=new long[7];
        for(int i=0;i<loads.length;i++) {
            long t=now();
            var fresh=load(output);
            loads[i]=now()-t;
            if(!fresh.matches(urls[0])) throw new AssertionError();
        }
        Arrays.sort(loads);
        Deflater d=new Deflater(6,true);
        try(var z=new DeflaterOutputStream(OutputStream.nullOutputStream(),d)) { Files.copy(output.toPath(),z); }
        long compressed=d.getBytesWritten();d.end();
        int checked=0;
        for(String line:lines) {
            if(!index.matches("https://"+normalize(line))) throw new AssertionError("Rule "+(checked+1));
            checked++;
        }
        System.out.printf(Locale.ROOT,"index,%d,%d,%.2f,%.2f,%.2f,%d,%d,%d%n",n,unique,build,loadTime,loads[3]/1e6,mem,output.length(),compressed);
        measure("compact",index::matches,urls,expected);
        List<String> chunks=new ArrayList<>();
        StringBuilder chunk=new StringBuilder();
        for(String line:lines) {
            chunk.append(normalize(line)).append('\n');
            if(chunk.length()>11900){chunks.add(chunk.toString());chunk.setLength(0);}
        }
        if(chunk.length()>0)chunks.add(chunk.toString());
        heap();
        before=heap();
        begin=now();
        LegacyFilter old=new LegacyFilter();
        for(String literal:chunks) old.addChunk(literal);
        double oldLoad=(now()-begin)/1e6;
        long oldMem=heap()-before;
        System.out.printf(Locale.ROOT,"legacy,%d,%.2f,%d%n",n,oldLoad,oldMem);
        measure("HashSet",old::matches,urls,expected);
        java.lang.ref.Reference.reachabilityFence(index);
        java.lang.ref.Reference.reachabilityFence(chunks);
        java.lang.ref.Reference.reachabilityFence(lines);
    }
}
