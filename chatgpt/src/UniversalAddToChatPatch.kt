package app.neszi.chatgpt

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.*
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.*
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val VERSION = "1.2026.349"
private const val BUBBLE = "AssistantQuoteMessageBubble"
private const val CALLBACK = "Lkotlin/jvm/functions/Function1;"

private fun Instruction.stringValue() =
    ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

private fun Instruction.literal() = (this as? NarrowLiteralInstruction)?.narrowLiteral
private fun Instruction.reg() = (this as? OneRegisterInstruction)?.registerA

private data class Gate(val index: Int, val id: Int, val callback: Int)

private fun Method.quoteGate(): Gate? {
    if (!AccessFlags.STATIC.isSet(accessFlags) || returnType != "V" || parameterTypes.size != 9) return null
    val args = parameterTypes.map { it.toString() }
    if (args[0] != "Ljava/lang/String;" || args[2] != "Z" || args[3] != CALLBACK ||
        args.last() != "I" || listOf(1, 4, 5, 6, 7).any { !args[it].startsWith('L') }) return null
    val body = implementation ?: return null
    val code = body.instructions.toList()
    val anchor = code.indices.singleOrNull { code[it].stringValue() == BUBBLE } ?: return null
    if (anchor < 12) return null

    // Resolve the compiler's local aliases for id, eligibility, event sink and custom action.
    val first = body.registerCount - args.size
    fun alias(slot: Int, op: Opcode) = code.take(8).singleOrNull {
        it.opcode == op && (it as TwoRegisterInstruction).registerB == first + slot
    }?.reg()
    val id = alias(0, Opcode.MOVE_OBJECT_FROM16) ?: return null
    val enabled = alias(2, Opcode.MOVE_FROM16) ?: return null
    val callback = alias(3, Opcode.MOVE_OBJECT_FROM16) ?: return null
    val custom = alias(5, Opcode.MOVE_OBJECT_FROM16) ?: return null
    if (setOf(id, enabled, callback, custom).size != 4) return null

    // Two adjacent guards lead to the same false arm. Reject other layouts.
    val i = (8 until anchor - 3).singleOrNull { n ->
        val a = code[n - 1]
        val b = code[n]
        a.opcode == Opcode.IF_EQZ && a.reg() == id && b.opcode == Opcode.IF_EQZ && b.reg() == enabled &&
            (a as OffsetInstruction).codeOffset == 6 && (b as OffsetInstruction).codeOffset == 4 &&
            code[n + 1].opcode == Opcode.CONST_4 && code[n + 1].literal() == 1 &&
            code[n + 2].opcode == Opcode.GOTO && (code[n + 2] as OffsetInstruction).codeOffset == 2 &&
            code[n + 3].opcode == Opcode.MOVE && code[n + 3].reg() == code[n + 1].reg()
    } ?: return null
    val available = code[i + 1].reg() ?: return null
    val aliases = setOf(id, enabled, callback, custom)
    if (code.subList(8, i).any { it.opcode.setsRegister() && it.reg() in aliases }) return null

    // Android Copy + Select all, followed by customAction != null || available.
    val menu = code.indices.singleOrNull { n ->
        n > anchor && n + 8 < code.size && code[n].literal() == 0x1040001 &&
            code[n + 3].literal() == 0x104000d &&
            code[n + 6].opcode == Opcode.IF_NEZ && code[n + 6].reg() == custom &&
            code[n + 7].opcode == Opcode.IF_NEZ && code[n + 7].reg() == available
    } ?: return null
    if (code.subList(anchor, menu).none { it.literal() == 0x7f131854 }) return null
    return Gate(i, id, callback)
}

