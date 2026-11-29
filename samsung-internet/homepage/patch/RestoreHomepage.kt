// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.patches.sbrowser.homepage

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference

private const val runtime = "Lfr/nesquik/sbrowser/homepage/Homepage;"
private const val extension = "Ldev/vortexnode/sbrowserx/extension/"
private const val hooks = "${extension}SBrowserXHooks;"
private const val prefs = "${extension}SBrowserXPrefs;"
private const val overlay = "${extension}SBrowserXNativeStartPageView;"
private const val samsung = "Lcom/sec/android/app/sbrowser/"
private const val fragment = "${samsung}settings/homepage/HomePagePreferenceFragment;"
private const val settings = "${samsung}homepage/HomePageSettings;"
private const val radio = "${samsung}settings/CheckBoxPreferenceRadio;"
private const val quickAccess = "${samsung}quickaccess/ui/page/QuickAccessPageView;"
private const val window = "Landroid/view/Window;"
private const val group = "Landroid/view/ViewGroup;"
private const val preference = "Landroidx/preference/Preference;"
private const val context = "Landroid/content/Context;"
private const val string = "Ljava/lang/String;"

private fun BytecodePatchContext.method(type: String, name: String, result: String, vararg args: String) =
    mutableClassDefBy(type).methods.single {
        it.name == name && it.returnType == result && it.parameterTypes == args.toList()
    }

private fun MutableMethod.redirectCalls(source: String, sourceName: String, targetName: String): Int {
    val code = implementation!!
    val indices = code.instructions.indices.filter { index ->
        val reference = code.instructions[index].getReference<MethodReference>()
        reference?.definingClass == source && reference.name == sourceName
    }
    for (index in indices) {
        val invoke = code.instructions[index]
        val ref = invoke.getReference<MethodReference>()!!
        val target = ImmutableMethodReference(runtime, targetName, ref.parameterTypes, ref.returnType)
        code.replaceInstruction(index, when (invoke) {
            is BuilderInstruction35c -> BuilderInstruction35c(
                Opcode.INVOKE_STATIC, invoke.registerCount, invoke.registerC, invoke.registerD,
                invoke.registerE, invoke.registerF, invoke.registerG, target,
            )
            is BuilderInstruction3rc -> BuilderInstruction3rc(
                Opcode.INVOKE_STATIC_RANGE, invoke.startRegister, invoke.registerCount, target,
            )
            else -> error("Unsupported invoke in $name: ${invoke.opcode}")
        })
    }
    return indices.size
}

@Suppress("unused")
val restoreOriginalSamsungHomepage = bytecodePatch(
    name = "Restore Original Samsung Homepage",
    description = "Adds Samsung Quick Access alongside SBrowserX Start Page and Custom page. Requires SBrowserX 1.4.1 and its Settings, Extensions & Privacy Core.",
    default = false,
) {
    compatibleWith(Compatibility(name = "Samsung Internet", packageName = "com.sec.android.app.sbrowser",
        apkFileType = ApkFileType.APK, targets = listOf(AppTarget("31.0.2.41"))))
    extendWith("extensions/nesquik-sbrowser-homepage.mpe")

    // Bundles are loaded separately. Finalization sees upstream's injected extension and all execute edits.
    finalize {
        check(classDefByOrNull(overlay) != null && classDefByOrNull(hooks) != null) {
            "Enable SBrowserX 1.4.1's SBrowserX Settings, Extensions & Privacy Core in the same patching run."
        }
        val reload = method(quickAccess, "reload", "V")
        check(reload.implementation!!.instructions.count {
            it.getReference<MethodReference>()?.toString() == "$overlay->syncOnQuickAccessView($group)V"
        } == 1) { "Unsupported SBrowserX Quick Access hook. Use SBrowserX 1.4.1." }

        val gear = method(fragment, "showHomePageSettings", "V", "Landroid/os/Bundle;").implementation!!
        check(gear.instructions[0].getReference<MethodReference>()?.toString() ==
            "$hooks->openStartPageSettingsFromHomepage(Ljava/lang/Object;)V" &&
            gear.instructions[1].opcode == Opcode.RETURN_VOID)
        gear.removeInstruction(1)
        gear.removeInstruction(0)

        method(radio, "<init>", "V", context, string, string, "Ljava/lang/Class;").addInstructions(0, """
            invoke-static/range {p1 .. p4}, $runtime->radioTitle($context$string${string}Ljava/lang/Class;)$string
            move-result-object p2
        """.trimIndent())
        method(hooks, "onHomepageFragmentUpdated", "V", "Ljava/lang/Object;").addInstructions(0, """
            check-cast p0, $fragment
            invoke-static/range {p0 .. p0}, $runtime->updateSettings($fragment)V
            return-void
        """.trimIndent())
        method(hooks, "filterHomepageRadioSummary", string, "Ljava/lang/Object;", string).addInstructions(0,
            "return-object p1")
        method(hooks, "formatMainSettingsHomepageSummary", string, string).addInstructions(0, """
            invoke-static/range {p0 .. p0}, $runtime->formatSummary($string)$string
            move-result-object p0
            return-object p0
        """.trimIndent())
        method(fragment, "onPreferenceTreeClick", "Z", preference).addInstructionsWithLabels(0, """
            invoke-static/range {p0 .. p1}, $runtime->selectQuickAccessPage($fragment$preference)Z
            move-result v0
            if-eqz v0, :samsung_preference_click
            return v0
            :samsung_preference_click
            nop
        """.trimIndent())
        method(settings, "setHomePageType", "V", string).addInstructions(0, """
            invoke-static/range {p1 .. p1}, $runtime->updateCustomPage($string)V
        """.trimIndent())

        method(overlay, "syncOnQuickAccessView", "V", group).addInstructionsWithLabels(0, """
            invoke-static/range {p0 .. p0}, $runtime->prepareQuickAccess($group)Z
            move-result v0
            if-nez v0, :sbrowserx_overlay
            return-void
            :sbrowserx_overlay
            nop
        """.trimIndent())
        method(overlay, "cleanupOnDestroy", "V", group).addInstructions(0, """
            invoke-static/range {p0 .. p0}, $runtime->forgetQuickAccess($group)V
        """.trimIndent())
        method(hooks, "isWindowOnQuickAccess", "Z", window).addInstructionsWithLabels(0, """
            invoke-static {}, $runtime->usesSBrowserX()Z
            move-result v0
            if-nez v0, :sbrowserx_window
            return v0
            :sbrowserx_window
            nop
        """.trimIndent())
        method(hooks, "syncStartPageWindowBackdrop", "V", "Z").addInstructionsWithLabels(0, """
            if-eqz p0, :apply_backdrop
            invoke-static {}, $runtime->usesSBrowserX()Z
            move-result p0
            :apply_backdrop
            nop
        """.trimIndent())

        val startup = mutableClassDefBy(hooks).methods.single { method ->
            method.implementation?.instructions?.any {
                it.getReference<MethodReference>()?.toString() == "$prefs->getStartPageStartupMode($context)$string"
            } == true
        }
        check(startup.redirectCalls(prefs, "getStartPageStartupMode", "startupMode") == 1)
        check(startup.redirectCalls(prefs, "isStartPageEnabled", "usesSBrowserX") == 1)
        check(method(hooks, "tryAddCurrentPageToStartPage", "Z", "Ljava/lang/Object;")
            .redirectCalls(prefs, "isStartPageEnabled", "usesSBrowserX") == 1)
    }
}
