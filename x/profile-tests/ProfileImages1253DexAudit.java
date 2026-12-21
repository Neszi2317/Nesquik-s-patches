import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Checks the actual rebuilt X 12.53 DEX rather than just the patch's metadata. */
class ProfileImages1253DexAudit {
    private static final String R = "Lapp/morphe/extension/newx/profileimages/ProfileImages;->";
    private static final String REQUEST = "Lcoil3/request/i;";
    private static final String AVATAR_REQUEST = "Lcom/x/ui/common/user/v0;->a(ZLandroid/content/Context;ZILjava/lang/String;)" + REQUEST;
    private static final String BANNER_RESOLVER = "Lcom/x/ui/common/user/e0;->v(Lcom/x/models/yi;Landroidx/compose/runtime/Composer;)Ljava/lang/String;";
    private static final String COIL_DRAW = "Lcoil3/compose/i;->j(Landroidx/compose/ui/graphics/drawscope/d;)V";
    private static final String VIEWER = "Lcom/x/profile/header/j3;->i(Ljava/lang/String;Lcom/x/models/v7;)V";
    private static final String AVATAR = "Lcom/x/models/r7;->Avatar:Lcom/x/models/r7;";
    private static final String BANNER = "Lcom/x/models/r7;->Banner:Lcom/x/models/r7;";

    static void require(boolean expected, String what) {
        if (!expected) throw new AssertionError(what);
    }
    static List<Instruction> code(Method m) {
        require(m != null && m.getImplementation() != null, "Missing method implementation");
        List<Instruction> out = new ArrayList<>();
        m.getImplementation().getInstructions().forEach(out::add);
        return out;
    }
    static String ref(Instruction i) {
        return i instanceof ReferenceInstruction r ? r.getReference().toString() : "";
    }
    static int index(List<Instruction> code, String starts) {
        for (int i = 0; i < code.size(); i++) if (ref(code.get(i)).startsWith(starts)) return i;
        throw new AssertionError("Missing reference " + starts);
    }
    static long count(List<Instruction> code, String starts) {
        return code.stream().filter(i -> ref(i).startsWith(starts)).count();
    }
    static List<String> callSites(Map<String, Method> methods, String descriptor) {
        return methods.values().stream().filter(m -> m.getImplementation() != null)
                .filter(m -> count(code(m), descriptor) > 0).map(Method::toString).toList();
    }

    public static void main(String[] args) throws Exception {
        var dex = DexFileFactory.loadDexContainer(new File(args[0]), Opcodes.getDefault());
        Map<String, Method> methods = new HashMap<>();
        boolean hasGlide = false;
        for (String part : dex.getDexEntryNames()) for (var c : dex.getEntry(part).getDexFile().getClasses()) {
            if (c.getType().startsWith("Lcom/bumptech/glide/")) hasGlide = true;
            for (Method m : c.getMethods()) methods.put(m.toString(), m);
        }
        require(!hasGlide, "Glide unexpectedly included in Coil-only test build");
        var avatar = code(methods.get(AVATAR_REQUEST));
        require(index(avatar, R + "avatarUrl(") < index(avatar, "Lcoil3/request/e;"), "Avatar is substituted before the builder");

        var banner = code(methods.get(BANNER_RESOLVER));
        require(index(banner, "Lcom/x/models/yi;->C(") < index(banner, R + "bannerUrl("), "Light banner precedes local replacement");
        require(index(banner, "Lcom/x/models/yi;->h(") < index(banner, R + "bannerUrl("), "Dark banner precedes local replacement");
        var bannerUsers = callSites(methods, BANNER_RESOLVER);
        require(bannerUsers.size() == 6 && bannerUsers.stream().filter(s -> s.startsWith("Lcom/x/profile/")).count() == 5,
                "Theme selection is shared by five profile surfaces and the main tabs");

        var constructors = methods.values().stream().filter(m -> m.getDefiningClass().equals(REQUEST) && m.getName().equals("<init>"))
                .map(ProfileImages1253DexAudit::code).filter(c -> count(c, R + "substitute(") > 0).toList();
        require(constructors.size() == 1, "Exactly one Coil constructor");
        var constructor = constructors.get(0);
        require(index(constructor, R + "substitute(") < 3, "Substitute before any stored request data");
        require(count(constructor, R + "cacheKey(") == 2, "Both cache keys replaced");
        require(count(constructor, R + "clearPlaceholder(") == 1, "Rendering placeholder suppressed");
        require(index(code(methods.get(COIL_DRAW)), R + "guard(") < 6, "Suppress original Coil draw before first paint");
        var guard = code(methods.get(R + "guard(Ljava/lang/Object;Ljava/lang/Object;)Z"));
        require(index(guard, "Landroidx/compose/ui/graphics/drawscope/d;->b()J") < index(guard, R + "draw("),
                "Coil canvas size is read before the black placeholder is drawn");

        var view = code(methods.get(VIEWER));
        require(index(view, AVATAR) < index(view, R + "enabled(Z)Z"), "Avatar typed gate");
        require(index(view, BANNER) < index(view, "_normal."), "Banner typed gate before viewer URL");
        require(count(view, R + "enabled(Z)Z") == 2, "Separate avatar and banner preferences");
        require(view.subList(0, index(view, "_normal.")).stream().filter(i -> i.getOpcode() == Opcode.RETURN_VOID).count() == 2,
                "Both kinds short-circuit before media viewer allocation");
        var settings = code(methods.get("Lapp/morphe/extension/crimera/settings/SettingsRegistry;->load()V"));
        int setting = index(settings, "newx.content.profile_images");
        require(count(settings.subList(setting, settings.size()), "Lapp/morphe/extension/crimera/settings/SettingsRegistry;->configureCustomScreen") > 0,
                "Profile image settings registered in Piko");
        System.out.println("PASS: Coil-only avatar, six banner surfaces, cache/placeholder/draw, and distinct avatar/banner viewer gates");
    }
}
