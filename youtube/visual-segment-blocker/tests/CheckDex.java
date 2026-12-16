import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.util.*;

class CheckDex {
    static String ref(Instruction ins) {
        return ins instanceof ReferenceInstruction r ? r.getReference().toString() : "";
    }

    static void markers(Method m, boolean shared) {
        List<Instruction> code = new ArrayList<>();
        m.getImplementation().getInstructions().forEach(code::add);
        int track=-1, draw=-1;
        for (int i=0;i<code.size();++i) {
            String name=ref(code.get(i));
            if (name.contains("Lfr/nesquik/visual/Markers;->recordTrack")) track=i;
            if (name.contains("Lfr/nesquik/visual/Markers;->"+(shared?"drawSharedMarkers":"drawMarkers"))) draw=i;
        }
        if (track<1 || draw<=track || !ref(code.get(track-1)).endsWith("Rect;->set(IIII)V")
                || !ref(code.get(draw+1)).contains("->drawCircle(")) throw new AssertionError(m);
        var bounds=(FiveRegisterInstruction) code.get(track-1);
        var capture=(FiveRegisterInstruction) code.get(track);
        var stripe=(FiveRegisterInstruction) code.get(draw);
        var thumb=(FiveRegisterInstruction) code.get(draw+1);
        if (capture.getRegisterD()!=bounds.getRegisterC() || stripe.getRegisterC()!=thumb.getRegisterC()
                || stripe.getRegisterD()!=thumb.getRegisterE()) throw new AssertionError(m);
        if (shared) {
            if (!ref(code.get(draw-1)).contains("->drawSegmentTimeBars(")) throw new AssertionError(m);
            var sponsor=(FiveRegisterInstruction) code.get(draw-1);
            if (stripe.getRegisterC()!=sponsor.getRegisterC() || stripe.getRegisterD()!=sponsor.getRegisterD())
                throw new AssertionError(m);
        }
    }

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
                    if (!ours && owner.equals(vs+"Markers;") && name.equals("recordTrack"))
                        markers(m,args.length==1);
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
        String fly = mp+"youtube/patches/utils/FlyoutUtils;";
        boolean modern = methods.contains(fly+"->extractFlyoutId(Ljava/lang/Object;Landroid/view/View;)V");
        int expectedCards = modern || methods.contains(fly+"->getLockupVideoId([B)Ljava/lang/String;") ? 3 : 2;
        if (hooks.get("newCard") != (modern ? 2 : 1)) throw new AssertionError(hooks);
        for (var m : classes.get(fly).getMethods()) {
            if (!m.getName().equals("extractFlyoutIdFromObject") &&
                    !(modern && m.getName().equals("extractFlyoutIdFromMap"))) continue;
            var body = m.getImplementation();
            var calls = body.getInstructions().iterator();
            var first = calls.next();
            if (ref(first).equals(mp+"youtube/patches/ask/AskShortsSupport;->clearCardId()V"))
                first = calls.next();
            if (!ref(first).equals(vs+"Editor;->newCard(Ljava/lang/Object;)V") ||
                    !(first instanceof RegisterRangeInstruction range) || range.getRegisterCount()!=1 ||
                    range.getStartRegister()!=body.getRegisterCount()-1)
                throw new AssertionError("Wrong new-card hook in " + m);
        }
        int checked = 0;
        for (var m : classes.get(fly).getMethods()) {
            if (!Set.of(modern ? "extractFlyoutId" : "extractFlyoutIdFromObject", "setFlyoutVideoId").contains(m.getName())) continue;
            var it = m.getImplementation().getInstructions().iterator();
            while (it.hasNext()) {
                var store = it.next();
                if (store.getOpcode()!=Opcode.SPUT_OBJECT || !ref(store).equals(fly+"->flyoutVideoId:Ljava/lang/String;")) continue;
                var capture = it.next();
                // Ask Shorts may capture the same ID before the visual editor.
                if (ref(capture).equals(mp+"youtube/patches/ask/AskShortsSupport;->recordCardId(Ljava/lang/String;)V")) {
                    if (!(capture instanceof RegisterRangeInstruction askRange) ||
                        askRange.getStartRegister()!=((OneRegisterInstruction)store).getRegisterA())
                        throw new AssertionError("Wrong Shorts video ID in " + m);
                    capture = it.next();
                }
                if (!ref(capture).equals(vs+"Editor;->card(Ljava/lang/String;)V") ||
                    !(capture instanceof RegisterRangeInstruction range) ||
                    range.getStartRegister()!=((OneRegisterInstruction)store).getRegisterA())
                    throw new AssertionError("Wrong video ID capture in " + m);
                checked++;
            }
        }
        if (checked!=expectedCards || hooks.get("card")!=expectedCards || hooks.get("guardPreview")!=2) throw new AssertionError(hooks);
        if (hooks.getOrDefault("recordTrack",0)!=1 || hooks.getOrDefault("drawMarkers",0)!=(args.length==1?0:1)
                || hooks.getOrDefault("drawSharedMarkers",0)!=(args.length==1?1:0)) throw new AssertionError(hooks);
        System.out.println("OK");
    }
}
