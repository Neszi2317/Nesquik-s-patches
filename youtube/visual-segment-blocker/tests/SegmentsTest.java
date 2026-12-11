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
        Random random = new Random(579);
        for (int n=0;n<100;n++) {
            boolean[] expected = new boolean[5000];
            StringBuilder rows = new StringBuilder();
            int margin = random.nextInt(50);
            for (int i=0;i<20;i++) {
                int start=random.nextInt(4900), end=start+random.nextInt(99)+1;
                rows.append(Segments.clock(start)+" - "+Segments.clock(end)+"\n");
                java.util.Arrays.fill(expected,Math.max(0,start-margin),Math.min(expected.length,end+margin),true);
            }
            Segments parsed = Segments.parse(rows.toString());
            check(Segments.parse(parsed.toString()).toString().equals(parsed.toString()));
            for(int t=0;t<expected.length;t++) check((parsed.distance(t,margin)<0)==expected[t]);
        }
        System.out.println(checks+" assertions OK");
    }
}
