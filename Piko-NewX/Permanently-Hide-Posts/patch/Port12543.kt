package fr.nesquik.patches.hidden

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.*
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resource.resourceId
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.p0Register
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val O = "Ljava/lang/Object;"
private const val L = "Ljava/util/List;"
private const val X = "Lcom/x/urt/items/post/options/"
private const val MENU = "Lfr/nesquik/hidden/Menu;"
private const val MODEL = "Lfr/nesquik/hidden/Model;"
private const val SIGNAL = "Lfr/nesquik/hidden/Signal;"
private const val POST = "Lcom/x/models/timelines/items/m1;"
private const val ID = "Lcom/x/models/h6;"
private const val CANON = "Lcom/x/models/w0;"
private const val RESULT = "Lcom/x/models/p6;"
private const val INLINE_STATE = "Landroidx/compose/runtime/b2;"

private fun <T> List<T>.one(name: String): T = singleOrNull()
    ?: throw PatchException("Expected one 12.54.3 permanent-hide $name, found $size.")

fun installMenu12543() {
    val optionOwner = mutableClassDefBy("${X}y0;")
    val group = mutableClassDefBy("${X}u0;")
    group.methods.filter { it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) == listOf(L) }.one("options group")
    val groupList = "${X}v0;->c:$L"
    val listMethod = optionOwner.methods.filter { m ->
        m.implementation?.instructions.orEmpty().any { it.opcode == Opcode.IGET_OBJECT &&
            it.getReference<FieldReference>()?.toString() == groupList }
    }.one("options rendering list")
    val listRead = listMethod.implementation!!.instructions.withIndex().filter { (_, ins) ->
        ins.opcode == Opcode.IGET_OBJECT && ins.getReference<FieldReference>()?.toString() == groupList
    }.one("options list read")
    val list = (listRead.value as TwoRegisterInstruction).registerA
    listMethod.addInstructions(listRead.index + 1, """
        invoke-static/range {v$list .. v$list}, $MENU->add($L)$L
        move-result-object v$list
    """.trimIndent())

    val feedback = "${X}v0;->d:Ljava/util/Map;"
    val row = optionOwner.methods.filter { m ->
        m.implementation?.instructions.orEmpty().any { it.opcode == Opcode.IGET_OBJECT &&
            it.getReference<FieldReference>()?.toString() == feedback }
    }.one("feedback label method")
    val code = row.implementation!!.instructions
    val read = code.indices.filter { i ->
        code[i].opcode == Opcode.IGET_OBJECT && code[i].getReference<FieldReference>()?.toString() == feedback &&
        code.getOrNull(i + 1)?.getReference<MethodReference>()?.toString() == "Ljava/util/Map;->get($O)$O" &&
        code.getOrNull(i + 2)?.opcode == Opcode.MOVE_RESULT_OBJECT
    }.one("feedback label read")
    val action = (code[read + 1] as FiveRegisterInstruction).registerD
    val display = code.withIndex().filter { (_, ins) ->
        val method = ins.getReference<MethodReference>()
        ins.opcode == Opcode.INVOKE_STATIC_RANGE && method?.definingClass == "Lcom/x/xds/components/o;" &&
            method.name == "g" && method.parameterTypes.getOrNull(7) == "Lcom/x/icons/b;"
    }.one("XDS options row")
    val displayRef = display.value.getReference<MethodReference>()!!
    val markerRegister = (display.value as RegisterRangeInstruction).startRegister + 3
    val markerClear = code.indices.filter { i ->
        i < display.index && i >= display.index - 24 && code[i].opcode == Opcode.CONST_4 &&
            (code[i] as OneRegisterInstruction).registerA == markerRegister &&
            (code[i] as NarrowLiteralInstruction).narrowLiteral == 0
    }.one("unused XDS string input")
    if (markerRegister != 7 || action != 2 || displayRef.parameterTypes[3] != "Ljava/lang/CharSequence;")
        throw PatchException("12.54.3 XDS row register layout changed")
    val eyeOffId = resourceId(ResourceType.DRAWABLE, "ic_vector_eye_off")
    val iconInit = mutableClassDefBy("Lcom/x/icons/a;").methods.filter { it.name == "<clinit>" }.one("icon initializer")
    val iconInstructions = iconInit.implementation!!.instructions
    val iconField = iconInstructions.indices.filter { i ->
        (iconInstructions[i] as? NarrowLiteralInstruction)?.narrowLiteral?.toLong() == eyeOffId
    }.flatMap { i -> iconInstructions.drop(i + 1).take(4) }.filter { it.opcode == Opcode.SPUT_OBJECT }
        .mapNotNull { it.getReference<FieldReference>()?.takeIf { f -> f.type == "Lcom/x/icons/b;" } }.one("eye-off icon field")
    // Leave the native label/icon register provenance intact for Piko optional menu patches.
    // The unused string slot carries a private marker only on our row; the callee consumes it
    // and restores that slot to null before the native component sees it.
    val marker = "\\u0000fr.nesquik.hidden.row:12543"
    row.addInstructionsWithLabels(markerClear + 1, """
        invoke-static {v$action}, $MENU->usesIcon($O)Z
        move-result v$markerRegister
        if-eqz v$markerRegister, :clear
        const-string v$markerRegister, "$marker"
        goto :done
        :clear
        const/4 v$markerRegister, 0x0
        :done
        nop
    """.trimIndent())
    val xds = mutableClassDefBy(displayRef.definingClass).methods.filter {
        it.toString() == displayRef.toString()
    }.one("XDS row component")
    if (xds.p0Register < 2) throw PatchException("12.54.3 XDS needs two scratch locals")
    xds.addInstructionsWithLabels(0, """
        const-string v0, "$marker"
        move-object/from16 v1, p3
        if-ne v0, v1, :original
        sget-object v0, $MENU->action:$O
        invoke-static {v0,v0}, $MENU->label($O$O)$O
        move-result-object v0
        check-cast v0, Ljava/lang/String;
        move-object/16 p0, v0
        sget-object v0, $iconField
        move-object/16 p7, v0
        const/4 v0, 0x0
        move-object/16 p3, v0
    """.trimIndent(), ExternalLabel("original", xds.implementation!!.instructions.first()))

    val event = mutableClassDefBy("${X}u;").methods.filter {
        it.name == "invoke" && it.parameterTypes.map(CharSequence::toString) == listOf(O) && it.returnType == O
    }.one("confirmed options event")
    val body = event.implementation!!.instructions
    val presenter = body.withIndex().filter { (_, ins) ->
        ins.opcode == Opcode.IGET_OBJECT && ins.getReference<FieldReference>()?.toString() == "${X}u;->f:${X}c0;"
    }.firstOrNull() ?: throw PatchException("12.54.3 options presenter load missing")
    if ((presenter.value as TwoRegisterInstruction).registerA != 2 || presenter.index != 4)
        throw PatchException("12.54.3 options presenter register changed")
    val dispatch = body.indices.filter { i ->
        body[i].getReference<MethodReference>()?.toString() == "${X}n0;->a()Lcom/x/models/x5;" &&
            body.getOrNull(i + 1)?.opcode == Opcode.MOVE_RESULT_OBJECT &&
            body.getOrNull(i + 2)?.getReference<FieldReference>()?.toString() == "${X}f;->a:[I"
    }.one("confirmed action getter") + 2
    val selected = (body[dispatch - 1] as OneRegisterInstruction).registerA
    val ordinal = body.indices.filter { i ->
        body[i].getReference<MethodReference>()?.toString() == "Ljava/lang/Enum;->ordinal()I" &&
            (body[i] as? FiveRegisterInstruction)?.registerC == selected
    }.one("confirmed action ordinal")
    if (ordinal <= dispatch || body[ordinal + 1].opcode != Opcode.MOVE_RESULT ||
        (body[ordinal + 1] as OneRegisterInstruction).registerA != 11 || selected != 0)
        throw PatchException("12.54.3 confirmed action registers changed")
    event.addInstructionsWithLabels(dispatch, """
        invoke-static {v2,v$selected}, $MENU->handle($O$O)Z
        move-result v11
        if-eqz v11, :stock
        sget-object v11, Lkotlin/Unit;->a:Lkotlin/Unit;
        return-object v11
    """.trimIndent(), ExternalLabel("stock", body[dispatch]))
}

