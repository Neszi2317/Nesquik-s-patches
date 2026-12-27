// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.patches.sbrowser

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val helper = "Lfr/nesquik/sbrowser/blocker/WebsiteFilter;"
private const val terrace = "Lcom/sec/terrace/browser/net/TerraceUrlFilter;"
private const val bridge = "Lcom/sec/terrace/browser/browsing_data/TinUrlFilterBridge;"
private const val delegate = "Lcom/sec/terrace/browser/net/TerraceUrlFilter\$TerraceUrlFilterDelegate;"

private val domains = stringsOption(key = "blockedDomains", default = emptyList(), required = false,
    title = "Domaines bloqués", description = "Domaines, chemins ou /r/subreddit. Inclut les sous-domaines.")
private val txt = filePathOption(key = "domainsFile", required = false, allowedExtensions = listOf("txt"),
    title = "Importer un TXT", description = "UTF-8, 32 Mio. Fusion avec les entrées manuelles.")
private val sensitive = booleanOption(key = "caseSensitivePaths", default = false,
    title = "Respecter la casse des chemins et paramètres", description = "Hors reddit.com. Désactivé pour conserver les règles existantes.")

@Suppress("unused")
val samsungWebsiteBlocker = patch(
    name = "Samsung Internet - Local Website Blocker",
    description = "Blocage local HTTP(S) par domaine ou chemin, configuré avant la compilation.",
    default = false,
) {
    compatibleWith(Compatibility(name = "Samsung Internet", packageName = "com.sec.android.app.sbrowser",
        apkFileType = ApkFileType.APK, targets = listOf(AppTarget("31.0.2.62", minSdk = 30), AppTarget("31.0.2.41", minSdk = 30))))
    extendWith("extensions/nesquik-sbrowser-blocker.mpe")

    domains()
    txt()
    sensitive()
    execute {
        val count = DomainRules.compile(domains.value.orEmpty(), txt.file, sensitive.value == true,
            resourceFile("assets/nesquik-web-v2.bin"))
        println("Local Website Blocker : $count règles distinctes")
        if (count == 0) return@execute
        val app = mutableClassDefBy("Lcom/sec/android/app/sbrowser/SBrowserApplication;").methods.single {
            it.name == "onCreate" && it.parameterTypes.isEmpty() && it.returnType == "V"
        }
        check(app.accessFlags and 8 == 0 && app.implementation != null)
        app.addInstructions(0, "invoke-static/range {p0 .. p0}, $helper->start(Landroid/content/Context;)V")
        val isBlocked = mutableClassDefBy(terrace).methods.single {
            it.name == "isBlockedUrl" && it.returnType == "Z" && it.parameterTypes == listOf("Ljava/lang/String;")
        }
        val original = isBlocked.implementation!!
        check(isBlocked.accessFlags and 8 != 0 && original.registerCount == 2 &&
            original.instructions.first().opcode == Opcode.IF_NEZ &&
            original.instructions.any { it.getReference<MethodReference>()?.toString() == "$delegate->isBlockedUrl(Ljava/lang/String;)Z" })
        val supported = mutableClassDefBy(bridge).methods.single {
            it.name == "isUrlFilterSupported" && it.returnType == "Z" && it.parameterTypes.isEmpty()
        }
        val code = supported.implementation!!.instructions
        check(code.size == 3 && code[0].getReference<MethodReference>()?.toString() == "$terrace->isUrlFilterSupported()Z" &&
            code[1].opcode == Opcode.MOVE_RESULT && code[2].opcode == Opcode.RETURN)
        supported.addInstructions(2, """
            invoke-static {v0}, $helper->rememberSupport(Z)Z
            move-result v0
        """.trimIndent())
        isBlocked.addInstructions(0, """
            invoke-static {p0}, $helper->blocked(Ljava/lang/String;)Z
            move-result v0
            if-nez v0, :local_result
            invoke-static {}, $helper->stockEnabled()Z
            move-result v0
            if-nez v0, :stock_filter
            :local_result
            return v0
            :stock_filter
            nop
        """.trimIndent())
    }
}
