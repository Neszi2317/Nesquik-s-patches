import com.android.tools.smali.dexlib2.AccessFlags;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import java.util.ArrayList;
import java.util.List;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;

/** Run against the rebuilt X 12.53 APK, not the bundle. Asserts exact native presentation scope. */
public class Anonymous1253DexAudit {
    private static final String N = "Lapp/morphe/extension/newx/anonymous/Names;";
    private static final String W = "Lapp/morphe/extension/newx/anonymous/PresentationUser;";
    private static final String USER = "Lcom/x/models/yi;";
    private static final String NESTED = "Lcom/x/ui/common/e4;->invoke";
    private static final String ROW = "Lcom/x/urt/items/post/u;->";
    private static final String HELPER = "Lcom/x/urt/visibility/g;->c(";
    private static final String ORIGINAL = "Lcom/x/ui/common/user/e0;->f(";

    private static final String[] TARGETS = {
        N + "->renderPostAttribution(", N + "->renderAttribution(", N + "->display(",
        N + "->handle(", N + "->wrap(", ORIGINAL, HELPER
    };

    private static List<Map<String, Integer>> callers(Map<String, ClassDef> classes) {
        List<Map<String, Integer>> result = new ArrayList<>();
        for (String target : TARGETS) result.add(new TreeMap<>());
        for (ClassDef def : classes.values()) for (Method method : def.getMethods()) {
            if (method.getImplementation() == null) continue;
            for (var instruction : method.getImplementation().getInstructions()) {
                if (!(instruction instanceof ReferenceInstruction ref) ||
                    !(ref.getReference() instanceof MethodReference methodRef)) continue;
                String owner = methodRef.getDefiningClass();
                if (!owner.equals(N) && !ORIGINAL.startsWith(owner) && !HELPER.startsWith(owner)) continue;
                String signature = owner + "->" + methodRef.getName() + "(";
                for (int i = 0; i < TARGETS.length; i++) if (signature.equals(TARGETS[i])) {
                    result.get(i).merge(def.getType() + "->" + method.getName(), 1, Integer::sum);
                }
            }
        }
        return result;
    }

