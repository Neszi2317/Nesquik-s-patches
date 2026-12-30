package app.crimera.patches.newx.misc.liquidglass
import com.nesquik.patches.x.pikoScreen
import app.crimera.bytecode.*
import app.crimera.patches.common.requireExactlyOne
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
private const val R="Lapp/morphe/extension/newx/liquidglass/Glass;"
private const val COMPOSER="Landroidx/compose/runtime/Composer;"
private fun Method.code()=implementation?.instructions?.toList().orEmpty()
private fun Method.refs()=code().mapNotNull{it.getReference<MethodReference>()}
private fun stat(m:Method)=AccessFlags.STATIC.isSet(m.accessFlags)
private fun newMethod(name:String,params:List<String>,ret:String,locals:Int=10):MutableMethod=MutableMethod(ImmutableMethod(R,name,params.map{ImmutableMethodParameter(it,emptySet(),null)},ret,AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,emptySet(),emptySet(),ImmutableMethodImplementation(locals+params.sumOf{if(it=="J"||it=="D")2 else 1},emptyList(),emptyList(),emptyList())))
private const val MOD="Landroidx/compose/ui/Modifier;"
private const val FN="Lkotlin/jvm/functions/Function1;"
private const val FX="Landroid/graphics/RenderEffect;"
private const val HAZE="Ldev/chrisbanes/haze/glass/"
private const val BAR="Lcom/x/ui/common/glass/"
private const val LIST="Ljava/util/List;"

@Suppress("unused")
val liquidGlassPatch=bytecodePatch(
    name="NewX: Liquid Glass", default=false,
    description="Floating navigation with a clear chromatic press lens (experimental). Requires Piko NewX: Filter posts by keyword."
) {
    unsupportedOnMount(false)
    compatibleWith(Compatibility(packageName="com.twitter.android",name="NewX",
        apkFileType=ApkFileType.APKM,targets=listOf(AppTarget(version="12.53.0-prod.01"), AppTarget(version="12.54.3-prod.01"))))
    extendWith("extensions/liquidglass.mpe")
    pikoScreen("newx.content.liquid_glass","piko_newx_liquid_glass",430,
        "Lapp/morphe/extension/newx/liquidglass/GlassFragment;")
    execute { installGlass() }
}

private fun <T> Iterable<T>.one(label:String)=requireExactlyOne("Liquid Glass: $label",toList())
private fun List<Instruction>.anchor(label:String,test:(Instruction)->Boolean)=indices.filter{test(this[it])}.one(label)
private fun Instruction.str()=getReference<StringReference>()?.string
private fun Instruction.call()=getReference<MethodReference>()
private fun Instruction.reg()=(this as OneRegisterInstruction).registerA
private fun List<Instruction>.result(i:Int):Int {
    if(this[i+1].opcode!=Opcode.MOVE_RESULT)throw PatchException("Liquid Glass: expected result")
    return this[i+1].reg()
}

