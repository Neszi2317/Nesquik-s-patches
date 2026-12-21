package fr.nesquik.hidden;

import com.x.models.*;
import com.x.models.timelines.items.k1;

/** Stock 12.43 ABI; the patch rewrites these narrow bridges on newer layouts. */
final class Model {
    static Class<?> postClass() { return k1.class; }
    static Object id(Object value) { return value instanceof k1 ? ((k1)value).getId() : null; }
    static Object result(Object value) { return value instanceof k1 ? ((k1)value).a : null; }
    static Object canonical(Object value) {
        if (value instanceof s1) return ((s1)value).b;
        return value instanceof q8 ? ((q8)value).a : null;
    }
    static Object quote(Object value) {
        if (value instanceof s1) return ((s1)value).c;
        return value instanceof q8 ? ((q8)value).b : null;
    }
    static Object repost(Object value) { return value instanceof s1 ? ((s1)value).d : null; }
    static Object canonicalId(Object value) { return value instanceof v0 ? ((v0)value).a : null; }
    static Object quotedId(Object value) { return value instanceof v0 ? ((v0)value).B : null; }
}