    private static void auditBridge(Map<String, ClassDef> classes, String basename,
                                    String nativePrefix, int userWord) {
        for (Method method : classes.get(N).getMethods()) {
            if (!method.getName().equals(basename)) continue;
            var arguments = method.getParameterTypes();
            int words = arguments.stream().mapToInt(t -> t.toString().matches("[JD]") ? 2 : 1).sum();
            int first = method.getImplementation().getRegisterCount() - words;
            List<Instruction> code = new ArrayList<>();
            method.getImplementation().getInstructions().forEach(code::add);
            equal(5, code.size());
            var wrap = (FiveRegisterInstruction) code.get(0);
            equal(Opcode.INVOKE_STATIC, wrap.getOpcode());
            equal(1, wrap.getRegisterCount());
            equal(first + userWord, wrap.getRegisterC());
            equal(Opcode.MOVE_RESULT_OBJECT, code.get(1).getOpcode());
            equal(first + userWord, ((OneRegisterInstruction) code.get(1)).getRegisterA());
            equal(Opcode.CHECK_CAST, code.get(2).getOpcode());
            equal(first + userWord, ((OneRegisterInstruction) code.get(2)).getRegisterA());
            equal(USER, ((ReferenceInstruction) code.get(2)).getReference().toString());
            var nativeCall = (RegisterRangeInstruction) code.get(3);
            var nativeRef = (MethodReference) ((ReferenceInstruction) nativeCall).getReference();
            if (!nativeRef.toString().startsWith(nativePrefix)) throw new AssertionError(nativeRef);
            equal(Opcode.INVOKE_STATIC_RANGE, nativeCall.getOpcode());
            equal(first, nativeCall.getStartRegister());
            equal(words, nativeCall.getRegisterCount());
            equal(arguments, nativeRef.getParameterTypes());
            var nativeClass = classes.get(nativeRef.getDefiningClass());
            equal(true, AccessFlags.PUBLIC.isSet(nativeClass.getAccessFlags()));
            for (Method m : nativeClass.getMethods()) if (m.toString().equals(nativeRef.toString())) {
                equal(true, AccessFlags.PUBLIC.isSet(m.getAccessFlags()));
                return;
            }
            throw new AssertionError("Native method missing " + nativeRef);
        }
        throw new AssertionError("Bridge missing " + basename);
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual))
            throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static void auditSettings(Map<String, ClassDef> classes) {
        String fragment = "Lapp/morphe/extension/newx/anonymous/AnonymousNamesFragment;";
        equal(true, classes.containsKey(fragment));
        var registry = classes.get("Lapp/morphe/extension/crimera/settings/SettingsRegistry;");
        int labels = 0, bindings = 0;
        for (Method method : registry.getMethods()) {
            if (!method.getName().equals("load") || method.getImplementation() == null) continue;
            for (var instruction : method.getImplementation().getInstructions()) {
                if (!(instruction instanceof ReferenceInstruction ref) ||
                    !(ref.getReference() instanceof StringReference s)) continue;
                if (s.getString().equals("piko_newx_anonymous_names_title")) labels++;
                if (s.getString().equals(fragment)) bindings++;
            }
        }
        equal(1, labels);
        equal(1, bindings);
    }

    public static void main(String[] args) throws Exception {
        var classes = new TreeMap<String, ClassDef>();
        var dex = DexFileFactory.loadDexContainer(new File(args[0]), Opcodes.getDefault());
        for (String name : dex.getDexEntryNames())
            for (ClassDef def : dex.getEntry(name).getDexFile().getClasses()) classes.put(def.getType(), def);
        ClassDef wrapper = classes.get(W);
        if (wrapper == null || !wrapper.getInterfaces().contains(USER))
            throw new AssertionError("The bridge wrapper no longer implements the exact X user interface");
        auditSettings(classes);
        var observed = callers(classes);
        auditBridge(classes, "renderPostAttribution", HELPER, 1);
        auditBridge(classes, "renderAttribution", ORIGINAL, 0);
        String row = ROW + (args.length > 1 && args[1].equals("--blur") ? "pikoBlurOriginal_d" : "d");
        equal(Map.of(row, 1, "Lcom/x/ui/common/post/quote/a;->a", 1,
                "Lcom/x/ui/common/post/quote/a;->c", 1, "Lcom/x/urt/immersive/o;->c", 1),
              observed.get(0));
        equal(Map.of(NESTED, 1), observed.get(1));
        equal(Map.of("Lcom/x/ui/common/v4;->o", 1,
                "Lcom/x/urt/items/post/media/n1;->a", 1, "Lcom/x/urt/items/post/c2;->invoke", 1),
              observed.get(2));
        equal(Map.of("Lcom/x/urt/items/post/media/n1;->a", 1, "Lcom/x/urt/items/post/c2;->invoke", 1),
              observed.get(3));
        equal(Map.of(N + "->renderAttribution", 1, N + "->renderPostAttribution", 1),
              observed.get(4));
        // Public-facing shared UI retains the unwrapped native route. Check the
        // account picker as an example and the helper's unmodified call to the renderer.
        var nativeCalls = observed.get(5);
        equal(1, nativeCalls.get("Lcom/x/account/selection/api/j;->a"));
        equal(1, nativeCalls.get("Lcom/x/urt/visibility/g;->c"));
        var helperCalls = observed.get(6);
        equal(1, helperCalls.get("Lcom/x/ui/common/post/a;->invoke"));
        equal(1, helperCalls.get("Lcom/x/cards/impl/grok/e;->e"));
        System.out.println("PASS: verified post row, two quote variants, immersive posts, nested quote, both direct renderers and repost label; shared/native routes preserved.");
    }
}
