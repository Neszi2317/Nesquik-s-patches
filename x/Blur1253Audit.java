import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/** Static integration check after Morphe has rebuilt the exact X 12.53 input. */
public class Blur1253Audit {
    private static final String RUNTIME = "Lapp/morphe/extension/newx/mediablur/BlurRuntime;->";
    private static final Map<String, ClassDef> classes = new HashMap<>();

    private static long calls(String clazz, String method, String token) {
        ClassDef def = classes.get(clazz);
        if (def == null) throw new AssertionError(clazz);
        long total = 0;
        for (Method m : def.getMethods()) {
            if (!m.getName().equals(method) || m.getImplementation() == null) continue;
            for (var ins : m.getImplementation().getInstructions()) {
                if (ins instanceof ReferenceInstruction ref && ref.getReference().toString().contains(token)) total++;
            }
        }
        return total;
    }

    private static void one(String clazz, String method, String call) {
        long found = calls(clazz, method, call);
        if (found != 1) throw new AssertionError(clazz+"->"+method+": "+found+" calls to "+call);
    }

    public static void main(String[] args) throws Exception {
        File apk = new File(args[0]);
        var dex = DexFileFactory.loadDexContainer(apk, Opcodes.getDefault());
        for (String name : dex.getDexEntryNames()) {
            for (ClassDef def : dex.getEntry(name).getDexFile().getClasses()) classes.put(def.getType(), def);
        }
        one("Lcom/x/postdetail/e;", "d", RUNTIME + "scope(");
        one("Lcom/x/postdetailsheet/a;", "b", RUNTIME + "scope(");
        one("Lcom/x/urt/items/post/u;", "d", RUNTIME + "scope(");
        one("Lcom/x/urt/items/post/u;", "pikoBlurOriginal_d", RUNTIME + "button1253(");
        one("Lcom/x/ui/common/media/l2;", "h", RUNTIME + "media(");
        one("Lcom/x/ui/common/media/l2;", "f", RUNTIME + "media(");
        one("Lcom/x/ui/common/media/j3;", "a", RUNTIME + "media(");
        one("Lcom/google/android/gms/internal/mlkit_vision_text_common/vh;", "a", RUNTIME + "surface(");
        String registry = "Lapp/morphe/extension/crimera/settings/SettingsRegistry;";
        one(registry, "load", "piko_newx_media_blur_title");
        try (ZipFile zip = new ZipFile(apk)) {
            for (String state : new String[]{"on", "off"}) {
                var files = zip.stream().filter(e -> e.getName().endsWith("/ic_piko_blur_" + state + ".xml")).count();
                if (files != 1) throw new AssertionError("Blur drawable " + state + ": " + files);
            }
        }
        System.out.println("PASS: button, settings, two resources, detail/sheet/row scopes and three media renderers in the rebuilt APK");
    }
}
