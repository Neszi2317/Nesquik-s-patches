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
    description="Experimental GPU glass and draggable tab lens for ARM64 2634921, Android 13+. Two fingers on the tab bar for settings. Re-signing may affect login."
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
        val i=b.indexOfFirst{it.ref()=="MainTabBarLayout"}
        if(nav.implementation!!.registerCount!=67 || b[i+2].ref()!="$TAG->a(${MOD}Ljava/lang/String;)$MOD" ||
            b[i+4].ref()!="$MOD->B($MOD)$MOD" || b[i+5].opcode!=Opcode.MOVE_RESULT_OBJECT ||
            (b[i+5] as OneRegisterInstruction).registerA!=3 || b[i+6].opcode!=Opcode.CONST_4 ||
            (b[i+6] as OneRegisterInstruction).registerA!=10 || b.none{it.ref()=="Lcwm0;->a:Lmqz;"})
            reject("tab layout or scratch register changed")
        val touch=mutableClassDefBy(HOST).methods.single{it.toString()=="$HOST->dispatchTouchEvent(Landroid/view/MotionEvent;)Z"}
        if(touch.implementation!!.registerCount!=12 || touch.implementation!!.instructions.first().opcode!=Opcode.IGET_BOOLEAN)
            reject("touch dispatch changed")
        tag.addInstructions(code.lastIndex,"""
            invoke-static {p0, p1}, $G->decorate(${MOD}Ljava/lang/String;)$MOD
            move-result-object p0
        """.trimIndent())
        nav.addInstructions(i+6,"""
            invoke-static/range {v58 .. v61}, $G->tabs(Ljava/lang/Object;Ljava/util/ArrayList;Ljava/lang/Object;$FUN)$G
            move-result-object v10
            invoke-static {v3, v10}, $G->install($MOD$G)$MOD
            move-result-object v3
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
