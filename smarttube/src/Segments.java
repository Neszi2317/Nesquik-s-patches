package fr.nesquik.tv;

import java.util.*;
import java.util.regex.*;


/** Immutable sorted pairs of milliseconds, inclusive start and exclusive end. */
final class Segments {
    private static final String CLOCK = "(?:\\d{1,4}:)?\\d{1,4}:[0-5]\\d(?:[.,]\\d{1,3})?";
    private static final Pattern ROW = Pattern.compile("^("+CLOCK+")\\s*(?:-->|-|–|—|→)\\s*("+CLOCK+")(?:\\s*([MmSs]|[Zz]\\((\\d{1,4}),(\\d{1,4}),(\\d{1,4}),(\\d{1,4})\\)))?$");
    private static final Pattern ID = Pattern.compile("[a-zA-Z0-9_-]{11}");
    /** Parts per thousand of the renderer, independent of screen size and density. */
    static final class Zone {
        final int x, y, w, h;
        Zone(int x, int y, int w, int h) {
            if (x<0 || y<0 || w<1 || h<1 || w>1000 || h>1000 || x>1000-w || y>1000-h)
                throw new IllegalArgumentException();
            this.x=x;
            this.y=y;
            this.w=w;
            this.h=h;
        }
        @Override public String toString() { return "Z("+x+","+y+","+w+","+h+")"; }
    }

    static final class Range {
        final long start, end;
        final boolean skip;
        final Zone zone;
        Range(long start, long end, boolean skip) { this(start,end,skip,null); }
        Range(long start, long end, boolean skip, Zone zone) {
            this.zone = zone;
            this.start = start;
            this.end = end;
            this.skip = skip;
        }
        String label() { return clock(start) + "-" + clock(end); }
    }

    private final List<Range> entries;
    private final long[] times, skips, starts, ends;
    private final List<Range> zones;
    static final Segments EMPTY = new Segments(new ArrayList<Range>());

    // Keep masks and skips independent so a skip nested inside a mask remains editable.
    // The mask covers their union, including skips that the player cannot perform.
    private Segments(List<Range> rows) {
        Collections.sort(rows,(a,b)->Long.compare(a.start,b.start));
        // Merge only equal footprints. Two overlapping rectangles can be visible together.
        Map<String,List<Range>> groups = new LinkedHashMap<>();
        for (Range r : rows) if (r.zone != null)
            {
                String key=r.zone.toString();
                if(!groups.containsKey(key)) groups.put(key,new ArrayList<>());
                groups.get(key).add(r);
            }
        zones = new ArrayList<>();
        for (List<Range> group : groups.values()) zones.addAll(merge(group,null));
        Collections.sort(zones,(a,b)->Long.compare(a.start,b.start));
        starts = new long[zones.size()];
        ends = new long[zones.size()];
        for (int i=0;i<zones.size();i++) {
            starts[i]=zones.get(i).start;
            ends[i]=zones.get(i).end;
        }
        Arrays.sort(ends);
        if (!zones.isEmpty()) {
            List<Range> full=new ArrayList<>();
            for(Range row:rows) if(row.zone==null) full.add(row);
            rows=full;
        }
        List<Range> masks = merge(rows, false);
        List<Range> jumps = merge(rows, true);
        skips = bounds(jumps);
        times = bounds(merge(rows, null));
        entries = new ArrayList<>(masks);
        entries.addAll(jumps);
        entries.addAll(zones);
        Collections.sort(entries,(a,b)->Long.compare(a.start,b.start));
    }

    private static List<Range> merge(List<Range> rows, Boolean action) {
        List<Range> result = new ArrayList<>();
        for (Range r : rows) {
            if (action != null && action != r.skip) continue;
            int last = result.size()-1;
            if (last < 0 || result.get(last).end < r.start) result.add(r);
            else {
                Range previous = result.get(last);
                result.set(last, new Range(previous.start, Math.max(previous.end,r.end), r.skip, r.zone));
            }
        }
        return result;
    }

    private static long[] bounds(List<Range> rows) {
        long[] out = new long[rows.size()*2];
        int i=0;
        for (Range row : rows) {
            out[i++]=row.start;
            out[i++]=row.end;
        }
        return out;
    }

    static boolean valid(String id) { return id != null && ID.matcher(id).matches(); }
    int size() { return entries.size(); }
    Range range(int index) { return entries.get(index); }

    private static long millis(String value) {
        String[] parts = value.replace(',', '.').split("\\.");
        String[] digits = parts[0].split(":");
        if (digits.length == 3 && !digits[1].matches("[0-5]\\d")) throw new IllegalArgumentException();
        long s = 0;
        for (String digit : digits) s = s * 60 + Long.parseLong(digit);
        return s * 1000 + (parts.length == 1 ? 0 : Integer.parseInt((parts[1]+"000").substring(0,3)));
    }