private fun MutableMethod.replaceBody(smali: String) {
    val body = implementation ?: throw PatchException("Missing bridge body: $this")
    if (body.tryBlocks.isNotEmpty()) throw PatchException("Unexpected try region in bridge: $this")
    while (body.instructions.isNotEmpty()) body.removeInstruction(body.instructions.lastIndex)
    addInstructions(0, smali.trimIndent())
}

fun installBridges12543() {
    val model = mutableClassDefBy(MODEL)
    model.methods.filter { it.name == "postClass" }.one("post class").replaceBody("const-class v0, $POST\nreturn-object v0")
    val context = "Lcom/x/models/s1;"
    val repost = "Lcom/x/models/u8;"
    val paths = mapOf(
        "result" to listOf("$POST->a:$RESULT"),
        "canonical" to listOf("$context->b:$CANON", "$repost->a:$CANON"),
        "quote" to listOf("$context->c:$RESULT", "$repost->b:$RESULT"),
        "repost" to listOf("$context->d:$repost"),
        "canonicalId" to listOf("$CANON->a:$ID"),
        "quotedId" to listOf("$CANON->B:$ID")
    )
    for ((name, fields) in paths) {
        val method = model.methods.filter { it.name == name }.one("model $name")
        if (method.p0Register < 1) throw PatchException("No scratch register for bridge $method")
        val branches = fields.mapIndexed { i, ref ->
            val owner = ref.substringBefore("->")
            """
            instance-of v0, p0, $owner
            if-eqz v0, :next_$i
            check-cast p0, $owner
            iget-object v0, p0, $ref
            return-object v0
            :next_$i
            """.trimIndent()
        }.joinToString("\n")
        method.replaceBody(branches + "\nconst/4 v0, 0x0\nreturn-object v0")
    }
    val id = model.methods.filter { it.name == "id" }.one("model post ID")
    if (id.p0Register < 1) throw PatchException("No scratch register for post ID")
    id.replaceBody("""
        instance-of v0, p0, $POST
        if-eqz v0, :none
        check-cast p0, $POST
        invoke-virtual {p0}, $POST->getId()$ID
        move-result-object v0
        return-object v0
        :none
        const/4 v0, 0x0
        return-object v0
    """.trimIndent())
    val signal = mutableClassDefBy(SIGNAL)
    signal.methods.filter { it.name == "create" }.one("Compose state creation").replaceBody("""
        invoke-static {p0}, Landroidx/compose/runtime/i;->A($O)$INLINE_STATE
        move-result-object p0
        return-object p0
    """)
    signal.methods.filter { it.name == "read" }.one("Compose state observation").replaceBody("""
        check-cast p0, $INLINE_STATE
        invoke-virtual {p0}, $INLINE_STATE->getValue()$O
        return-void
    """)
    signal.methods.filter { it.name == "write" }.one("Compose state invalidation").replaceBody("""
        check-cast p0, $INLINE_STATE
        invoke-virtual {p0,p1}, $INLINE_STATE->setValue($O)V
        return-void
    """)
}