@Suppress("unused")
val universalAddToChat = patch(
    name = "Universal Add to Chat",
    description = "Offers the native Add to chat action on copyable assistant text. " +
        "Experimental. Re-signing ChatGPT may affect sign-in.",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "ChatGPT",
        packageName = "com.openai.chatgpt",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x10A37F,
        targets = listOf(AppTarget(version = VERSION, minSdk = 32)),
    ))

    extendWith("extensions/nes-quote.mpe")

    execute {
        if (packageMetadata.packageName != "com.openai.chatgpt" || packageMetadata.versionName != VERSION)
            throw PatchException("Universal Add to Chat requires ChatGPT $VERSION.")

        val match = classDefByStrings(BUBBLE).flatMap { cls ->
            cls.methods.mapNotNull { method -> method.quoteGate()?.let { method to it } }
        }.singleOrNull() ?: throw PatchException("No unique compatible assistant quote menu. APK left unchanged.")
        val (original, gate) = match
        patchSelectionMenu()
        val method = mutableClassDefBy(original.definingClass).methods.single {
            it.name == original.name && it.parameterTypes == original.parameterTypes && it.returnType == "V"
        }
        val body = method.implementation!!
        val branch = body.instructions[gate.index] as? BuilderInstruction21t
            ?: throw PatchException("Unexpected quote gate format.")
        // Standard action: callback != null && (conversationId != null || nativeEligibility).
        // If the conversation has no ID yet, require the app's own positive eligibility.
        // Leave the separate custom-action path, role and Copy checks intact.
        val yes = body.newLabelForIndex(gate.index + 1)
        method.replaceInstruction(gate.index - 1, BuilderInstruction21t(Opcode.IF_EQZ, gate.callback, branch.target))
        method.addInstruction(gate.index, BuilderInstruction21t(Opcode.IF_NEZ, gate.id, yes))
    }
}
private const val EXT = "LNesQuote;"
private const val STRING = "Ljava/lang/String;"
private const val LIST = "Ljava/util/List;"
private const val OBJECT = "Ljava/lang/Object;"

// R8 changes the capture order and even the register allocation between APK variants.
private data class Renderer(
    val owner: String, val item: String, val event: String, val handler: String,
    val composer: String, val lookup: String, val label: String,
    val locals: String, val key: String, val actions: String, val capture: String,
    val tag: Int, val target: String, val message: String, val model: String, val role: String,
    val quote: String, val listReg: Int, val tmp: Int, val other: Int,
)

private val renderers = listOf(
    Renderer("Lo610;", "Lsix;", "Ltix;", "Ljc0;", "Lu2b0;", "Ldr01;", "Ln1a0;->R(Lswq;I)",
        "Li3p0;", "Lg360;", "Ldwo0;", "Lq0c;", 11, "b", "c", "Lzeu;", "Lix41;", "La8p0;", 88, 3, 6),
    Renderer("Lb510;", "Lbhx;", "Lchx;", "Li53;", "Lm1b0;", "Lzr01;", "Ll0a0;->Y(Lfwq;I)",
        "Lf5p0;", "Lt260;", "Lhyo0;", "Ld97;", 9, "c", "d", "Lkdu;", "Lux41;", "Ly9p0;", 89, 2, 6),
    Renderer("Lw710;", "Lvjx;", "Lwjx;", "Lh27;", "Lj3b0;", "Lit01;", "Lt1s;->U(Lgzq;I)",
        "Ly6p0;", "Lw560;", "Lqzo0;", "Lijd;", 13, "d", "e", "Llgu;", "Ld051;", "Lqbp0;", 91, 1, 2),
)

private fun Instruction.ref() = (this as? ReferenceInstruction)?.reference?.toString()

