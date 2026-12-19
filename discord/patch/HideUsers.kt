package fr.nesquik.discord

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.*
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private val runtime = rawResourcePatch {
    finalize {
        Metro.install(get("assets/index.android.bundle"))
    }
}

@Suppress("unused")
val hideUsers = bytecodePatch(
    name = "Hide blocked or ignored users",
    description = "Local member, message, typing and reaction filters. Settings > Nesquik.",
    default = false
) {
    compatibleWith(Compatibility(name = "Discord", packageName = "com.discord", apkFileType = ApkFileType.APKM,
        targets = listOf(AppTarget(version = "355.10 - Stable", versionCode = 355010),
            AppTarget(version = "357.17 - Stable", versionCode = 357017))))
    dependsOn(runtime)
    finalize {
        // Bettercord installs its packaged-bundle pin in execute. Reuse an exact matching sequence.
        val (task, parameter, contextType) = when (packageMetadata.versionName) {
            "355.10 - Stable" -> Triple("Lkp/l;", "Llp/g;", "Lkp/f;")
            "357.17 - Stable" -> Triple("Lcq/m;", "Ldq/g;", "Lcq/f;")
            else -> throw PatchException("Unsupported Discord version")
        }
        val method = Fingerprint(definingClass = task, name = "a", parameters = listOf(parameter),
            returnType = "Ljava/lang/Object;", strings = listOf("ReactInstance.loadJSBundle")).method
        val code = method.implementation!!.instructions.toList()
        val loader = "Lcom/facebook/react/bridge/JSBundleLoader;"
        val factory = "${loader}->createAssetLoader(Landroid/content/Context;Ljava/lang/String;Z)${loader}"
        fun ref(i: Int) = (code.getOrNull(i) as? ReferenceInstruction)?.reference?.toString()
        val at = code.indices.single { ref(it)?.startsWith("${loader}->loadScript(") == true }
        val reg = (code[at] as FiveRegisterInstruction).registerC
        val ctx = code.indices.last { it < at && code[it].opcode == Opcode.CHECK_CAST && ref(it) == contextType }
        val context = (code[ctx] as OneRegisterInstruction).registerA
        val path = "assets://index.android.bundle"
        val existing = code.indices.filter { ((code[it] as? ReferenceInstruction)?.reference as? StringReference)?.string == path }
        if (existing.isNotEmpty()) {
            val call = code.getOrNull(at-2) as? FiveRegisterInstruction
            require(existing == listOf(at-4) && ref(at-2) == factory && call?.registerC == context &&
                call.registerD == reg && call.registerE == 1 && code[at-1].opcode == Opcode.MOVE_RESULT_OBJECT &&
                (code[at-1] as OneRegisterInstruction).registerA == reg &&
                (code[at-4] as OneRegisterInstruction).registerA == reg && (code[at-3] as? NarrowLiteralInstruction)?.narrowLiteral == 0 &&
                (code[at-3] as? OneRegisterInstruction)?.registerA == 1) { "Unrecognized Discord bundle pin" }
        } else {
            require(context in 2..15 && reg in 2..15 && reg != context) { "Discord loader registers changed" }
            method.addInstructions(at, """
                const-string v$reg, "assets://index.android.bundle"
                const/4 v1, 0x0
                invoke-static {v$context, v$reg, v1}, $factory
                move-result-object v$reg
            """)
        }
    }
}