// Only verified rendering methods, excluding reducers, fetchers, pagination and post selection.
fun installSurfaces12543() {
    val type = "Lkotlinx/collections/immutable/d;"
    val field = "Lcom/x/urt/n4;->b:$type"
    val surfaces = mapOf(
        "Lcom/x/urt/ui/s;" to mapOf("a" to 1, "e" to 1, "o" to 1, "r" to 1),
        "Lcom/x/urt/ui/g2;" to mapOf("invoke" to 2),
        "Lcom/google/android/gms/internal/mlkit_vision_text_common/sh;" to mapOf("b" to 1),
        "Lcom/x/postdetailsheet/u;" to mapOf("e" to 1),
        "Lcom/google/android/gms/internal/mlkit_vision_text_common/kj;" to mapOf("a" to 2),
        "Lcom/google/android/gms/internal/mlkit_vision_text_common/oj;" to mapOf("a" to 1, "b" to 1),
        "Lcom/google/android/gms/internal/mlkit_vision_common/r;" to mapOf("c" to 1)
    )
    for ((owner, names) in surfaces) for ((name, expected) in names) {
        val sites = mutableClassDefBy(owner).methods.filter { it.name == name }.flatMap { method ->
            method.implementation?.instructions.orEmpty().withIndex().filter { (_, i) ->
                i.opcode == Opcode.IGET_OBJECT && i.getReference<FieldReference>()?.toString() == field
            }.asReversed().map { entry -> method to entry }
        }
        if (sites.size != expected) throw PatchException("12.54.3 permanent hide: $owner $name expected $expected list reads, found ${sites.size}")
        for ((method, site) in sites) {
            val reg = (site.value as TwoRegisterInstruction).registerA
            method.addInstructions(site.index + 1, """
                invoke-static/range {v$reg .. v$reg}, Lfr/nesquik/hidden/Projection;->render($O)$O
                move-result-object v$reg
                check-cast v$reg, $type
            """.trimIndent())
        }
    }
}