private fun patchSelectionMenu() {
    val (r, original) = classDefByStrings("ask_chatgpt").flatMap { cls ->
        val renderer = renderers.singleOrNull { it.owner == cls.type } ?: return@flatMap emptyList()
        cls.methods.filter { it.parameterTypes.size == 36 && it.returnType == "V" &&
            it.implementation?.instructions?.any { i -> i.stringValue() == "ask_chatgpt" } == true
        }.map { renderer to it }
    }.singleOrNull() ?: throw PatchException("Unknown DIL selection renderer. Expected ChatGPT 2634919–2634921.")
    with(r) {
        val code = original.implementation!!.instructions.toList()
        val ask = code.indexOfFirst { it.stringValue() == "ask_chatgpt" }
        val callback = listReg + 1
        val read = "$composer->l($lookup)$OBJECT"
        val ctor = "$item-><init>($STRING$STRING)V"
        val at = (ask + 1..ask + 26).singleOrNull {
            code[it].opcode == Opcode.CHECK_CAST && code[it].reg() == callback && code[it].ref() == CALLBACK
        } ?: throw PatchException("Selection callback moved.")
        val list = code[ask + 6]
        if (code[ask + 1].ref() != ctor || list.opcode != Opcode.CHECK_CAST ||
            list.reg() != listReg || list.ref() != LIST ||
            code.subList(ask - 18, ask).none { it.ref() == label + STRING } ||
            code.subList(ask + 6, at).none { it.ref() == "$handler-><init>(${OBJECT}B)V" } ||
            code[at + 1].ref() != read || (code[at + 1] as FiveRegisterInstruction).registerC != 0 ||
            code[at + 2].reg() != tmp || code[at + 12].opcode != Opcode.INSTANCE_OF ||
            code[at + 12].reg() != other)
            throw PatchException("Unexpected Ask menu, binding or register layout.")

        fun requireMember(type: String, signature: String) {
            val cls = classDefBy(type)
            if ((cls.fields + cls.methods).none { it.toString() == "$type->$signature" &&
                    AccessFlags.PUBLIC.isSet(it.accessFlags) }) throw PatchException("Incompatible symbol $type->$signature")
        }
        requireMember(locals, "b:$key")
        requireMember(actions, "c:Lkotlin/jvm/functions/Function2;")
        requireMember(capture, "a:B")
        requireMember(capture, "$message:$OBJECT")
        requireMember(capture, "$target:$OBJECT")
        requireMember(model, "c()$role")
        requireMember(role, "c:$role")
        requireMember(quote, "<init>($STRING)V")
        requireMember(event, "a()$STRING")
        requireMember(event, "b()$STRING")
        val adapter = mutableClassDefBy(EXT)
        fun implement(name: String, body: String) {
            adapter.methods.single { it.name == name }.addInstructionsWithLabels(0, body.trimIndent())
        }
        // Read the message-local action context. The R8 discriminator and role gate
        // prevent borrowing callbacks from a different screen or from user messages.
        implement("readSink", """
            check-cast p0, $composer
            sget-object p1, $locals->b:$key
            invoke-virtual {p0, p1}, $read
            move-result-object p0
            instance-of p1, p0, $actions
            if-eqz p1, :skip
            check-cast p0, $actions
            iget-object p0, p0, $actions->c:Lkotlin/jvm/functions/Function2;
            instance-of p1, p0, $capture
            if-eqz p1, :skip
            check-cast p0, $capture
            iget-byte p1, p0, $capture->a:B
            const/16 p2, $tag
            if-ne p1, p2, :skip
            iget-object p1, p0, $capture->$message:$OBJECT
            instance-of p2, p1, $model
            if-eqz p2, :skip
            check-cast p1, $model
            invoke-virtual {p1}, $model->c()$role
            move-result-object p1
            sget-object p2, $role->c:$role
            if-ne p1, p2, :skip
            iget-object p0, p0, $capture->$target:$OBJECT
            return-object p0
            :skip
            const/4 p0, 0x0
            return-object p0
        """)
        implement("menuItem", """
            check-cast p0, $composer
            const p2, 0x7f131854
            invoke-static {p0, p2}, $label$STRING
            move-result-object p0
            new-instance p2, $item
            invoke-direct {p2, p1, p0}, $ctor
            return-object p2
        """)
        for ((method, getter) in listOf("actionId" to "a", "selectedText" to "b")) {
            implement(method, """
                check-cast p0, $event
                invoke-virtual {p0}, $event->$getter()$STRING
                move-result-object p0
                return-object p0
            """)
        }
        implement("quote", """
            new-instance p1, $quote
            invoke-direct {p1, p0}, $quote-><init>($STRING)V
            return-object p1
        """)
        // The two low temporaries are overwritten by the next Boolean lookup.
        // Leave Compose's remembered list and callback intact. Bind only the outgoing pair.
        val menu = mutableClassDefBy(owner).methods.single { it.toString() == original.toString() }
        menu.addInstructionsWithLabels(at + 1, """
            move-object/from16 v$tmp, v$listReg
            move-object/from16 v$other, v$callback
            invoke-static {v0, v$tmp, v$other}, $EXT->bind($OBJECT$LIST$CALLBACK)$EXT
            move-result-object v$tmp
            if-eqz v$tmp, :unchanged
            iget-object v$other, v$tmp, $EXT->actions:$LIST
            move-object/16 v$listReg, v$other
            move-object/16 v$callback, v$tmp
            :unchanged
            nop
        """.trimIndent())
    }
}
