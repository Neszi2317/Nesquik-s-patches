// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.blocker;
import fr.nesquik.patches.sbrowser.DomainRules;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.stream.IntStream;

public class Checks {
    static int checks;
    static void require(boolean v) {if(!v) throw new AssertionError("case "+checks); checks++;}
    static void invalid(File input,File out,String message) throws Exception {
        try {
            DomainRules.INSTANCE.compile(List.of(),input,false,out);
            throw new AssertionError("accepted invalid file");
        } catch (IllegalArgumentException ex) {require(ex.getMessage().contains(message));}
    }
    static RuleIndex load(File out) throws Exception {
        try(var in=new FileInputStream(out)){return RuleIndex.read(in);}
    }
    public static void main(String[] args) throws Exception {
        File dir=Files.createTempDirectory("checks").toFile();
        File input=new File(dir,"test.txt"), out=new File(dir,"out");
        try {
            require(DomainRules.INSTANCE.compile(List.of(),null,false,out)==0 && !out.exists());
            invalid(input,out,"absent");
            Files.write(input.toPath(),new byte[]{(byte)0xc3,0x28});
            invalid(input,out,"UTF-8");
            try(RandomAccessFile r=new RandomAccessFile(input,"rw")){r.setLength((32L<<20)+1);}
            invalid(input,out,"32 Mio");
            for(String bad:List.of("bad.test:42","x..test","ftp://test","https://user@host.org","alpha.*.test","x\u0000y")) {
                Files.writeString(input.toPath(),"valid.test\r\n"+bad);
                invalid(input,out,"ligne 2");
            }
            Files.writeString(input.toPath(),"\ufeff# été\r\n\nExample.org  *.blocked.test  # note\r\n/r/Test_1\n" +
                    "old.reddit.com/r/test_1  https://www.Example.org/\nq.test/Path?X=A\n" +
                    "bûcher.test/café\na.test/Dir\n192.0.2.1\n[0:0:0:0:0:0:0:1]\n");
            for(boolean exact:new boolean[]{false,true}){
                require(DomainRules.INSTANCE.compile(List.of("a.test/Dir\nmanual.test"),input,exact,out)==9);
                RuleIndex index=load(out);
                for(String s:List.of("https://a.example.org./", "http://example.org:8080","https://blocked.test",
                        "http://a.b.blocked.test","https://old.reddit.com/R/tEst_1/comments",
                        "https://reddit.com/%72/%54est_1?x=3","https://q.test/Path?X=A&z=2",
                        "https://manual.test","https://a.test/Dir#fragment","https://192.0.2.1",
                        "http://[::1]:8080/","https://"+java.net.IDN.toASCII("bûcher.test")+"/caf%C3%A9",
                        "https://user:passwd@%65xample.org.","https://reddit.com/r/test_1/"+"x".repeat(9000)))
                    require(index.matches(s));
                for(String s:List.of("https://reddit.com", "https://reddit.com/r/test_12",
                        "https://reddit.com/r/test_1%2Fmore","https://reddit.com/r/other",
                        "https://notexample.org","https://example.org.good.test","http://example.org@safe.test",
                        "https://safe.test/?url=example.org","file:///example.org","https://q.test/Path?X=AB",
                        "https://a.test/Directory","about:blank","https://1.192.0.2.1"))require(!index.matches(s));
                require(index.matches("https://a.test/dir")!=exact);
                require(index.matches("https://q.test/Path?X=a")!=exact);
                require(!index.matches(null));
                IntStream.range(0,100000).parallel().forEach(i->{
                    if(index.matches((i%2==0)?"https://example.org/":"http://reddit.com/")!=(i%2==0))
                        throw new AssertionError();
                });
                byte[] original=Files.readAllBytes(out.toPath());
                original[original.length-12]^=1;
                Files.write(out.toPath(),original);
                try {load(out);throw new AssertionError();}catch(IOException expected){checks++;}
            }
            System.out.println("PASS "+checks+" checks, 200000 concurrent decisions");
        } finally {out.delete();input.delete();dir.delete();}
    }
}