context(c:BytecodePatchContext)
private fun installGlass(){
    fun cls(t:String)=c.classDefByOrNull(t)?:throw PatchException("Liquid Glass: missing $t")
    fun target(ref:MethodReference)=c.mutableClassDefBy(ref.definingClass).methods.filter{it.toString()==ref.toString()}.one(ref.toString())
    fun find(prefix:String,text:String)=target(Fingerprint(definingClass=prefix,filters=listOf(string(text)))
        .requireSingle("Liquid Glass: $text").originalMethod)
    fun ref(signature:String)=methodReference("$R->$signature")
    fun flag(prefix:String,key:String,hook:String){
        val m=find(prefix,key)
        val ins=m.code()
        val at=ins.anchor(key){it.str()==key}
        val call=(at+1..at+3).filter{
            ins[it].call()?.toString()=="Lcom/x/featureswitches/FeatureSwitchesRepository;->getBoolean(${S}Z)Z"
        }.one("local switch $key")
        val v=ins.result(call)
        m.insertHook(call+2,relocateBranchTargets=false){
            invokeStatic(ref("$hook(Z)Z"),v); moveResult(v,"Z")
        }
    }
    flag("Lcom/x/android/main/","android_x_lite_glass_bottom_nav_enabled","bottom")
    flag("Lcom/x/android/main/","android_x_lite_glass_floating_app_bar_enabled","top")
    flag("Lcom/x/android/main/","android_x_lite_glass_app_bar_band_enabled","top")

    val nav=find(BAR,"GlassBottomBarPress")
    val n=nav.code()
    val ix=n.anchor("selected tab"){it.call()?.toString()=="$LIST->indexOf(${O})I"}
    val list=(n[ix] as FiveRegisterInstruction).registerC
    val selected=n.result(ix)
    val paint=n.anchor("navigation surface"){
        val r=it.call()
        r!=null && r.definingClass.startsWith(BAR) && r.returnType==MOD &&
            r.parameterTypes.take(4)==listOf(MOD,FN,"Z","Z") && COMPOSER in r.parameterTypes
    }
    val factory=target(n[paint].call()!!)
    val stateCtor=n.mapNotNull{it.call()}.filter{
        it.name=="<init>" && it.definingClass.startsWith(BAR) && it.parameterTypes==listOf("I")
    }.one("tab motion constructor")
    val state=stateCtor.definingClass
    val cast=n.anchor("remembered motion"){
        it.opcode==Opcode.CHECK_CAST && it.getReference<TypeReference>()?.type==state
    }
    val ctor=target(stateCtor).code()
    val conversion=ctor.anchor("animated tab index"){it.opcode==Opcode.INT_TO_FLOAT}
    val anim=ctor.drop(conversion).first{it.opcode==Opcode.IPUT_OBJECT}.getReference<FieldReference>()!!
    if(!anim.type.startsWith("Landroidx/compose/animation/core/"))throw PatchException("Liquid Glass: invalid animation")
    val getter=cls(anim.type).methods.filter{!stat(it)&&it.parameterTypes.isEmpty()&&it.returnType==O}.one("animation value")
    check(ix<cast && cast<paint && n[paint+1].opcode==Opcode.MOVE_RESULT_OBJECT)
    val expandedType=nav.parameterTypes[1].toString()
    check(stat(nav) && nav.parameterTypes[0].startsWith(BAR) && expandedType.startsWith("Landroidx/compose/animation/core/"))
    val expandedGetter=cls(expandedType).methods.filter{it.name=="getValue" && !stat(it) &&
        it.parameterTypes.isEmpty() && it.returnType==O}.one("bar expansion")
    // Resolve the spring initialized from 0f, as distinct from the animated tab index.
    val rise=ctor.take(conversion).filter{it.opcode==Opcode.IPUT_OBJECT}
        .mapNotNull{it.getReference<FieldReference>()}.filter{it.type==anim.type}.one("press lift")
    val label=n.anchor("press animation label"){it.str()=="GlassBottomBarPress"}
    val scaleCall=(label+1 until paint).first{i->n[i].call()?.let{
        it.definingClass.startsWith("Landroidx/compose/animation/core/") &&
            S in it.parameterTypes && COMPOSER in it.parameterTypes
    }==true}
    val scaleType=n[scaleCall].call()!!.returnType
    val scaleGetter=cls(scaleType).methods.filter{it.name=="getValue" && !stat(it) &&
        it.parameterTypes.isEmpty() && it.returnType==O}.one("press scale")
    check(cast<label && n[scaleCall+1].opcode==Opcode.MOVE_RESULT_OBJECT)

    // X has already applied RTL, layout padding, clamping and rounding here.
    // Read the tab from its pointer coroutine before LiftInPlace / MoveToTab diverge.
    val gestures=mutableListOf<Method>()
    c.classDefForEach{owner->
        if(owner.type.startsWith(BAR)) owner.methods.filterTo(gestures){m->
            m.name=="invokeSuspend" && m.parameterTypes==listOf(O) &&
                m.code().any{it.getReference<FieldReference>()?.toString()==rise.toString()} &&
                m.refs().any{it.definingClass.startsWith("Landroidx/compose/foundation/gestures/")}
        }
    }
    val gesture=target(gestures.one("navigation gesture"))
    val g=gesture.code()
    val enumCall=g.anchor("press behavior"){it.call()?.toString()=="Ljava/lang/Enum;->ordinal()I"}
    val round=(0 until enumCall).filter{i->
        val r=g[i].call()
        r!=null && r.definingClass.startsWith("Lkotlin/math/") && r.parameterTypes==listOf("F") &&
            r.returnType=="I" && g.getOrNull(i-2)?.call()?.toString()=="Lkotlin/ranges/RangesKt;->coerceIn(FFF)F"
    }.one("pressed slot")
    val down=g.result(round)
    val motionCall=g.drop(enumCall).first{it.call()?.let{r->
        r.definingClass==nav.definingClass && r.parameterTypes.size==4 &&
            r.parameterTypes[1]==anim.type && r.parameterTypes.last()=="F" && r.returnType=="V"
    }==true}
    val spring=(motionCall as FiveRegisterInstruction).registerD
    val read=g.anchor("lift spring read"){it.getReference<FieldReference>()?.toString()==rise.toString()}
    val pointer=(read+1 until round).last{i->g[i].opcode==Opcode.CHECK_CAST &&
        g[i].getReference<TypeReference>()?.type?.startsWith("Landroidx/compose/ui/input/pointer/")==true}
    check(g[read].reg()==spring && spring!=down && g.subList(pointer,round+2).none{
        it.opcode.setsRegister() && (it as? OneRegisterInstruction)?.registerA==spring
    })
    gesture.insertHook(round+2,relocateBranchTargets=false){invokeStatic(ref("finger(${O}I)V"),spring,down)}
    val expandedRegister=nav.p0Register+1
    nav.insertHook(paint+2,relocateBranchTargets=false){invokeStatic(ref("leave()V"))}
    nav.insertHook(paint,relocateBranchTargets=false){
        invokeStatic(ref("track($O)V"),expandedRegister)
        invokeStatic(ref("enter()V"))
    }
    nav.insertHook(scaleCall+2,relocateBranchTargets=false){
        invokeStatic(ref("pressure($O)V"),n[scaleCall+1].reg())
    }
    nav.insertHook(cast+1,relocateBranchTargets=false){invokeStatic(ref("bind($O)V"),n[cast].reg())}
    nav.insertHook(ix+2,relocateBranchTargets=false){invokeStatic(ref("selection(${LIST}I)V"),list,selected)}

    val a=factory.code()
    val haze=a.anchor("Haze glass modifier"){
        val r=it.call()
        r!=null && r.definingClass.startsWith(HAZE) && r.returnType==MOD && r.parameterTypes.firstOrNull()==MOD
    }
    val modifier=(a[haze] as FiveRegisterInstruction).registerC
    val legacy=a.anchor("style"){it.call()?.name=="legacyStyle"}
    val light=(a[legacy] as FiveRegisterInstruction).registerD
    // Reject changed register lifetimes between X's style choice and the Haze call.
    check(legacy<haze && a.subList(legacy+1,haze).none {
        it.opcode.setsRegister() && (it as? OneRegisterInstruction)?.registerA==light
    })
    val lean=a.indices.filter{i->
        val r=a[i].call()
        r!=null && r.definingClass.startsWith("Lcom/x/compose/core/") &&
            r.parameterTypes.map(CharSequence::toString) in listOf(listOf(COMPOSER,"I"),listOf(COMPOSER)) && r.returnType=="Z" &&
            a.getOrNull(i+2)?.opcode==Opcode.IF_EQZ && a[i+2].reg()==a.result(i) &&
            (a[i+2] as OffsetInstruction).codeOffset.let { distance->
                var remaining=distance
                val skipped=a.drop(i+2).takeWhile{instruction->
                    val include=remaining>0
                    remaining-=instruction.codeUnits
                    include
                }
                skipped.any{it.call()?.name=="leanQuarterRes"} &&
                    skipped.any{it.call()?.name=="leanFallbackStyleBlock"}
            }
    }.one("lean style branch")
    val leanReg=a.result(lean)
    factory.insertHook(haze,relocateBranchTargets=false){
        invokeStatic(ref("attach(${O}Z)$O"),modifier,light); moveResult(modifier,O); checkCast(modifier,MOD)
    }
    factory.insertHook(lean+2,relocateBranchTargets=false){
        invokeStatic(ref("lean(Z)Z"),leanReg); moveResult(leanReg,"Z")
    }

    // Find drawWithContent by its node calling the user's lambda exactly once without an
    // unconditional second drawContent. drawBehind and drawWithCache have different bodies.
    val candidates=mutableListOf<Method>()
    c.classDefForEach { owner->
        if(owner.type.startsWith("Landroidx/compose/ui/node/")) {
            owner.methods.filterTo(candidates){m->
                m.returnType=="V" && m.parameterTypes.isEmpty() && !stat(m) &&
                    m.code().any{it.str()?.contains("ContentDrawScope#drawContent()")==true}
            }
        }
    }
    val draw=candidates.one("Compose drawContent")
    val drawFns=cls(factory.refs().first{it.definingClass.startsWith("Landroidx/compose/ui/draw/")}.definingClass)
    fun Method.created()=code().filter{it.opcode==Opcode.NEW_INSTANCE}.mapNotNull{it.getReference<TypeReference>()?.type}
    val decorate=drawFns.methods.filter{m->
        stat(m) && m.returnType==MOD && m.parameterTypes==listOf(MOD,FN) &&
        m.created().any{element->cls(element).methods.any{creator->creator.created().any{node->
            cls(node).methods.any{d->d.parameterTypes==listOf(draw.definingClass) &&
                d.refs().map{it.definingClass}==listOf(FN) && d.returnType=="V"}
        }}}
    }.one("drawWithContent")
    val pass=find(HAZE,"HazeGlass.optical")
    val p=pass.code()
    val optical=p.anchor("optical layer"){i->
        val r=i.call()
        r!=null && r.definingClass==pass.definingClass && r.parameterTypes.size==4 && r.parameterTypes.last()==FX
    }
    val inputs=p[optical] as FiveRegisterInstruction
    val params=p[optical].call()!!.parameterTypes[2].toString()
    val coords=find(HAZE,"GlassCoordinates(sampleSize=")
    val fields=coords.code().filter{it.opcode==Opcode.IGET_WIDE || it.opcode==Opcode.IGET}.map{it.getReference<FieldReference>()!!}
    check(fields.map{it.type}==listOf("J","J","J","F") && fields.all{it.definingClass==coords.definingClass})
    val geom=cls(params).fields.filter{it.type==coords.definingClass}.one("sample geometry")
    val trace=p.anchor("optical trace"){it.str()=="HazeGlass.optical"}
    val jumps=(0 until trace).filter{i->
        p[i].opcode==Opcode.IF_NEZ && (p[i] as OffsetInstruction).codeOffset==p.subList(i,trace).sumOf{it.codeUnits}
    }
    check(jumps.size==2 && jumps[0]+1==jumps[1] && trace<optical)
    val dirty=p[jumps.last()].reg()
    pass.insertHook(optical,relocateBranchTargets=false){
        invokeStatic(ref("optical($O$FX)$FX"),inputs.registerF,inputs.registerG)
        moveResult(inputs.registerG,FX)
    }
    pass.insertHook(jumps.last(),relocateBranchTargets=false){
        invokeStatic(ref("refresh(Z)Z"),dirty); moveResult(dirty,"Z")
    }

    val runtime=c.mutableClassDefBy(R)
    fun bridge(name:String,emit:Block.(Int)->Unit){
        val old=runtime.methods.filter{it.name==name}.one("bridge $name")
        val m=newMethod(name,old.parameterTypes.map{it.toString()},old.returnType)
        m.insertHook(0,relocateBranchTargets=false){emit(m.p0Register)}
        runtime.methods.remove(old);runtime.methods.add(m)
    }
    bridge("decorate"){v->
        checkCast(v,MOD);checkCast(v+1,FN)
        invokeStatic(methodReference(decorate.toString()),v,v+1);moveResult(0,O);returnObject(0)
    }
    bridge("draw"){v->
        checkCast(v,draw.definingClass);invokeVirtual(methodReference(draw.toString()),v);returnVoid()
    }
    bridge("pressScale"){v->
        checkCast(v,scaleType);invokeVirtual(methodReference(scaleGetter.toString()),v);moveResult(0,O);returnObject(0)
    }
    bridge("liftSpring"){v->checkCast(v,state);iget(0,v,rise);returnObject(0)}
    bridge("springValue"){v->
        checkCast(v,anim.type);invokeVirtual(methodReference(getter.toString()),v);moveResult(0,O);returnObject(0)
    }
    bridge("expanded"){v->
        checkCast(v,expandedType);invokeVirtual(methodReference(expandedGetter.toString()),v);moveResult(0,O);returnObject(0)
    }
    bridge("animatedIndex"){v->
        checkCast(v,state);iget(0,v,anim);invokeVirtual(methodReference(getter.toString()),0);moveResult(0,O);returnObject(0)
    }
    bridge("coordinates"){v->
        checkCast(v,params);iget(8,v,geom)
        for(i in fields.indices)iget(i*2,8,fields[i])
        invokeStatic(ref("shade(JJJF)$FX"),0,1,2,3,4,5,6);moveResult(0,FX);returnObject(0)
    }
    println("Liquid Glass: $nav / $factory / $pass / $decorate / $draw / $geom / $anim")
}
