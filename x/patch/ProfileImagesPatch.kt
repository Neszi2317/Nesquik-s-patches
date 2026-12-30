package app.crimera.patches.newx.misc.profileimages
import com.nesquik.patches.x.pikoScreen
import app.crimera.bytecode.*
import app.crimera.bytecode.Target
import app.crimera.patches.common.requireExactlyOne
import app.crimera.patches.common.semantic.fieldForFlattenedFormatterLabel
import app.crimera.patches.newx.models.requireSingle
import app.crimera.patches.newx.utils.unsupportedOnMount
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.*
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.*
import com.android.tools.smali.dexlib2.iface.instruction.*
import com.android.tools.smali.dexlib2.iface.reference.*
import com.android.tools.smali.dexlib2.immutable.*

private const val O="Ljava/lang/Object;"
private const val S="Ljava/lang/String;"
private const val R="Lapp/morphe/extension/newx/profileimages/ProfileImages;"
private const val COMPOSER="Landroidx/compose/runtime/Composer;"
private fun Method.code()=implementation?.instructions?.toList().orEmpty()
private fun Method.refs()=code().mapNotNull{it.getReference<MethodReference>()}
private fun stat(m:Method)=AccessFlags.STATIC.isSet(m.accessFlags)
private fun newMethod(name:String,params:List<String>,ret:String,locals:Int=10):MutableMethod=MutableMethod(ImmutableMethod(R,name,params.map{ImmutableMethodParameter(it,emptySet(),null)},ret,AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,emptySet(),emptySet(),ImmutableMethodImplementation(locals+params.sumOf{if(it=="J"||it=="D")2 else 1},emptyList(),emptyList(),emptyList())))
@Suppress("unused")
val profileImagesPatch=bytecodePatch(name="NewX: Hide Profile Pictures & Banners",description="Local black avatars and profile banners, pre-draw guards for Glide/Coil. Device validation required.",default=false){
 unsupportedOnMount(false)
 compatibleWith(Compatibility(packageName="com.twitter.android",name="NewX",apkFileType=ApkFileType.APKM,targets=listOf(AppTarget(version="12.43.0-prod.01"),AppTarget(version="12.53.0-prod.01"), AppTarget(version="12.54.3-prod.01"))))
 extendWith("extensions/profile-images.mpe")
 pikoScreen("newx.content.profile_images", "piko_newx_profile_images", 420, "Lapp/morphe/extension/newx/profileimages/ProfileImagesFragment;")
 execute { install() }
}
context(c:BytecodePatchContext)
private fun install(){
 val all=mutableListOf<ClassDef>();c.classDefForEach{all.add(it)}
 fun mutable(m:Method)=requireExactlyOne("ProfileImages mutable $m",c.mutableClassDefBy(m.definingClass).methods.filter{it.toString()==m.toString()})
 fun formatter(prefix:String,scope:String)=Fingerprint(definingClass=scope,name="toString",returnType=S,parameters=emptyList(),filters=listOf(string(prefix))).requireSingle("ProfileImages $prefix").originalMethod
 fun field(m:Method,label:String)=m.fieldForFlattenedFormatterLabel(label){c.classDefByOrNull(it)}
 fun cls(t:String)=c.classDefByOrNull(t)?:throw PatchException("ProfileImages missing $t")
 val requestFmt=formatter("ImageRequest(context=","Lcoil3/request/")
 val data=field(requestFmt,", data=")
 // 12.53 migrated the remaining Glide UI to Coil and split the cache key label.
 val coilOnly=requestFmt.code().any{it.getReference<StringReference>()?.string==", memoryCacheKey="} &&
              all.none{it.type.startsWith("Lcom/bumptech/glide/")}
 val memKey=field(requestFmt, if(coilOnly) ", memoryCacheKey=" else ", listener=null, memoryCacheKey=")
 val diskKey=field(requestFmt,", diskCacheKey=")
 val placeholder=field(requestFmt,", placeholderMemoryCacheKey=")
 val coilCtor=requireExactlyOne("ProfileImages Coil request constructor",cls(requestFmt.definingClass).methods.filter{it.name=="<init>"&&it.code().count{i->i.getReference<FieldReference>()?.toString()==data.toString()&&i.opcode==Opcode.IPUT_OBJECT}==1})
 // The source register of a late iput is NOT necessarily the original parameter.
 // R8 reuses v1 for high parameters after saving Context; modifying v1 at entry
 // would make Android reject the constructor (VerifyError). Hook only immediately
 // before each proven field store, with the original receiver and value registers.
 val ctorCode=coilCtor.code()
 val init=ctorCode.firstOrNull()?.getReference<MethodReference>()
 if(init?.toString()!="Ljava/lang/Object;-><init>()V")throw PatchException("Unexpected Coil constructor prologue")
 val receiver=coilCtor.implementation!!.registerCount-coilCtor.parameterTypes.sumOf{if(it=="J"||it=="D")2 else 1}-1
 fun store(f:FieldReference):Pair<Int,TwoRegisterInstruction>{
  val site=requireExactlyOne("ProfileImages constructor field store $f",ctorCode.withIndex().filter{it.value.opcode==Opcode.IPUT_OBJECT&&it.value.getReference<FieldReference>()?.toString()==f.toString()})
  val i=site.value as TwoRegisterInstruction
  if(i.registerB!=receiver||i.registerA==receiver||i.registerA>15||i.registerB>15)throw PatchException("Unexpected constructor flow $f")
  return site.index to i
 }
 val dataStore=store(data); val keyStores=listOf(store(memKey),store(diskKey)); val placeholderStore=store(placeholder)
 if((keyStores+placeholderStore).any{it.first<=dataStore.first})throw PatchException("Coil data must be stored before cache/placeholder fields")
 // Read already initialized data inside tiny, typed static helpers belonging to the
 // request class. No constructor parameter is borrowed as scratch space.
 val coilOwner=coilCtor.definingClass
 fun transform(name:String,type:String,operation:String,cast:Boolean):MutableMethod {
  val target=c.mutableClassDefBy(coilOwner)
  if(target.methods.any{it.name==name})throw PatchException("Duplicate Coil helper $name")
  val helper=MutableMethod(ImmutableMethod(coilOwner,name,listOf(ImmutableMethodParameter(coilOwner,emptySet(),null),ImmutableMethodParameter(type,emptySet(),null)),type,AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,emptySet(),emptySet(),ImmutableMethodImplementation(4,emptyList(),emptyList(),emptyList())))
  helper.insertHook(0,relocateBranchTargets=false){
   val self=helper.p0Register; val incoming=self+1
   iget(0,self,data); invokeStatic(methodReference(operation),incoming,0)
   moveResult(0,if(cast)O else type); if(cast)checkCast(0,type); returnObject(0)
  }
  target.methods.add(helper);return helper
 }
 val keyHelper=transform("nesquikProfileCacheKey",S,"$R->cacheKey($S$O)$S",false)
 val placeholderHelper=transform("nesquikProfilePlaceholder",placeholder.type,"$R->clearPlaceholder($O$O)$O",true)
 val ctor=mutable(coilCtor)
 // Descending insertion keeps the original store indices stable. All invoke operands
 // fit in four bits (the source and receiver of iput-object), and only the field's
 // own source register is rewritten; no move from high arguments at entry.
 val sites=(keyStores.map{Triple(it.first,it.second,keyHelper)}+Triple(placeholderStore.first,placeholderStore.second,placeholderHelper)).sortedByDescending{it.first}
 for((index,ins,helper) in sites)ctor.insertHook(index,relocateBranchTargets=false){
  invokeStatic(methodReference(helper.toString()),ins.registerB,ins.registerA);moveResult(ins.registerA,helper.returnType)
 }
 ctor.insertHook(dataStore.first,relocateBranchTargets=false){
  invokeStatic(methodReference("$R->substitute($O)$O"),dataStore.second.registerA);moveResult(dataStore.second.registerA,O)
 }
 val inputFmt=formatter("Input(imageLoader=","Lcoil3/compose/")
 val inputRequest=field(inputFmt,", request=")
 if(inputRequest.type!=requestFmt.definingClass)throw PatchException("Coil request contract mismatch")
 val coilPainter=requireExactlyOne("ProfileImages Coil painter",all.filter{it.type.startsWith("Lcoil3/compose/")&&it.superclass?.startsWith("Landroidx/compose/ui/graphics/painter/")==true&&it.fields.any{f->f.type==inputFmt.definingClass}})
 val inputField=requireExactlyOne("ProfileImages Coil painter input",coilPainter.fields.filter{it.type==inputFmt.definingClass})
 fun drawMethod(painter:ClassDef)=requireExactlyOne("ProfileImages ${painter.type} onDraw",painter.methods.filter{it.returnType=="V"&&it.parameterTypes.size==1&&it.parameterTypes[0].startsWith("Landroidx/compose/ui/graphics/drawscope/")})
 val coilDraw=drawMethod(coilPainter)
 val glideLoad=if(coilOnly)null else requireExactlyOne("ProfileImages Glide model loader",all.filter{it.type.startsWith("Lcom/bumptech/glide/")}.flatMap{it.methods}.filter{m->m.parameterTypes==listOf(O)&&m.returnType==m.definingClass&&m.code().any{it.opcode==Opcode.IPUT_OBJECT&&it.getReference<FieldReference>()?.type==O}&&m.refs().any{it.toString()==m.toString()}})
 val glidePainter=glideLoad?.let{load->
  requireExactlyOne("ProfileImages Glide painter",all.filter{cl->cl.type.startsWith("Lcom/x/ui/common/glide/")&&cl.fields.any{it.type==load.definingClass}&&cl.superclass==coilPainter.superclass})
 }
 val glideDraw=glidePainter?.let(::drawMethod)
 val scopeDraw=glideDraw?:coilDraw
 val scope=scopeDraw.parameterTypes[0].toString()
 if(coilDraw.parameterTypes!=listOf(scope))throw PatchException("ProfileImages Coil draw scope mismatch")
 val getSize=requireExactlyOne("ProfileImages draw size",scopeDraw.refs().filter{it.definingClass==scope&&it.parameterTypes.isEmpty()&&it.returnType=="J"}.distinctBy{it.toString()})
 val scopeSize=requireExactlyOne("ProfileImages size default method",cls(scope).methods.filter{it.toString()==getSize.toString()})
 val getContext=requireExactlyOne("ProfileImages draw context",scopeSize.refs().filter{it.definingClass==scope&&it.parameterTypes.isEmpty()&&it.returnType.startsWith("L")})
 val nativeCanvas=requireExactlyOne("ProfileImages Android Canvas implementation",all.filter{cl->cl.type.startsWith("Landroidx/compose/ui/graphics/")&&cl.fields.any{it.type=="Landroid/graphics/Canvas;"}&&cl.methods.any{m->m.refs().any{it.definingClass=="Landroid/graphics/Canvas;"&&it.name=="drawRect"}}})
 val nativeField=requireExactlyOne("ProfileImages native canvas field",nativeCanvas.fields.filter{it.type=="Landroid/graphics/Canvas;"})
 val canvasInterface=requireExactlyOne("ProfileImages Canvas interface",nativeCanvas.interfaces)
 val getCanvas=requireExactlyOne("ProfileImages context canvas getter",cls(getContext.returnType).methods.filter{it.parameterTypes.isEmpty()&&it.returnType==canvasInterface})
 val runtime=c.mutableClassDefBy(R)
 val imageFmt=formatter("MediaContentImage(mediaId=","Lcom/x/models/")
 val imageUrl=field(imageFmt,", imageUrl=")
 val modelUrl=newMethod("modelUrl",listOf(O),S)
 modelUrl.insertHook(0,relocateBranchTargets=false){val p=modelUrl.p0Register;instanceOf(0,p,imageFmt.definingClass);ifEqz(0,Target.Local("other"));checkCast(p,imageFmt.definingClass);iget(0,p,imageUrl);returnObject(0);label("other");constInt(0,0);returnObject(0)}
 runtime.methods.removeAll{it.name=="modelUrl"};runtime.methods.add(modelUrl)
 val guard=newMethod("guard",listOf(O,O),"Z")
 guard.insertHook(0,relocateBranchTargets=false){val p=guard.p0Register
  invokeStatic(methodReference("$R->neutralKind($O)I"),p);moveResult(4,"I");ifEqz(4,Target.Local("normal"))
  move(0,p+1,O);checkCast(0,scope);invokeInterface(methodReference(getSize.toString()),0);moveResult(2,"J")
  invokeInterface(methodReference(getContext.toString()),0);moveResult(0,O);invokeVirtual(methodReference(getCanvas.toString()),0);moveResult(0,O)
  instanceOf(1,0,nativeCanvas.type);ifEqz(1,Target.Local("hidden"));checkCast(0,nativeCanvas.type);iget(1,0,nativeField)
  invokeStatic(methodReference("$R->draw(Landroid/graphics/Canvas;JI)V"),1,2,3,4)
  label("hidden");constInt(0,1);returnValue(0);label("normal");constInt(0,0);returnValue(0)
 }
 runtime.methods.removeAll{it.name=="guard"};runtime.methods.add(guard)
 // The original Glide hooks remain restricted to the legacy loader and painter.
 if(glideLoad!=null&&glidePainter!=null&&glideDraw!=null){
  val modelField=requireExactlyOne("ProfileImages Glide model assignment",glideLoad.code().filter{it.opcode==Opcode.IPUT_OBJECT&&it.getReference<FieldReference>()?.type==O}).getReference<FieldReference>()!!
  val gl=mutable(glideLoad);gl.insertHook(0,relocateBranchTargets=false){invokeStatic(methodReference("$R->substitute($O)$O"),gl.p0Register+1);moveResult(gl.p0Register+1,O)}
  val glideRequest=requireExactlyOne("ProfileImages painter request field",glidePainter.fields.filter{it.type==glideLoad.definingClass})
  val gd=mutable(glideDraw);if(gd.p0Register<1)throw PatchException("No draw scratch register")
  gd.insertHook(0,relocateBranchTargets=false){iget(0,gd.p0Register,glideRequest);iget(0,0,modelField);invokeStatic(methodReference("$R->guard($O$O)Z"),0,gd.p0Register+1);moveResult(0,"Z");ifEqz(0,Target.Local("original"));returnVoid();label("original")}
  println("ProfileImages: Glide load=$glideLoad; model=$modelField; painter=$glideDraw")
 }
 val cd=mutable(coilDraw)
 if(cd.p0Register<1)throw PatchException("No Coil draw scratch register")
 cd.insertHook(0,relocateBranchTargets=false){iget(0,cd.p0Register,inputField);ifEqz(0,Target.Local("original"));iget(0,0,inputRequest);iget(0,0,data);invokeStatic(methodReference("$R->guard($O$O)Z"),0,cd.p0Register+1);moveResult(0,"Z");ifEqz(0,Target.Local("original"));returnVoid();label("original")}
 // The current avatar renderer delegates to a dedicated String-to-Coil request builder.
 // Keep the older avatar hook in exactly the original Compose boundary.
 val commonUserMethods=all.filter{(it.type.startsWith("Lcom/x/ui/common/user/")||it.type.startsWith("Lcom/x/ui/common/ports/"))}.flatMap{it.methods}
 val avatar=mutable(if(coilOnly)requireExactlyOne("ProfileImages avatar Coil request builder",commonUserMethods.filter{m->
  stat(m)&&m.parameterTypes==listOf("Z","Landroid/content/Context;","Z","I",S)&&
  m.returnType==requestFmt.definingClass&&m.refs().any{it.definingClass.startsWith("Lcoil3/request/")&&it.returnType==requestFmt.definingClass}&&
  all.asSequence().flatMap{it.methods.asSequence()}.any{r->r.parameterTypes.contains(COMPOSER)&&r.refs().count{it.toString()==m.toString()}==2&&r.refs().any{it.returnType==coilPainter.type}}
 })else requireExactlyOne("ProfileImages common avatar renderer",commonUserMethods.filter{m->
  stat(m)&&m.returnType=="V"&&m.parameterTypes.firstOrNull()==S&&m.parameterTypes.contains(COMPOSER)&&m.parameterTypes.any{it.startsWith("Landroidx/compose/foundation/shape/")}&&m.refs().any{it.returnType==glidePainter!!.type}
 }))
 val avatarUrlRegister=avatar.p0Register+if(coilOnly)4 else 0
 avatar.insertHook(0,relocateBranchTargets=false){invokeStatic(methodReference("$R->avatarUrl($S)$S"),avatarUrlRegister);moveResult(avatarUrlRegister,S)}
 // Profile banner reads are changed ONLY in Compose UI, never in user storage/serializers.
 val profile=formatter("ProfileUser(id=","Lcom/x/models/")
 val banner=field(profile,", profileBackgroundPhotoUrl=")
 val bannerUi=if(coilOnly)emptyList() else all.filter{it.type.startsWith("Lcom/x/profile/")}.flatMap{it.methods}.filter{m->
  m.parameterTypes.contains(COMPOSER)&&m.code().any{i->i.opcode==Opcode.IGET_OBJECT&&i.getReference<FieldReference>()?.toString()==banner.toString()}
 }
 if(!coilOnly&&bannerUi.size!=4)throw PatchException("ProfileImages unexpected profile banner renderers: $bannerUi")
 fun transformReads(method:Method,f:FieldReference,bridge:String){val m=mutable(method);val indices=m.implementation!!.instructions.withIndex().filter{it.value.opcode==Opcode.IGET_OBJECT&&it.value.getReference<FieldReference>()?.toString()==f.toString()}.map{it.index}
  for(i in indices.sortedDescending()){val r=(m.implementation!!.instructions[i] as OneRegisterInstruction).registerA;m.insertHook(i+1,relocateBranchTargets=false){invokeStatic(methodReference("$R->$bridge($S)$S"),r);moveResult(r,S)}}
 }
 if(coilOnly){
  // The new profile Compose path selects both theme URLs behind UI-only accessors.
  val bannerDark=field(profile,", profileBackgroundPhotoDarkUrl=")
  fun getter(f:FieldReference)=requireExactlyOne("ProfileImages getter for $f",cls(profile.definingClass).methods.filter{m->
   m.parameterTypes.isEmpty()&&m.returnType==S&&m.code().size==2&&
   m.code().first().opcode==Opcode.IGET_OBJECT&&m.code().first().getReference<FieldReference>()?.toString()==f.toString()&&m.code().last().opcode==Opcode.RETURN_OBJECT
  })
  val names=setOf(getter(banner).name,getter(bannerDark).name)
  val bannerResolver=mutable(requireExactlyOne("ProfileImages themed banner URL resolver",commonUserMethods.filter{m->
   stat(m)&&m.returnType==S&&m.parameterTypes.size==2&&m.parameterTypes[1]==COMPOSER&&
   m.parameterTypes[0] in cls(profile.definingClass).interfaces&&
   m.refs().filter{it.definingClass==m.parameterTypes[0]&&it.parameterTypes.isEmpty()&&it.returnType==S}.map{it.name}.toSet()==names&&
   m.code().any{it.opcode==Opcode.SGET_OBJECT&&it.getReference<FieldReference>()?.name=="Banner"}
  }))
  val ret=requireExactlyOne("ProfileImages themed banner resolver return",bannerResolver.code().indices.filter{bannerResolver.code()[it].opcode==Opcode.RETURN_OBJECT})
  val r=(bannerResolver.code()[ret] as OneRegisterInstruction).registerA
  bannerResolver.insertHook(ret,relocateBranchTargets=true){invokeStatic(methodReference("$R->bannerUrl($S)$S"),r);moveResult(r,S)}
  println("ProfileImages: themed banner resolver=$bannerResolver")
 }else for(m in bannerUi)transformReads(m,banner,"bannerUrl")
 // The dedicated profile viewer strips the avatar size suffix and creates MediaContentImage.
 val viewer=requireExactlyOne("ProfileImages dedicated profile viewer",all.filter{it.type.startsWith("Lcom/x/profile/header/")}.flatMap{it.methods}.filter{m->
  (if(coilOnly)m.parameterTypes.size==2&&m.parameterTypes.first()==S else m.parameterTypes==listOf(S))&&m.returnType=="V"&&
  m.code().any{it.getReference<StringReference>()?.string=="_normal."}&&m.refs().any{it.name=="<init>"&&it.definingClass==imageFmt.definingClass}
 })
 val viewerCalls=all.flatMap{it.methods}.filter{m->m.refs().any{it.toString()==viewer.toString()}}
 if(viewerCalls.size!=2||viewerCalls.any{it.definingClass!=viewer.definingClass})throw PatchException("Unexpected profile viewer callers: $viewerCalls")
 val vm=mutable(viewer);if(vm.p0Register<1)throw PatchException("No viewer scratch")
 if(coilOnly){
  // The URL now comes from a click event, not a direct field read. X carries the
  // explicit Avatar/Banner enum in its new viewer metadata, so don't guess by URL.
  val meta=cls(viewer.parameterTypes[1].toString())
  val type=requireExactlyOne("ProfileImages viewer kind field",meta.fields.filter{f->!AccessFlags.STATIC.isSet(f.accessFlags)&&AccessFlags.PUBLIC.isSet(f.accessFlags)&&c.classDefByOrNull(f.type)?.superclass=="Ljava/lang/Enum;"})
  val kind=cls(type.type)
  fun kindRef(name:String)=requireExactlyOne("ProfileImages viewer $name constant",kind.fields.filter{it.name==name&&it.type==kind.type&&AccessFlags.STATIC.isSet(it.accessFlags)})
  val av=kindRef("Avatar")
  val bn=kindRef("Banner")
  requireExactlyOne("ProfileImages avatar viewer caller",viewerCalls.filter{m->m.code().any{it.opcode==Opcode.SGET_OBJECT&&it.getReference<FieldReference>()?.toString()==av.toString()}})
  requireExactlyOne("ProfileImages banner viewer caller",viewerCalls.filter{m->m.code().any{it.opcode==Opcode.SGET_OBJECT&&it.getReference<FieldReference>()?.toString()==bn.toString()}})
  if(vm.p0Register<2)throw PatchException("No viewer kind scratch")
  vm.insertHook(0,relocateBranchTargets=false){
   move(0,vm.p0Register+2,O);ifEqz(0,Target.Local("normal"));iget(0,0,type)
   sget(1,av);ifNe(0,1,Target.Local("not_avatar"))
   constInt(1,1);invokeStatic(methodReference("$R->enabled(Z)Z"),1);moveResult(0,"Z");ifEqz(0,Target.Local("normal"));returnVoid()
   label("not_avatar");sget(1,bn);ifNe(0,1,Target.Local("normal"))
   constInt(1,0);invokeStatic(methodReference("$R->enabled(Z)Z"),1);moveResult(0,"Z");ifEqz(0,Target.Local("normal"));returnVoid()
   label("normal")
  }
 }else{
  val photo=field(profile,", profileImageUrl=")
  val avatarClick=requireExactlyOne("ProfileImages avatar viewer source",viewerCalls.filter{m->m.code().any{it.opcode==Opcode.IGET_OBJECT&&it.getReference<FieldReference>()?.toString()==photo.toString()}})
  val bannerClick=requireExactlyOne("ProfileImages banner viewer source",viewerCalls.filter{m->m.code().any{it.opcode==Opcode.IGET_OBJECT&&it.getReference<FieldReference>()?.toString()==banner.toString()}})
  transformReads(avatarClick,photo,"avatarViewerUrl");transformReads(bannerClick,banner,"bannerViewerUrl")
  vm.insertHook(0,relocateBranchTargets=false){invokeStatic(methodReference("$R->blockViewer($S)Z"),vm.p0Register+1);moveResult(0,"Z");ifEqz(0,Target.Local("normal"));returnVoid();label("normal")}
 }
 println("ProfileImages: ${if(coilOnly)1 else bannerUi.size} banner renderers, 2 viewer arguments, dedicated viewer gate=$viewer; media URL=$imageUrl")
 println("ProfileImages: Coil ctor=$coilCtor; input=$inputField; painter=$cd")
 println("ProfileImages: avatar=$avatar; canvas=$getCanvas / $nativeField")
}
