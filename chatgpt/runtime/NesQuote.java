import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.functions.Function1;

/** One selection handler per rendered message. No global selection or conversation state. */
public final class NesQuote implements Function1<Object,Object> {
    static final String ID = "neszi_add_to_chat";
    public final List<Object> actions;
    private final Function1<Object,Object> original, sink;

    NesQuote(List<?> existing, Object item, Function1<Object,Object> original, Function1<Object,Object> sink) {
        this.original = original;
        this.sink = sink;
        actions = new ArrayList<>(existing.size() + 1);
        actions.add(item);
        actions.addAll(existing);
    }

    @SuppressWarnings("unchecked")
    public static NesQuote bind(Object composer, List<?> existing, Function1<Object,Object> original) {
        // Always read the same Compose dependencies, including on recomposition.
        Object handler = readSink(composer, null, null);
        Object item = menuItem(composer, ID, null);
        if (!(handler instanceof Function1) || existing == null || original == null || item == null) return null;
        return new NesQuote(existing, item, original, (Function1<Object,Object>) handler);
    }

    @Override public Object invoke(Object event) {
        if (event == null || !ID.equals(actionId(event))) return original.invoke(event);
        String text = selectedText(event);
        if (text == null || text.trim().isEmpty()) return null;
        return sink.invoke(quote(text, null));
    }

    // Bound by the patcher to verified APK symbols. Extra parameters supply scratch DEX registers.
    private static Object readSink(Object composer, Object a, Object b) { return null; }
    private static Object menuItem(Object composer, String id, Object scratch) { return null; }
    private static String actionId(Object event) { return null; }
    private static String selectedText(Object event) { return null; }
    private static Object quote(String text, Object scratch) { return null; }
}
