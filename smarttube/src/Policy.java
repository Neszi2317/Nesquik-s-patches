package fr.nesquik.tv;

/** Only media time determines whether a segment is over. Never time out a paused frame. */
final class Policy {
    private final Segments list;
    private final int margin;

    Policy(Segments list, int margin) {
        this.list = list;
        this.margin = margin;
    }

    boolean active() { return list.size() > 0; }

    boolean hide(long position) {
        return active() && (position < 0 || list.distance(position, margin) < 0);
    }

    long delay(long position, float speed) {
        if (position < 0) return 32;
        long distance = list.distance(position, margin);
        if (distance == Long.MAX_VALUE) return 1000;
        // Sample again at a boundary even when the playback rate has changed.
        return Math.max(8, Math.min(500, (long)(Math.abs(distance) / Math.max(0.1f, speed))));
    }
}
