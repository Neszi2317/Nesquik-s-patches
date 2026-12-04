import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.analysis.ClassPath;
import com.android.tools.smali.dexlib2.analysis.ClassProvider;
import com.android.tools.smali.dexlib2.analysis.DexClassProvider;
import com.android.tools.smali.dexlib2.analysis.MethodAnalyzer;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.immutable.ImmutableDexFile;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.Adler32;
import java.util.zip.ZipFile;

public final class VerifyDex {
    private static final String RUNTIME = "Lfr/nesquik/sbrowser/homepage/";
    private static final String SAMSUNG = "Lcom/sec/android/app/sbrowser/";
    private static final String SBROWSERX = "Ldev/vortexnode/sbrowserx/extension/";

    private final HashMap<String, ClassDef> classes = new HashMap<>();
    private final ArrayList<ClassProvider> providers = new ArrayList<>();
    private final Set<String> visited = new HashSet<>();

    public static void main(String[] args) throws Exception {
        var reader = new VerifyDex();
        reader.verify(new File(args[0]), args[1]);
    }

    private void verify(File apk, String helperDex) throws Exception {
        var opcodes = Opcodes.forDexVersion(39);
        var container = DexFileFactory.loadDexContainer(apk, opcodes);
        try (ZipFile zip = new ZipFile(apk)) {
            for (String entry : container.getDexEntryNames()) {
                if (!entry.matches("classes\\d*.dex")) continue;
                try (var input = zip.getInputStream(zip.getEntry(entry))) {
                    verifyHeader(entry, input.readAllBytes());
                }
                var dex = container.getEntry(entry).getDexFile();
                providers.add(new DexClassProvider(dex));
                for (ClassDef clazz : dex.getClasses()) {
                    require(classes.put(clazz.getType(), clazz) == null, "Duplicate " + clazz.getType());
                }
            }
        }
        var path = new ClassPath(providers);
        var helperClasses = new ArrayList<ClassDef>();
        int checked = 0;
        for (ClassDef clazz : classes.values()) {
            boolean helper = clazz.getType().startsWith(RUNTIME);
            if (helper) helperClasses.add(clazz);
            for (Method method : clazz.getMethods()) {
                if (method.getImplementation() == null) continue;
                boolean found = false;
                for (var instruction : method.getImplementation().getInstructions()) {
                    if (!(instruction instanceof ReferenceInstruction)) continue;
                    var reference = ((ReferenceInstruction) instruction).getReference();
                    if (!(reference instanceof MethodReference)) continue;
                    var target = (MethodReference) reference;
                    if (target.getDefiningClass().startsWith(RUNTIME)) {
                        found = true;
                        visited.add(target.getName());
                    }
                    if ((helper || found) && classes.containsKey(target.getDefiningClass())) {
                        require(resolve(target.getDefiningClass(), target, new HashSet<>()),
                                "Unresolvable " + target + " in " + method);
                    }
                }
                if (helper || found) {
                    var analyzer = new MethodAnalyzer(path, method, null, false);
                    require(analyzer.getAnalysisException() == null,
                            method + ": " + analyzer.getAnalysisException());
                    checked++;
                }
            }
        }
        require(visited.containsAll(Set.of("radioTitle", "updateSettings", "selectQuickAccessPage",
                "formatSummary", "prepareQuickAccess", "forgetQuickAccess", "updateCustomPage",
                "usesSBrowserX", "startupMode")), "Missing runtime calls " + visited);
        var fragment = classes.get(SAMSUNG + "settings/homepage/HomePagePreferenceFragment;");
        var gear = method(fragment, "showHomePageSettings");
        require(refersTo(gear, "QuickAccessPreferenceFragment")
                        && !refersTo(gear, "openStartPageSettingsFromHomepage")
                        && !refersTo(gear, "tryOpenStartPageSettingsFromDialog"),
                "Samsung settings gear must open QuickAccessPreferenceFragment");
        var layout = classes.get(SAMSUNG + "quickaccess/ui/page/QuickAccessPageView;");
        require(refersTo(method(layout, "initializeIfNeeded"), "QuickAccessMainLayoutFactoryImpl")
                        && refersTo(method(layout, "initializeIfNeeded"), "syncOnQuickAccessView"),
                "Samsung's native layout and SBrowserX hook must both remain present");
        require(classes.containsKey(SBROWSERX + "SBrowserXNativeStartPageView;"), "No SBrowserX overlay");
        verifyStartupHooks(classes.get(SBROWSERX + "SBrowserXHooks;"));
        DexPool.writeTo(helperDex, new ImmutableDexFile(opcodes, helperClasses));
        System.out.printf("DEX: %d files, %d unique classes, %d modified or added methods analyzed.%n",
                providers.size(), classes.size(), checked);
    }