    static String clock(long ms) {
        long seconds = ms / 1000;
        String minutes = String.format(Locale.ROOT,"%02d:%02d",seconds / 60 % 60,seconds % 60);
        if (seconds >= 3600) minutes = String.format(Locale.ROOT,"%02d:",seconds/3600) + minutes;
        return ms % 1000 == 0 ? minutes : minutes + String.format(Locale.ROOT,".%03d",ms%1000);
    }

    static Segments parse(String input) { return parse(input,false); }

    static Segments parse(String input, boolean defaultSkip) {
        List<Range> lines = rows(input,defaultSkip);
        return lines.isEmpty() ? EMPTY : new Segments(lines);
    }

    // Before merging, preserve input order for per-line editing.
    static List<Range> rows(String input, boolean defaultSkip) {
        if (input.length() > 200000) throw new IllegalArgumentException("MAX");
        // Some TV IMEs flatten line breaks. Split only between two numeric times.
        input = input.replace('\u2028','\n').replace('\u2029','\n').replace('\u00a0',' ')
                .replace('\u202f',' ').replace('\u2212','-').replaceAll("(?<=[0-9MmSs)])[ \\t]+(?=[0-9])","\n");
        List<Range> rows = new ArrayList<>();
        int line = 0;
        for (String raw : input.replace("\r\n","\n").replace('\r','\n').replace("\uFEFF","").split("\n")) {
            ++line;
            if (raw.trim().isEmpty()) continue;
            Matcher match = ROW.matcher(raw.trim());
            try {
                if (!match.matches()) throw new IllegalArgumentException();
                long start = millis(match.group(1)), end = millis(match.group(2));
                if (start >= end) throw new IllegalArgumentException();
                String mode = match.group(3);
                Zone z = match.group(4)==null ? null : new Zone(Integer.parseInt(match.group(4)),
                        Integer.parseInt(match.group(5)),Integer.parseInt(match.group(6)),Integer.parseInt(match.group(7)));
                rows.add(new Range(start,end,mode == null ? defaultSkip : "S".equalsIgnoreCase(mode),z));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(String.valueOf(line));
            }
        }
        return rows;
    }

    static String format(List<Range> rows, boolean explicit) {
        StringBuilder text = new StringBuilder();
        for (Range row : rows) {
            if (text.length() != 0) text.append('\n');
            text.append(row.label());
            if (row.zone != null) text.append(' ').append(row.zone);
            else if (row.skip) text.append(" S");
            else if (explicit) text.append(" M");
        }
        return text.toString();
    }

    @Override public String toString() { return format(entries,skips.length != 0 || !zones.isEmpty()); }

    private static int firstEndingAfter(long[] pairs, long now) {
        int lo=0, hi=pairs.length/2;
        while (lo<hi) {
            int mid=(lo+hi)>>>1;
            if (pairs[mid*2+1] <= now) lo=mid+1; else hi=mid;
        }
        return lo*2;
    }

    // No safety margin on jumps: never cut audio outside a requested range.
    long skipTarget(long now) {
        int i=firstEndingAfter(skips,now);
        return i<skips.length && skips[i]<=now ? skips[i+1] : -1;
    }

    long untilSkip(long now) {
        int i=firstEndingAfter(skips,now);
        return i<skips.length ? (skips[i]>now ? skips[i] : skips[i+1])-now : Long.MAX_VALUE;
    }

    long distance(long now, int margin) {
        int i=firstEndingAfter(times,now-margin);
        if (i == times.length) return Long.MAX_VALUE;
        long remaining = times[i] - margin - now;
        return remaining <= 0 ? now - times[i+1] - margin : remaining;
    }

    private static int after(long[] a,long value) {
        int lo=0, hi=a.length;
        while (lo<hi) {
            int mid=(lo+hi)>>>1;
            if (a[mid]<=value) lo=mid+1; else hi=mid;
        }
        return lo;
    }

    // Only rebuild the visible set when a boundary changes, including on backward seeks.
    static final class Window {
        private Segments source;
        private int started, finished;
        Zone[] visible = NONE;
        long delay;
        void update(Segments list,long now,int margin,long lead) {
            int a=after(list.starts,now+margin+lead);
            int b=after(list.ends,now-margin);
            delay=Math.min(a==list.starts.length ? Long.MAX_VALUE : list.starts[a]-margin-lead-now,
                    b==list.ends.length ? Long.MAX_VALUE : list.ends[b]+margin-now);
            if (source==list && a==started && b==finished) return;
            started=a;
            finished=b;
            source=list;
            visible=NONE;
            if (a==b) return;
            Zone[] active=new Zone[a-b];
            int n=0;
            for (int i=0;i<a;i++) {
                Range r=list.zones.get(i);
                if (r.end>now-margin) active[n++]=r.zone;
            }
            visible=active;
        }
    }
    static final Zone[] NONE = new Zone[0];
    boolean hasZone(long now,int margin) { return after(starts,now+margin)>after(ends,now-margin); }

}
