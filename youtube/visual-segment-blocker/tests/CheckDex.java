import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.util.*;

class CheckDex {
    public static void main(String[] args) throws Exception {
        File apk = new File(args[0]);
        if (args.length==1 && !new ApkVerifier.Builder(apk).build().verify().isVerified())
            throw new AssertionError("Invalid signature");
        var dex = DexFileFactory.loadDexContainer(apk,Opcodes.forApi(35));
        Map<String,ClassDef> classes = new HashMap<>();
        for (String file : dex.getDexEntryNames())
            for (ClassDef c : dex.getEntry(file).getDexFile().getClasses())
                if (classes.put(c.getType(),c)!=null) throw new AssertionError(c);
        String vs="Lfr/nesquik/visual/", mp="Lapp/morphe/extension/";
        Set<String> methods = new HashSet<>(), links = new TreeSet<>();
        Map<String,Integer> hooks = new TreeMap<>();
        for (var c : classes.values()) if (c.getType().startsWith(mp)||c.getType().startsWith(vs))
            for(var m : c.getMethods()) methods.add(m.toString());
        for (var c : classes.values()) {
            boolean ours=c.getType().startsWith(vs);
            for (var m : c.getMethods()) {
                var body=m.getImplementation();
                if (body==null) continue;
                for (var ins : body.getInstructions()) {
                    if (!(ins instanceof ReferenceInstruction ref) || !(ref.getReference() instanceof MethodReference call)) continue;
                    String owner=call.getDefiningClass(),name=call.getName();
                    if (ours && owner.startsWith(mp) || !ours && owner.startsWith(vs)) links.add(call.toString());
                    if (ours && name.equals("seekTo") && !(c.getType().equals(vs+"Blocker;") &&
                        call.toString().equals(mp+"youtube/patches/VideoInformation;->seekTo(J)Z")))
                        throw new AssertionError(call);
                    if (ours && (name.startsWith("patch_seek") || name.matches("pause|setPlaybackSpeed|setVolume")))
                        throw new AssertionError(call);
                    if (!ours && (owner.startsWith(vs) || owner.startsWith(mp) && !c.getType().startsWith(mp) &&
                        name.matches("initializeInlinePlayback|disableBigBoardUpdate|isGestureDisabled|setFineScrubbingPreviewBitmap|videoTimeChanged|videoIdChanged|extractFlyoutIdFromMap|extractFlyoutIdFromObject|setBottomSheetFlyout|setPopupWindowFlyout")))
                        hooks.merge(name,1,Integer::sum);
                }
            }
        }
        System.out.println(hooks);
        System.out.println(links.size()+" extension links");
        if (!links.contains(mp+"youtube/patches/VideoInformation;->seekTo(J)Z")) throw new AssertionError(links);
        links.removeAll(methods);
        if (!links.isEmpty()) throw new AssertionError(links);
        for(String name : "register attach seek menu card settings loading inline preview newCard refreshSoon guardPreview videoTimeChanged videoIdChanged extractFlyoutIdFromMap extractFlyoutIdFromObject setBottomSheetFlyout setPopupWindowFlyout disableBigBoardUpdate isGestureDisabled setFineScrubbingPreviewBitmap".split(" "))
            if (!hooks.containsKey(name)) throw new AssertionError(name);
        if (hooks.get("card")!=2 || hooks.get("guardPreview")!=2) throw new AssertionError(hooks);
        System.out.println("OK");
    }
}
