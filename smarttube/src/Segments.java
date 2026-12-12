package fr.nesquik.tv;

import java.util.*;
import java.util.regex.*;

/** Immutable sorted pairs of milliseconds, inclusive start and exclusive end. */
final class Segments {
    private static final String CLOCK = "(?:\\d{1,4}:)?\\d{1,4}:[0-5]\\d(?:[.,]\\d{1,3})?";
    private static final Pattern ROW = Pattern.compile("^("+CLOCK+")\\s*(?:-->|-|–|—|→)\\s*("+CLOCK+")$");
    private static final Pattern ID = Pattern.compile("[a-zA-Z0-9_-]{11}");
    private final long[] times;
    static final Segments EMPTY = new Segments(new long[0]);

    private Segments(long[] times) { this.times = times; }
    static boolean valid(String id) { return id != null && ID.matcher(id).matches(); }
    int size() { return times.length / 2; }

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

    static Segments parse(String input) {
        if (input.length() > 200000) throw new IllegalArgumentException("MAX");
        // Some TV IMEs flatten line breaks. Split only between two numeric times.
        input = input.replace('\u2028','\n').replace('\u2029','\n').replace('\u00a0',' ')
                .replace('\u202f',' ').replace('\u2212','-').replaceAll("(?<=[0-9])[ \\t]+(?=[0-9])","\n");
        List<long[]> rows = new ArrayList<>();
        int line = 0;
        for (String raw : input.replace("\r\n","\n").replace('\r','\n').replace("\uFEFF","").split("\n")) {
            ++line;
            if (raw.trim().isEmpty()) continue;
            Matcher match = ROW.matcher(raw.trim());
            try {
                if (!match.matches()) throw new IllegalArgumentException();
                long start = millis(match.group(1)), end = millis(match.group(2));
                if (start >= end) throw new IllegalArgumentException();
                rows.add(new long[]{start,end});
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(String.valueOf(line));
            }
        }
        if (rows.isEmpty()) return EMPTY;
        Collections.sort(rows, (a,b) -> Long.compare(a[0], b[0]));
        long[] out = new long[2 * rows.size()];
        int used = 0;
        for (long[] row : rows) {
            if (used == 0 || row[0] > out[used-1]) out[used++] = row[0];
            else --used;
            out[used] = Math.max(out[used],row[1]);
            used++;
        }
        return new Segments(Arrays.copyOf(out,used));
    }

    @Override public String toString() {
        StringBuilder text = new StringBuilder();
        for (int i=0; i<times.length; i+=2) {
            if (i != 0) text.append('\n');
            text.append(clock(times[i])).append("-").append(clock(times[i+1]));
        }
        return text.toString();
    }

    // Negative time to end while covered, otherwise media milliseconds to the next start.
    // Releasing only on a fresh position sample also handles pauses and buffering.
    long distance(long now, int margin) {
        int lo=0, hi=size();
        while (lo<hi) {
            int mid=(lo+hi)>>>1;
            if (times[mid*2+1]+margin <= now) lo=mid+1; else hi=mid;
        }
        if (lo == size()) return Long.MAX_VALUE;
        long remaining = times[lo*2] - margin - now;
        return remaining <= 0 ? now - times[lo*2+1] - margin : remaining;
    }

}
