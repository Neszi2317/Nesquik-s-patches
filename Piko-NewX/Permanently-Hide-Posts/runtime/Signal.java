package fr.nesquik.hidden;
import androidx.compose.runtime.i;
import androidx.compose.runtime.w1;

/** Compose state linkage used to invalidate the projection, separately from persistent storage. */
final class Signal {
    static Object create(Object value) { return i.s(value); }
    static void read(Object state) { ((w1)state).getValue(); }
    static void write(Object state, Object value) { ((w1)state).setValue(value); }
}
