// Exercise the production hook against the unmodified YouTube extensions from official MPPs.
import app.morphe.patcher.patch.PatchException;
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import fr.nesquik.visual.patch.VisualPatchKt;
import java.nio.file.*;
import java.util.zip.ZipFile;

class CheckSettingsHook {
    static final String FRAGMENT =
        "Lapp/morphe/extension/youtube/settings/preference/YouTubePreferenceFragment;";
    static final String SCREEN = FRAGMENT + "->preferenceScreen:Landroid/preference/PreferenceScreen;";
    static final String MAIN = "Lapp/morphe/extension/shared/settings/preference/ToolbarPreferenceFragment;->initializeMainScreen(Landroid/preference/PreferenceScreen;)V";
    static final String HOOK = "Lfr/nesquik/visual/Editor;->settings(Landroid/preference/PreferenceFragment;)V";

    static String ref(Instruction ins) {
        return ins instanceof ReferenceInstruction r ? r.getReference().toString() : "";
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new IllegalArgumentException("Supply official Morphe MPPs");
        for (String filename : args) {
            var temp = Files.createTempFile("settings-hook", ".dex");
            try (var bundle = new ZipFile(filename);
                 var data = bundle.getInputStream(bundle.getEntry("extensions/youtube.mpe"))) {
                Files.copy(data, temp, StandardCopyOption.REPLACE_EXISTING);
                var dex = DexFileFactory.loadDexFile(temp.toFile(), Opcodes.forApi(35));
                var fragment = dex.getClasses().stream().filter(c -> c.getType().equals(FRAGMENT)).findFirst().orElseThrow();
                boolean tested = false;
                for (var method : fragment.getMethods()) {
                    if (!method.toString().equals(FRAGMENT + "->initialize()V")) continue;
                    var changed = new MutableMethod(method);
                    int size = changed.getImplementation().getInstructions().size();
                    VisualPatchKt.installSettingsHook(changed);
                    var instructions = changed.getImplementation().getInstructions();
                    int hook = -1;
                    for (int i = 0; i < instructions.size(); i++) {
                        if (!ref(instructions.get(i)).equals(HOOK)) continue;
                        if (hook >= 0) throw new AssertionError("Duplicate hook");
                        hook = i;
                    }
                    if (instructions.size() != size + 1 || hook < 1 ||
                            !(ref(instructions.get(hook - 1)).equals(SCREEN) || ref(instructions.get(hook + 1)).equals(MAIN)) ||
                            !(instructions.get(hook) instanceof RegisterRangeInstruction range) ||
                            range.getRegisterCount() != 1 ||
                            range.getStartRegister() != changed.getImplementation().getRegisterCount() - 1)
                        throw new AssertionError("Incorrect hook in " + filename);
                    changed.getImplementation().removeInstruction(hook);
                    // Remove both viable anchors; the patch must not silently inject into an unknown layout.
                    for (int i = changed.getImplementation().getInstructions().size()-1; i>=0; i--) {
                        String candidate=ref(changed.getImplementation().getInstructions().get(i));
                        if (candidate.equals(SCREEN) || candidate.equals(MAIN))
                            changed.getImplementation().removeInstruction(i);
                    }
                    try {
                        VisualPatchKt.installSettingsHook(changed);
                        throw new AssertionError("Missing screen store accepted");
                    } catch (Exception expected) {
                        if (!(expected instanceof PatchException) || !expected.getMessage().contains("Settings screen not recognized")) throw expected;
                    }
                    System.out.println(filename + ": settings hook OK, unsupported layout rejected");
                    tested = true;
                    break;
                }
                if (!tested) throw new AssertionError("Missing initialize method in " + filename);
            } finally {
                Files.delete(temp);
            }
        }
    }
}