    private static void verifyStartupHooks(ClassDef hooks) {
        String context = "(Landroid/content/Context;)";
        String prefs = SBROWSERX + "SBrowserXPrefs;->";
        String homepage = RUNTIME + "Homepage;->";
        int migrationHooks = 0;
        int startupHooks = 0;
        for (Method method : hooks.getMethods()) {
            if (method.getImplementation() == null) continue;
            require(!refersTo(method, prefs + "getStartPageStartupMode" + context),
                    "Unpatched startup-mode lookup: " + method);
            if (refersTo(method, homepage + "startupMode" + context)) startupHooks++;
            if (refersTo(method, prefs + "isStartPageDefaultApplied" + context)) {
                migrationHooks++;
                require(refersTo(method, homepage + "usesSBrowserX" + context),
                        "Homepage migration must honor the selected homepage");
                require(!refersTo(method, prefs + "isStartPageEnabled" + context),
                        "Homepage migration bypasses the selected homepage");
            }
            if (method.getName().equals("shouldHideStockQuickAccessInSearchWindow")) {
                require(refersTo(method, homepage + "usesSBrowserX" + context),
                        "SBrowserX search hiding must honor the selected homepage");
            }
        }
        require(migrationHooks == 1 && startupHooks == 1, "Missing or ambiguous startup hooks");
    }

    private static Method method(ClassDef clazz, String name) {
        for (Method value : clazz.getMethods()) {
            if (value.getName().equals(name)) return value;
        }
        throw new AssertionError("Missing method " + clazz.getType() + "->" + name);
    }

    private static boolean refersTo(Method method, String name) {
        for (var instruction : method.getImplementation().getInstructions()) {
            if (instruction instanceof ReferenceInstruction
                    && ((ReferenceInstruction) instruction).getReference().toString().contains(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean resolve(String type, MethodReference target, Set<String> seen) {
        if (type == null || !seen.add(type)) return false;
        ClassDef clazz = classes.get(type);
        // Remaining inherited methods can be Android framework methods.
        if (clazz == null) return !type.equals("Ljava/lang/Object;");
        for (Method method : clazz.getMethods()) {
            if (method.getName().equals(target.getName())
                    && method.getReturnType().equals(target.getReturnType())
                    && method.getParameterTypes().toString().equals(target.getParameterTypes().toString())) {
                return true;
            }
        }
        for (String iface : clazz.getInterfaces()) {
            if (resolve(iface, target, seen)) return true;
        }
        return resolve(clazz.getSuperclass(), target, seen);
    }

    private static void verifyHeader(String entry, byte[] dex) throws Exception {
        require(dex.length >= 112 && dex[0] == 'd' && dex[1] == 'e' && dex[2] == 'x' && dex[3] == '\n',
                "Invalid DEX magic: " + entry);
        var header = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN);
        require(header.getInt(32) == dex.length, "Invalid DEX file size: " + entry);
        var adler = new Adler32();
        adler.update(dex, 12, dex.length - 12);
        require((int) adler.getValue() == header.getInt(8), "Invalid Adler-32: " + entry);
        var sha = MessageDigest.getInstance("SHA-1");
        sha.update(dex, 32, dex.length - 32);
        require(Arrays.equals(sha.digest(), Arrays.copyOfRange(dex, 12, 32)), "Invalid SHA-1: " + entry);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
