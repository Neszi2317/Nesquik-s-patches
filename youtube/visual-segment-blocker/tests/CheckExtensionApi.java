import com.android.tools.smali.dexlib2.*;import com.android.tools.smali.dexlib2.iface.*;import com.android.tools.smali.dexlib2.iface.instruction.*;import com.android.tools.smali.dexlib2.iface.reference.*;import java.io.*;import java.util.*;
class CheckExtensionApi{
 static final String P="Lapp/morphe/extension/youtube/", F=P+"patches/utils/FlyoutUtils;";
 static final String[] HOOKS={
 F+"->addFlyoutButton(Ljava/lang/Object;Landroid/graphics/drawable/Drawable;Ljava/lang/String;Landroid/view/View$OnClickListener;I)I",
 F+"->addVideoFlyoutButtons(Ljava/lang/Object;I)I",F+"->extractFlyoutIdFromObject(Ljava/lang/Object;)V",
 F+"->extractFlyoutIdFromMap(Ljava/util/Map;)V",F+"->setFlyoutVideoId(Ljava/lang/String;)V",
 P+"settings/preference/YouTubePreferenceFragment;->initialize()V",P+"addon/AddOnManager;->registerAddOns()V",
 P+"patches/VideoInformation;->getLoadedVideoId()Ljava/lang/String;",P+"patches/VideoInformation;->localPlaybackTime()J",
 P+"patches/VideoInformation;->getVideoLength()J",P+"patches/VideoInformation;->isLiveStream()Z",
 P+"patches/VideoInformation;->seekTo(J)Z",P+"patches/VideoInformation;->updatePlaybackSpeedValue(F)Z",
 P+"patches/VideoInformation;->setVideoId(Ljava/lang/String;)V",
 P+"patches/SeekbarThumbnailPreviewPatch;->disableBigBoardUpdate()Z",
 P+"patches/DisablePreciseSeekingGesturePatch;->isGestureDisabled()Z",
 P+"patches/SeekbarThumbnailPreviewPatch;->setFineScrubbingPreviewBitmap(Landroid/graphics/Bitmap;)V",
 P+"patches/LoadVideoPatch;->initializeInlinePlayback("+P+"patches/LoadVideoPatch$InlinePlaybackInterface;)V"
 };
 static String ref(Instruction i){return i instanceof ReferenceInstruction r?r.getReference().toString():"";}
 public static void main(String[] args)throws Exception{
 for(String v:args){
 Map<String,ClassDef> classes=new HashMap<>();
 for(String part:List.of("youtube"+v,"shared"+v,"shared-youtube"+v,"runtime"))for(ClassDef c:DexFileFactory.loadDexFile(new File(part+".dex"),Opcodes.forApi(35)).getClasses())classes.put(c.getType(),c);
 Map<String,Method> methods=new HashMap<>();for(ClassDef c:classes.values())for(Method m:c.getMethods())methods.put(m.toString(),m);
 for(String h:HOOKS)if(!methods.containsKey(h)||methods.get(h).getImplementation()==null)throw new AssertionError("Missing hook "+h);
 Method map=methods.get(F+"->extractFlyoutIdFromMap(Ljava/util/Map;)V");
 Method object=methods.get(F+"->extractFlyoutIdFromObject(Ljava/lang/Object;)V");
 String decoder=F+"->extractFlyoutId(Ljava/lang/Object;Landroid/view/View;)V";
 boolean modern=false;for(Instruction i:map.getImplementation().getInstructions())if(ref(i).equals(decoder))modern=true;
 if(modern){boolean direct=false;for(Instruction i:object.getImplementation().getInstructions())if(ref(i).equals(decoder))direct=true;if(!direct)throw new AssertionError("direct decode");}
 for(Method m:List.of(modern?methods.get(decoder):object,methods.get(F+"->setFlyoutVideoId(Ljava/lang/String;)V"))){
 int stores=0, fallback=0;for(Instruction i:m.getImplementation().getInstructions()){
 if(i.getOpcode()==Opcode.SPUT_OBJECT&&ref(i).equals(F+"->flyoutVideoId:Ljava/lang/String;"))stores++;
 if(ref(i).equals(F+"->getLockupVideoId([B)Ljava/lang/String;"))fallback++;
 }
 int expected=modern&&m.getName().equals("extractFlyoutId")?2:1;
 if(stores-fallback!=expected)throw new AssertionError(m+" stores="+stores+" fallback="+fallback);
 }
 Set<String> missing=new TreeSet<>();int count=0;
 for(ClassDef c:DexFileFactory.loadDexFile(new File("runtime.dex"),Opcodes.forApi(35)).getClasses())for(Method m:c.getMethods())if(m.getImplementation()!=null)for(Instruction i:m.getImplementation().getInstructions()){
 if(!(i instanceof ReferenceInstruction r))continue;
 if(r.getReference() instanceof MethodReference ref && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")){
 if(!methods.containsKey(ref.toString()))missing.add(ref.toString());else count++;
 }else if(r.getReference() instanceof FieldReference ref && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")){
 boolean found=false;for(ClassDef cls=classes.get(ref.getDefiningClass());cls!=null;cls=classes.get(cls.getSuperclass())){for(Field ff:cls.getFields())if(ff.getName().equals(ref.getName())&&ff.getType().equals(ref.getType())){found=true;break;}if(found)break;}
 if(!found)missing.add(ref.toString());else count++;
 }}
 System.out.println(v+": "+HOOKS.length+" official extension hooks, "+count+" runtime links; missing "+missing);
 if(!missing.isEmpty())throw new AssertionError(missing);
 }
 }
}
