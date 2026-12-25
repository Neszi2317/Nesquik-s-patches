package app.neszi.chatgpt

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

    execute {
        if (packageMetadata.packageName != "com.openai.chatgpt" || packageMetadata.versionName != VERSION)
            throw PatchException("Universal Add to Chat requires ChatGPT $VERSION.")

        val match = classDefByStrings(BUBBLE).flatMap { cls ->
            cls.methods.mapNotNull { method -> method.quoteGate()?.let { method to it } }
        }.singleOrNull() ?: throw PatchException("No unique compatible assistant quote menu. APK left unchanged.")
        val (original, gate) = match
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
