package fr.nesquik.visual;

import java.util.Random;
public class SegmentsTest {
    static int checks;
    static void check(boolean ok) {
        ++checks;
        if (!ok) throw new AssertionError(checks);
    }
    public static void main(String[] args) throws Exception {
        Segments s = Segments.parse("00:15 - 00:28\r\n01:32 - 01:45\n04:10 - 05:23\n12:05 - 13:42");
        check(s.size()==4);
        check(s.distance(14999,0)==1);
        check(s.distance(15000,0)<0);
        check(s.distance(28000,0)==64000);
        check(s.distance(14750,250)<0);
        check(s.distance(28250,250)>0);
        check(s.distance(822000,0)==Long.MAX_VALUE);
        check(Segments.parse("01:02:03.125 --> 01:03:00,9").toString().equals("01:02:03.125 - 01:03:00.900"));
        check(Segments.parse("1:00—1:01\n0:00–0:03\n0:02 - 1:00").toString().equals("00:00 - 01:01"));
        for (String invalid : new String[]{"0:61-0:63","-1:00-1:00","00:00 - 00:00","2:00 - 1:30",
                "01:60:00 - 02:00:00","00:10 - 01:00\nfoo","00:5-00:6","12:12.1234 - 15:00"}) {
            try { Segments.parse(invalid); check(false); } catch (IllegalArgumentException ok) { check(true); }
        }
        check(Segments.valid("A-bcd_12345"));
        check(!Segments.valid("A-bcd_1234?"));
        Segments.Library l = new Segments.Library();
        l.videos.put("A-bcd_12345",s);
        l.enabled = false;
        String json = l.encode();
        Segments.Library restored = Segments.Library.decode(json);
        check(!restored.enabled && restored.videos.get("A-bcd_12345").toString().equals(s.toString()));
        for (String bad : new String[]{"{}",json+"x",json.replace("A-bcd_12345","broken"),json.replace("250","-1"),
                json.replace("00:15","00:59"),json.replace("false","1")}) {
            try { Segments.Library.decode(bad); check(false); } catch (Exception ok) { check(true); }
        }
        Segments mixed = Segments.parse("00:00-00:30 M\n00:03-00:06 S\n00:05-00:08 s\n00:28-00:41 S");
        check(mixed.size()==3);
        check(mixed.skipTarget(2999)==-1 && mixed.untilSkip(2999)==1);
        check(mixed.skipTarget(3000)==8000 && mixed.skipTarget(7999)==8000);
        check(mixed.skipTarget(8000)==-1 && mixed.distance(8000,0)<0);
        check(mixed.skipTarget(28100)==41000 && mixed.skipTarget(41000)==-1);
        check(mixed.distance(41249,250)<0 && mixed.distance(41250,250)>0);
        check(Segments.parse("0:01-0:03 m\n0:07-0:10",true).skipTarget(1500)==-1);
        check(Segments.parse("0:01-0:03 m\n0:07-0:10",true).skipTarget(7500)==10000);
        for (String invalid : new String[]{"0:01-0:02 MS","0:01-0:02 Z","0:01-0:02 M S"}) {
            try { Segments.parse(invalid); check(false); } catch (IllegalArgumentException ok) { check(true); }
        }
        String v1="{\"version\":1,\"marginMs\":333,\"enabled\":true,\"videos\":{\"A-bcd_12345\":\"00:00 - 00:01\"}}";
        Segments.Library old = Segments.Library.decode(v1);
        check(old.margin==333 && old.videos.get("A-bcd_12345").skipTarget(0)==-1);
        old.videos.put("B-bcd_12345",mixed);
        Segments.Library v2=Segments.Library.decode(old.encode());
        check(v2.videos.get("A-bcd_12345").skipTarget(0)==-1);
        check(v2.videos.get("B-bcd_12345").toString().equals(mixed.toString()));
        for (String bad : new String[]{v1.replace("00:01","00:01 S"),v1.replace(":1,",":4,")}) {
            try { Segments.Library.decode(bad); check(false); } catch (Exception ok) { check(true); }
        }
        Segments partial = Segments.parse("00:01-00:04 Z(0,20,500,700)\n00:03-00:05 Z(0,20,500,700)\n"
                +"00:02-00:03 Z(800,800,200,200)\n00:04-00:06 M\n00:04-00:05 S",true);
        check(partial.size()==4 && partial.distance(2000,0)==2000 && partial.skipTarget(3000)==-1);
        check(partial.hasZone(750,250) && !partial.hasZone(5250,250));
        Segments.Window frame = new Segments.Window();
        frame.update(partial,749,250,0);
        check(frame.visible.length==0 && frame.delay==1);
        frame.update(partial,750,250,0);
        check(frame.visible.length==1 && frame.delay==1000);
        frame.update(partial,2000,0,0);
        check(frame.visible.length==2 && frame.delay==1000);
        frame.update(partial,3000,0,0);
        check(frame.visible.length==1 && frame.delay==2000);
        frame.update(partial,5000,0,0);
        check(frame.visible.length==0 && frame.delay==Long.MAX_VALUE);
        frame.update(partial,1980,0,20);
        check(frame.visible.length==2 && frame.delay==1020);
        old.videos.put("Z-bcd_12345",partial);
        String spatial = old.encode();
        check(Segments.Library.decode(spatial).videos.get("Z-bcd_12345").toString().equals(partial.toString()));
        for (String invalid : new String[]{"Z(0,0,0,1)","Z(1000,0,1,1)","Z(1,1,1000,20)","Z(0,0,99,1001)",
                "Z(0,0,1)","Z(-1,0,1,1)","S Z(1,2,3,4)","Z(1,2,3,4) M"}) {
            try { Segments.parse("00:00-00:10 "+invalid); check(false); }
            catch (IllegalArgumentException ok) { check(true); }
        }
        Random random = new Random(579);
        for (int n=0;n<100;n++) {
            boolean[] jumps = new boolean[5000];
            boolean[] expected = new boolean[5000];
            StringBuilder rows = new StringBuilder();
            int margin = random.nextInt(50);
            for (int i=0;i<20;i++) {
                int start=random.nextInt(4900), end=start+random.nextInt(99)+1;
                boolean skip=random.nextBoolean();
                rows.append(Segments.clock(start)+" - "+Segments.clock(end)+(skip?" S":" M")+"\n");
                if(skip) java.util.Arrays.fill(jumps,start,end,true);
                java.util.Arrays.fill(expected,Math.max(0,start-margin),Math.min(expected.length,end+margin),true);
            }
            Segments parsed = Segments.parse(rows.toString());
            check(Segments.parse(parsed.toString()).toString().equals(parsed.toString()));
            long end=-1;
            for(int t=expected.length-1;t>=0;t--) {
                check((parsed.distance(t,margin)<0)==expected[t]);
                if (!jumps[t]) end=-1; else if (end<0) end=t+1;
                check(parsed.skipTarget(t)==end);
            }
        }
        // A naive reference raster for simultaneous regions, repeated footprints and random seeks.
        for (int n=0;n<40;n++) {
            int[] expected=new int[5000];
            int margin=random.nextInt(50), lead=random.nextInt(80);
            StringBuilder rows=new StringBuilder();
            for (int i=0;i<80;i++) {
                int start=random.nextInt(4500), end=start+1+random.nextInt(499), x=random.nextInt(16);
                rows.append(Segments.clock(start)+" - "+Segments.clock(end)+" Z("+x+",0,25,1000)\n");
                for (int t=Math.max(0,start-margin-lead);t<Math.min(end+margin,5000);t++) expected[t]|=1<<x;
            }
            Segments list=Segments.parse(rows.toString());
            for (int t=0;t<5000;t++) {
                int now=t%2==0 ? t : random.nextInt(5000);
                frame.update(list,now,margin,lead);
                int seen=0;
                for (Segments.Zone z : frame.visible) seen|=1<<z.x;
                check(seen==expected[now] && frame.delay>0);
            }
        }
        System.out.println(checks+" assertions OK");
    }
}
