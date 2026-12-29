package app.neszi.chatgpt.glass

import app.morphe.patcher.patch.*
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.*
import com.android.tools.smali.dexlib2.AccessFlags

private const val G="LNesGlass;"
private const val MOD="La3q0;"
private const val FUN="Lkotlin/jvm/functions/Function1;"
private const val HOST="Landroidx/compose/ui/platform/AndroidComposeView;"
private const val TAG="Lio/sentry/compose/e;"
private fun Instruction.ref()=(this as? ReferenceInstruction)?.reference?.toString()
private fun reject(reason:String): Nothing = throw PatchException("ChatGPT Liquid Glass: $reason")

@Suppress("unused")
val chatGptLiquidGlass = patch(
    name="ChatGPT: Liquid Glass", default=false,
    description="Interactive glass on ChatGPT and Dots controls, composer and draggable tab lens for ARM64 2634921, Android 13+. Two fingers on the tab bar for settings. Re-signing may affect login."
){
    compatibleWith(Compatibility(name="ChatGPT",packageName="com.openai.chatgpt",apkFileType=ApkFileType.APKM,
        appIconColor=0x10A37F,targets=listOf(AppTarget(version="1.2026.349",minSdk=32))))
    extendWith("extensions/nes-glass.mpe")
    execute {
        if(packageMetadata.packageName!="com.openai.chatgpt" || packageMetadata.versionName!="1.2026.349" ||
            packageMetadata.versionCode!="2634921")reject("requires ChatGPT 1.2026.349 ARM64 build 2634921")
        fun verify(type:String,vararg members:String){
            val c=classDefBy(type)
            for(m in members)if((c.methods+c.fields).none {it.toString()=="$type->$m" && AccessFlags.PUBLIC.isSet(it.accessFlags)})
                reject("changed Compose ABI: $type->$m")
        }
        verify("Lqji0;","a()V","n()J","U0()Lj08;","b:Lgu50;")
        verify("Lj08;","a()Ln3h;")
        verify("Le33;","a:Landroid/graphics/Canvas;")
        verify("Lz2q0;","h:Lgzr0;","n:Z")
        verify("Lgzr0;","U(J)J")
        verify("Lumh0;","X(Lc4z;)Landroid/view/View;")
        verify("Lykh;","E(Lgu50;)V")
        verify("Ldmo1;","o($MOD$FUN)$MOD")
        verify("Lcwm0;","a:Lmqz;")
        verify("Leah1;","a:Leah1;")
        val tag=mutableClassDefBy(TAG).methods.singleOrNull { it.toString()=="$TAG->a(${MOD}Ljava/lang/String;)$MOD" }
            ?:reject("missing Compose modifier")
        val code=tag.implementation!!.instructions
        if(code.size!=5 || code.first().ref()!="Lio/sentry/compose/SentryModifier\$SentryTagModifierNodeElement;" ||
            code.last().opcode!=Opcode.RETURN_OBJECT || (code.last() as OneRegisterInstruction).registerA!=1 ||
            tag.implementation!!.registerCount!=3)reject("unrecognized or already patched modifier")
        val bar=classDefByStrings("MainTabBarLayout").flatMap{it.methods}.singleOrNull{
            it.parameterTypes.map{it.toString()}==listOf("Lmqz;","Ljava/util/ArrayList;","Llgc1;",FUN,MOD,"Z","Lay30;","Lswq;","I") &&
            it.implementation?.instructions?.any{ i->i.ref()=="MainTabBarLayout" }==true
        }?:reject("tab callback changed")
        val nav=mutableClassDefBy(bar.definingClass).methods.single {it.toString()==bar.toString()}
        val b=nav.implementation!!.instructions
        // Attach after the row's max-width, horizontal padding and inset modifiers.
        // Never wrap the full-screen outer MainTabBarLayout or the system gesture strip.
        val row=b.indices.singleOrNull { b[it].ref()=="Lnzx;->h0(${MOD}Lxqw0;J)$MOD" }
            ?:reject("missing inner tab row")
        fun register(at:Int,op:Opcode,r:Int)=b[at].opcode==op && (b[at] as? OneRegisterInstruction)?.registerA==r
        if(nav.implementation!!.registerCount!=67 || row<6 || row+4>=b.size ||
            b[row-6].ref()!="Lrln0;->W($MOD)$MOD" || !register(row-5,Opcode.MOVE_RESULT_OBJECT,3) ||
            b[row-4].ref()!="Lumh0;->G(Lswq;)Lh5q;" || !register(row-3,Opcode.MOVE_RESULT_OBJECT,8) ||
            b[row+2].ref()!="$TAG->a(${MOD}Ljava/lang/String;)$MOD" ||
            b[row+4].ref()!="$MOD->B($MOD)$MOD" || b.none{it.ref()=="Lcwm0;->a:Lmqz;"})
            reject("tab layout or scratch register changed")
        verify("Ltii0;","m(Ltii0;J)J","f()Z","e()J")
        verify("Ly28;","invoke()Ljava/lang/Object;")
        verify("Lxqw0;","a:Ly28;","b:[Ltii0;")
        verify("Lvqw0;","q:Ltii0;","o:Lxqw0;")
        val marker=mutableClassDefBy("Lvqw0;").methods.singleOrNull { it.toString()=="Lvqw0;->Y0(Lqji0;)V" }
            ?:reject("native tab indicator changed")
        val draw=marker.implementation!!.instructions
        if(marker.implementation!!.registerCount!=28 || draw.first().opcode!=Opcode.MOVE_OBJECT_FROM16 || (draw.first() as TwoRegisterInstruction).registerA!=0 ||
            draw.count{it.ref()=="Lhu50;->A0(Lhu50;JJJJLiu50;FI)V"}!=1 ||
            draw[draw.lastIndex-1].ref()!="Lqji0;->a()V")reject("unexpected marker draw")
        val touch=mutableClassDefBy(HOST).methods.single{it.toString()=="$HOST->dispatchTouchEvent(Landroid/view/MotionEvent;)Z"}
        if(touch.implementation!!.registerCount!=12 || touch.implementation!!.instructions.first().opcode!=Opcode.IGET_BOOLEAN)
            reject("touch dispatch changed")
        // Hook the final surface argument, after padding and size modifiers. The outer
        // Dots header and the full-width IME layout are intentionally not surfaces.
        fun surface(owner:String, method:String, label:String, callee:String, field:Int, hook:String, expected:Int=1, expectedReg:Int?=null){
            val target=mutableClassDefBy(owner).methods.singleOrNull { m->
                m.name==method && m.implementation?.instructions?.any{it.ref()==label}==true
            }?:reject("unrecognized $label host")
            val insns=target.implementation!!.instructions
            val calls=insns.indices.filter { insns[it].ref()=="Lnbd;->$callee" }
            if(calls.size!=expected)reject("changed $label surface factory")
            // Reverse order keeps original instruction indices for multi-slot bars.
            for(at in calls.asReversed()){
                val call=insns[at] as? RegisterRangeInstruction ?:reject("$label register range")
                val reg=call.startRegister+field
                if(insns[at].opcode!=Opcode.INVOKE_STATIC_RANGE || reg>=target.implementation!!.registerCount ||
                    reg>255 || field>=call.registerCount || expectedReg!=null && reg!=expectedReg)
                    reject("$label modifier register")
                target.addInstructions(at,"""
                    invoke-static/range {v$reg .. v$reg}, $G->$hook($MOD)$MOD
                    move-result-object v$reg
                """.trimIndent())
            }
        }
        val panel="c(La3q0;JJLvk81;Lak81;Lt770;Ldv70;ZLkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function2;Lswq;II)V"
        val floating="f(Lkotlin/jvm/functions/Function0;La3q0;JJLvk81;Lak81;Lilq;Lswq;II)V"
        val name="d(Ldt3;La3q0;JJLvk81;Lak81;Lt770;Ldv70;Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function2;Lswq;II)V"
        surface("Lfgd1;","d","ComposerWithEyebrow",panel,0,"composer")
        surface("Lj4q0;","j","Surface",panel,0,"composer")
        surface("Lcml0;","h","TopBarPill",panel,0,"topPill")
        surface("Ltz91;","b","SimpleDotComposer",floating,1,"dotComposer")
        surface("Lmwp1;","c","SimpleDotControl",floating,1,"dotButton")
        surface("Lvx30;","e","DotsHeaderName",name,1,"dotName")
        // Only wrap the final card. The same Sentry label also decorates the
        // positioner, whose child can be entirely outside its local bounds.
        surface("Leiy0;","invoke","PopupMenuCard",floating,1,"popup",1,13)
        surface("Lxvf1;","invoke","TopAppBar",panel,0,"topControl",3,8)
        surface("Lzvf1;","e","TopAppBarControl",panel,0,"topControl",1,0)
        surface("Ln21;","invoke","DotsHeader",panel,0,"dotButton",1,23)
        tag.addInstructions(code.lastIndex,"""
            invoke-static {p0, p1}, $G->decorate(${MOD}Ljava/lang/String;)$MOD
            move-result-object p0
        """.trimIndent())
        nav.addInstructions(row-4,"""
            invoke-static/range {v58 .. v61}, $G->tabs(Ljava/lang/Object;Ljava/util/ArrayList;Ljava/lang/Object;$FUN)$G
            move-result-object v8
            invoke-static {v3, v8}, $G->install($MOD$G)$MOD
            move-result-object v3
        """.trimIndent())
        // Skip only the native selection background while a validated shader owns it.
        // Leave the original method intact for fallback, and draw its children exactly once.
        marker.addInstructionsWithLabels(0,"""
            invoke-static/range {p0 .. p1}, $G->marker(Lvqw0;Lqji0;)Z
            move-result v0
            if-eqz v0, :normal
            invoke-virtual/range {p1 .. p1}, Lqji0;->a()V
            return-void
            :normal
            nop
        """.trimIndent())
        touch.addInstructionsWithLabels(0,"""
            invoke-static {p0, p1}, $G->touch(Landroid/view/View;Landroid/view/MotionEvent;)Z
            move-result v0
            if-eqz v0, :normal
            return v0
            :normal
            nop
        """.trimIndent())
    }
}
