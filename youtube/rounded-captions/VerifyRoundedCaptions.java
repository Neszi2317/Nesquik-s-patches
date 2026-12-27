import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

class VerifyRoundedCaptions {
    static final String WINDOW = "Lcom/google/android/libraries/youtube/player/subtitles/ui/SubtitleWindowView;";
    static final String ALIGN = "Landroid/text/Layout$Alignment;";
    static final String ROUNDED_LINE = "Lapp/morphe/extension/youtube/patches/captions/NativeCaptionFormatting;->roundedLine(Landroid/view/View;Z)Z";
    static final String BOUNDS = "Landroid/graphics/RectF;->set(FFFF)V";
    static final String ROUND_RECT = "Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;[FLandroid/graphics/Path$Direction;)V";

    public static void main(String[] args) throws Exception {
        String caption = switch (args[1]) {
            case "21.50.522", "21.50.523", "21.50.524" -> "Lauva;";
            case "21.51.370" -> "Lauzy;";
            case "21.49.128" -> "Laucd;";
            default -> throw new IllegalArgumentException("Unexpected test version: " + args[1]);
        };
        var dex = DexFileFactory.loadDexContainer(new File(args[0]), Opcodes.forApi(35));
        int rounded = 0, centered = 0, nativeMeasureBodies = 0;
        for (String entry : dex.getDexEntryNames()) {
            for (var c : dex.getEntry(entry).getDexFile().getClasses()) {
                if (!List.of(caption, WINDOW).contains(c.getType())) continue;
                for (var m : c.getMethods()) {
                    if (m.getImplementation() == null) continue;
                    var ins = new ArrayList<Instruction>();
                    m.getImplementation().getInstructions().forEach(ins::add);
                    if (c.getType().equals(caption) && m.getName().equals("onLayout")) {
                        int paths = 0;
                        boolean assigned = false;
                        for (int i = 2; i < ins.size(); i++) {
                            var flag = ins.get(i - 1);
                            var branch = ins.get(i);
                            if (branch.getOpcode() == Opcode.IF_EQZ && flag.getOpcode() == Opcode.CONST_4
                                    && ((NarrowLiteralInstruction) flag).getNarrowLiteral() == 1
                                    && ((OneRegisterInstruction) flag).getRegisterA() == ((OneRegisterInstruction) branch).getRegisterA()
                                    && (ref(ins.get(i - 2)).equals(ROUNDED_LINE)
                                    || ref(ins.get(i - 2)).equals(BOUNDS))) {
                                assigned = true;
                            }
                            if (assigned && ref(branch).equals(ROUND_RECT)) paths++;
                        }
                        if (paths == 1) rounded++;
                        else throw new AssertionError("Native rounded path not enabled");
                    }
                    if (c.getType().equals(WINDOW) && List.of("onMeasure", "patch_measureNativeCaption").contains(m.getName())) {
                        int writes = 0;
                        for (int i = 2; i < ins.size(); i++) {
                            var current = ins.get(i);
                            if (current.getOpcode() != Opcode.IPUT_OBJECT || !ref(current).equals(caption + "->a:" + ALIGN)) continue;
                            var value = ins.get(i - 1);
                            if (value.getOpcode() != Opcode.SGET_OBJECT
                                    || !ref(value).equals(ALIGN + "->ALIGN_CENTER:" + ALIGN)
                                    || ((OneRegisterInstruction) value).getRegisterA() != ((TwoRegisterInstruction) current).getRegisterA()) {
                                throw new AssertionError("Alignment is not centered");
                            }
                            writes++;
                        }
                        if (writes != 0) nativeMeasureBodies++;
                        centered += writes;
                    }
                }
            }
        }
        if (rounded != 1 || centered != 2 || nativeMeasureBodies != 1) {
            throw new AssertionError("Unexpected hook counts: " + rounded + "/" + centered + "/" + nativeMeasureBodies);
        }
        System.out.println(args[1] + ": verified rounded background and two centered alignments.");
    }

    static String ref(Instruction i) {
        return i instanceof ReferenceInstruction r ? r.getReference().toString() : "";
    }
}
