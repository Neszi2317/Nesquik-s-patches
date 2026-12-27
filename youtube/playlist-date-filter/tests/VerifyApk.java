import com.android.apksig.ApkVerifier;
import com.android.tools.smali.dexlib2.AccessFlags;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class VerifyApk {
    private static final String OFFICIAL = "Lapp/morphe/extension/youtube/patches/PlaylistSearchPatch;";
    private static final String DIALOG = "Lfr/nesquik/playlistdate/PlaylistDateDialog;";
    private static final String DATED = "Lapp/morphe/extension/youtube/patches/utils/requests/DatedPlaylistSearch";
    private static final String PICKER = "Lfr/nesquik/playlistdate/TakeoutPicker;";
    private static final String STORE = "Lfr/nesquik/playlistdate/WatchLaterDates;";
    private static final String CUSTOM_DIALOG = "Lapp/morphe/extension/shared/ui/CustomDialog;";
    private static final String THEME_UTILS = "Lapp/morphe/extension/shared/theme/ThemeUtils;";
    private static final String ALIGNMENT = "Landroid/text/Layout$Alignment;";
    private static final String ROUND_RECT = "Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;[FLandroid/graphics/Path$Direction;)V";

    public static void main(String[] args) throws Exception {
        File apk = new File(args[0]);
        String version = args.length > 1 ? args[1] : "21.30.216";
        String completion = switch (version) {
            case "21.30.216" -> "Lalcm;->n(Laksp;Ljava/lang/Object;)V";
            case "21.47.483" -> "Lalyr;->n(Lalos;Ljava/lang/Object;)V";
            case "21.49.124", "21.49.128" -> "Lamrx;->o(Lamhr;Ljava/lang/Object;)V";
            case "21.50.522", "21.50.523", "21.50.524" -> "Lanic;->o(Lamxo;Ljava/lang/Object;)V";
            case "21.51.370" -> "Lanms;->o(Lancl;Ljava/lang/Object;)V";
            default -> throw new IllegalArgumentException("Unsupported test APK version " + version);
        };
        var signature = new ApkVerifier.Builder(apk).build().verify();
        if (!signature.isVerified()) throw new AssertionError(signature.getErrors());

        var container = DexFileFactory.loadDexContainer(apk, Opcodes.forApi(35));
        Map<String, ClassDef> classes = new HashMap<>();
        for (String entry : container.getDexEntryNames()) {
            for (ClassDef cls : container.getEntry(entry).getDexFile().getClasses()) {
                if (classes.put(cls.getType(), cls) != null) {
                    throw new AssertionError("Duplicate class " + cls.getType());
                }
            }
        }
        int menuHooks = 0;
        int dialogHooks = 0;
        int visibleSearchActions = 0;
        int nativeConfirmations = 0;
        int morpheConfirmations = 0;
        int morpheBodies = 0;
        int takeoutStores = 0;
        int linkedReferences = 0;
        for (ClassDef cls : classes.values()) {
            boolean module = cls.getType().startsWith("Lfr/nesquik/playlistdate/")
                    || cls.getType().startsWith(DATED);
            for (Method method : cls.getMethods()) {
                if (method.getImplementation() == null) continue;
                for (var instruction : method.getImplementation().getInstructions()) {
                    if (!(instruction instanceof ReferenceInstruction op)) continue;
                    if (op.getReference() instanceof MethodReference ref) {
                        if (cls.getType().equals(PICKER)) {
                            if (ref.getDefiningClass().startsWith("Lapp/morphe/extension/")
                                    && !ref.getDefiningClass().equals("Lapp/morphe/extension/shared/Utils;")
                                    && !ref.getDefiningClass().equals("Lapp/morphe/extension/shared/Logger;")
                                    && !ref.getDefiningClass().equals("Lapp/morphe/extension/shared/innertube/utils/AuthUtils;")) {
                                throw new AssertionError("Unexpected Morphe dependency in Takeout picker " + ref);
                            }
                            if (ref.getDefiningClass().equals(STORE) && ref.getName().equals("importDates")) {
                                takeoutStores++;
                            }
                        }
                        if (ref.getDefiningClass().equals(OFFICIAL) && ref.getName().equals("addSearchMenuItem")) {
                            menuHooks++;
                        }
                        if (ref.getDefiningClass().equals(DIALOG) && ref.getName().equals("keepSearchInActionBar")) {
                            if (!cls.getType().equals(OFFICIAL) || !method.getName().equals("addSearchMenuItem")) {
                                throw new AssertionError("Unexpected action visibility caller " + method);
                            }
                            visibleSearchActions++;
                        }
                        if (module && ref.getDefiningClass().equals(CUSTOM_DIALOG)
                                && (ref.getName().equals("create") || ref.getName().equals("createButton"))) {
                            throw new AssertionError("Obsolete Morphe dialog API " + ref);
                        }
                        if (ref.getDefiningClass().equals(DIALOG) && ref.getName().equals("show")) {
                            if (!cls.getType().equals(OFFICIAL) || !method.getName().equals("showSearchDialog")) {
                                throw new AssertionError("Unexpected custom dialog caller " + method);
                            }
                            dialogHooks++;
                        }
                        if (ref.getDefiningClass().equals("Lfr/nesquik/playlistdate/WatchLaterEvents;")) {
                            switch (ref.getName()) {
                                case "nativeResponse" -> {
                                    if (!method.toString().equals(completion)) {
                                        throw new AssertionError("Unexpected native playlist confirmation caller " + method);
                                    }
                                    nativeConfirmations++;
                                }
                                case "morpheResponse" -> morpheConfirmations++;
                                case "morpheAddBody" -> morpheBodies++;
                            }
                        }
                        if (module && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")) {
                            verifyMethod(classes, ref);
                            linkedReferences++;
                        }
                    } else if (module && op.getReference() instanceof FieldReference ref
                            && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")) {
                        verifyField(classes, ref);
                        linkedReferences++;
                    }
                }
            }
        }
        if (menuHooks != 1 || dialogHooks != 1 || linkedReferences == 0) {
            throw new AssertionError("Menu hooks " + menuHooks + ", custom dialog hooks " + dialogHooks
                    + ", official runtime references " + linkedReferences);
        }
        boolean compactMenuFix = !version.equals("21.30.216");
        if (visibleSearchActions != (compactMenuFix ? 1 : 0)) {
            throw new AssertionError("Unexpected number of pinned playlist actions: " + visibleSearchActions);
        }
        boolean separateSave = classes.containsKey(
                "Lapp/morphe/extension/youtube/patches/utils/requests/SaveToWatchLaterRequest;");
        if (nativeConfirmations != 1 || morpheConfirmations != (separateSave ? 3 : 1)
                || morpheBodies != (separateSave ? 2 : 1)) {
            throw new AssertionError("Watch later hooks: " + nativeConfirmations + " / " + morpheConfirmations + " / " + morpheBodies);
        }
        if (takeoutStores != 1) throw new AssertionError("Unexpected Takeout store paths: " + takeoutStores);
        if (compactMenuFix) {
            verifyCompactMenu(classes);
            if (!List.of("21.50.522", "21.50.523", "21.50.524", "21.51.370").contains(version) && !List.of(args).contains("--playlist-only")) {
                verifyRoundedCaptions(classes, version.equals("21.47.483") ? "Latdz;" : "Laucd;");
            }
        }
        System.out.println("Watch later: one native completion hook and " + morpheBodies + " Morphe request path(s).");
        System.out.println("Takeout picker writes to the local store without invoking the playlist client.");
        System.out.println("APK signature valid. One playlist toolbar hook and one dialog redirection.");
        System.out.println(linkedReferences + " official runtime references resolved. No duplicate Dex classes.");
    }

    private static void verifyCompactMenu(Map<String, ClassDef> classes) {
        var menu = methodInstructions(classes.get(OFFICIAL), "addSearchMenuItem");
        int anchor = findReference(menu, OFFICIAL + "->MENU_SEARCH_ID:I");
        int duplicate = findReference(menu, OFFICIAL + "->MENU_ITEM_ID:I");
        int order = findReference(menu, DIALOG + "->getSearchAnchorOrder(Landroid/view/MenuItem;)I");
        String pageMenu = "Lapp/morphe/extension/youtube/patches/utils/PlaylistPageMenuItem;";
        int delegatedDuplicate = findReference(menu, pageMenu + "->isAdded(Landroid/view/Menu;)Z");
        boolean directDuplicate = duplicate > anchor && order > duplicate
                && references(menu.get(duplicate + 1), "Landroid/view/Menu;->findItem(I)Landroid/view/MenuItem;");
        boolean delegated = delegatedDuplicate > anchor && order > delegatedDuplicate;
        if (anchor < 0 || !references(menu.get(anchor + 1), "Landroid/view/Menu;->findItem(I)Landroid/view/MenuItem;")
                || menu.get(anchor + 2).getOpcode() != Opcode.MOVE_RESULT_OBJECT
                || menu.get(anchor + 3).getOpcode() != Opcode.NOP
                || !(directDuplicate || delegated)) {
            throw new AssertionError("Compact menu must accept a missing native search item and keep the duplicate check");
        }
        String setVisible = "Landroid/view/MenuItem;->setVisible(Z)Landroid/view/MenuItem;";
        if (delegated) {
            var owner = classes.get(pageMenu);
            var duplicateCheck = methodInstructions(owner, "isAdded");
            var scope = methodInstructions(owner, "getPlaylistId");
            var update = methodInstructions(owner, "update");
            var setBrowse = methodInstructions(classes.get(OFFICIAL), "setBrowseId");
            boolean visibilityCallback = false;
            for (Method method : classes.get(OFFICIAL).getMethods()) {
                var implementation = method.getImplementation();
                if (implementation == null) continue;
                for (Instruction instruction : implementation.getInstructions()) {
                    if (references(instruction, setVisible)) visibilityCallback = true;
                }
            }
            if (findReference(duplicateCheck, "Landroid/view/Menu;->findItem(I)Landroid/view/MenuItem;") < 0
                    || findReference(scope, "Ljava/lang/String;->startsWith(Ljava/lang/String;)Z") < 0
                    || findReference(update, pageMenu + "->getPlaylistId()Ljava/lang/String;") < 0
                    || findReference(setBrowse, pageMenu + "->setBrowseId(Ljava/lang/String;)V") < 0
                    || !visibilityCallback) {
                throw new AssertionError("Delegated menu must retain duplicate detection and playlist-only visibility");
            }
        } else {
            var visibility = methodInstructions(classes.get(OFFICIAL), "updateMenuItem");
            if (findReference(visibility, OFFICIAL + "->isPlaylistBrowseId(Ljava/lang/String;)Z") < 0
                    || findReference(visibility, setVisible) < 0) {
                throw new AssertionError("Search button must remain scoped to playlists");
            }
        }
        System.out.println("Compact menu: search action does not require the global search icon.");
    }

    private static void verifyRoundedCaptions(Map<String, ClassDef> classes, String captionView) {
        var layout = methodInstructions(classes.get(captionView), "onLayout");
        int roundRect = findReference(layout, ROUND_RECT);
        var flag = layout.get(53);
        if (!(flag instanceof NarrowLiteralInstruction literal && flag instanceof OneRegisterInstruction register)
                || flag.getOpcode() != Opcode.CONST_4 || literal.getNarrowLiteral() != 1
                || layout.get(54).getOpcode() != Opcode.IF_EQZ
                || ((OneRegisterInstruction) layout.get(54)).getRegisterA() != register.getRegisterA()
                || roundRect <= 54) {
            throw new AssertionError("Rounded subtitle background branch is inactive");
        }
        var window = classes.get("Lcom/google/android/libraries/youtube/player/subtitles/ui/SubtitleWindowView;");
        var measure = methodInstructions(window, "onMeasure");
        if (findReference(measure, window.getType() + "->patch_measureNativeCaption(II)V") >= 0) {
            measure = methodInstructions(window, "patch_measureNativeCaption");
        }
        int centered = 0;
        for (int index = 1; index < measure.size(); index++) {
            if (measure.get(index).getOpcode() != Opcode.IPUT_OBJECT
                    || !(measure.get(index) instanceof ReferenceInstruction write)
                    || !write.getReference().toString().equals(captionView + "->a:" + ALIGNMENT)) continue;
            if (!(measure.get(index - 1) instanceof ReferenceInstruction read)
                    || !read.getReference().toString().equals(ALIGNMENT + "->ALIGN_CENTER:" + ALIGNMENT)
                    || measure.get(index - 1).getOpcode() != Opcode.SGET_OBJECT) {
                throw new AssertionError("Missing centered subtitle alignment at " + index);
            }
            centered++;
        }
        if (centered != 2) throw new AssertionError("Expected two centered subtitle assignments, found " + centered);
        System.out.println("Rounded subtitles: native path enabled and both alignments centered.");
    }

    private static int findReference(List<Instruction> instructions, String descriptor) {
        for (int index = 0; index < instructions.size(); index++) {
            if (references(instructions.get(index), descriptor)) return index;
        }
        return -1;
    }

    private static boolean references(Instruction instruction, String descriptor) {
        return instruction instanceof ReferenceInstruction ref && ref.getReference().toString().equals(descriptor);
    }

    private static List<Instruction> methodInstructions(ClassDef cls, String name) {
        for (Method method : cls.getMethods()) {
            if (!method.getName().equals(name)) continue;
            var instructions = new ArrayList<Instruction>();
            method.getImplementation().getInstructions().forEach(instructions::add);
            return instructions;
        }
        throw new AssertionError("Missing caption method " + name);
    }

    private static void verifyMethod(Map<String, ClassDef> classes, MethodReference ref) {
        boolean publicUiMethod = ref.getDefiningClass().equals(CUSTOM_DIALOG)
                || ref.getDefiningClass().equals(THEME_UTILS);
        for (ClassDef cls = classes.get(ref.getDefiningClass()); cls != null; cls = classes.get(cls.getSuperclass())) {
            if ("Ljava/lang/Enum;".equals(cls.getSuperclass())
                    && ref.getName().equals("ordinal") && ref.getReturnType().equals("I")
                    && ref.getParameterTypes().isEmpty()) return;
            for (var method : cls.getMethods()) {
                if (method.getName().equals(ref.getName())
                        && method.getReturnType().equals(ref.getReturnType())
                        && method.getParameterTypes().equals(ref.getParameterTypes())) {
                    if (publicUiMethod && !AccessFlags.PUBLIC.isSet(method.getAccessFlags())) {
                        throw new AssertionError("Inaccessible Morphe UI method " + ref);
                    }
                    return;
                }
            }
        }
        throw new AssertionError("Missing method " + ref);
    }

    private static void verifyField(Map<String, ClassDef> classes, FieldReference ref) {
        for (ClassDef cls = classes.get(ref.getDefiningClass()); cls != null; cls = classes.get(cls.getSuperclass())) {
            for (var field : cls.getFields()) {
                if (field.getName().equals(ref.getName()) && field.getType().equals(ref.getType())) return;
            }
        }
        throw new AssertionError("Missing field " + ref);
    }
}
