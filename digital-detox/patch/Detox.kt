package fr.nesquik.patches.detox

import app.morphe.patcher.patch.*
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

private const val ext = "fr.nesquik.detox."
private const val android = "http://schemas.android.com/apk/res/android"
private const val pkg = "com.urbandroid.ddc"
private const val ui = "Lfr/nesquik/detox/Ui;"

private fun Element.child(name: String, vararg attrs: Pair<String, String>): Element {
    val child = ownerDocument.createElement(name)
    for ((key, value) in attrs) child.setAttributeNS(android,"android:" + key,value)
    appendChild(child)
    return child
}
private val syncResources = resourcePatch(default = false) {
    execute {
        document("AndroidManifest.xml").use { xml ->
            val manifest = xml.documentElement
            val app = manifest.getElementsByTagName("application").item(0) as Element
            app.child("activity","name" to ext+"Devices","exported" to "false",
                "label" to "@string/nesquik_detox_sync_title", "theme" to "@style/DDCTheme.toolbar")
            app.child("service","name" to ext+"Delivery","permission" to "android.permission.BIND_JOB_SERVICE","exported" to "true")
            app.child("service","name" to ext+"Stream","exported" to "false",
                "foregroundServiceType" to "specialUse")
                .child("property","name" to "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE",
                    "value" to "User-enabled continuous paired detox session listener")
            val filter = app.child("receiver","name" to ext+"Boot","exported" to "false").child("intent-filter")
            for (action in listOf("BOOT_COMPLETED","MY_PACKAGE_REPLACED"))
                filter.child("action","name" to "android.intent.action."+action)
        }
        for ((folder, title) in listOf("values" to "Device synchronization", "values-fr" to "Synchronisation des appareils")) {
            document("res/$folder/strings.xml").use { xml ->
                val label=xml.createElement("string")
                label.setAttribute("name","nesquik_detox_sync_title")
                label.textContent=title
                xml.documentElement.appendChild(label)
            }
        }
        for (directory in listOf("xml", "xml-v26")) {
            document("res/$directory/settings_main.xml").use { xml ->
                val root=xml.documentElement
                val prefs=root.getElementsByTagName("Preference")
                val template=(0 until prefs.length).map { prefs.item(it) as Element }
                    .single { it.getAttributeNS(android,"key")=="category_integration" }
                val option = xml.createElement(ext + "DevicesPreference")
                for (i in 0 until template.attributes.length) {
                    val attr = template.attributes.item(i)
                    option.setAttributeNS(attr.namespaceURI, attr.nodeName, attr.nodeValue)
                }
                option.setAttributeNS(android,"android:key","nesquik_detox_sync")
                option.setAttributeNS(android,"android:title","@string/nesquik_detox_sync_title")
                root.insertBefore(option,template.nextSibling)
            }
        }
    }
}

@Suppress("unused")
val crossDeviceDetoxSync = bytecodePatch(name="Native Cross-Device Sync",
    description="Choose this device or both devices for each manual session. No companion app.", default=false) {
    compatibleWith(Compatibility(name="Digital Detox",packageName=pkg,apkFileType=ApkFileType.APK,targets=listOf(AppTarget(version="11.44"))))
    dependsOn(syncResources)
    extendWith("extensions/nesquik-detox.mpe")
    execute {
        // Decorate only the positive callback of the existing new-challenge confirmation.
        val adapter=mutableClassDefBy("Lcom/urbandroid/ddc/adapter/ChallengeAdapter;")
        val dialog=adapter.methods.single { m ->
            m.implementation?.instructions?.any {
                it.getReference<com.android.tools.smali.dexlib2.iface.reference.StringReference>()?.string=="Start challenge - NEW"
            }==true
        }
        val builder="Lcom/google/android/material/dialog/MaterialAlertDialogBuilder;"
        val callback="Landroid/content/DialogInterface\$OnClickListener;"
        val code=dialog.implementation!!.instructions
        val newSession=code.indices.single { code[it].getReference<com.android.tools.smali.dexlib2.iface.reference.StringReference>()?.string=="Start challenge - NEW" }
        val positive=code.indices.single {
            it>newSession && code[it].getReference<MethodReference>()?.toString()=="$builder->setPositiveButton(I$callback)$builder"
        }
        val call=code[positive] as FiveRegisterInstruction
        val listener=call.registerE
        if(code.take(positive).none {
            val ref=it.getReference<MethodReference>()
            ref?.name=="<init>" && ref.definingClass.startsWith(adapter.type.dropLast(1)+"\$") &&
                (it as? FiveRegisterInstruction)?.registerC==listener
        }) throw PatchException("Unknown native confirmation")
        dialog.addInstructions(positive, """
            invoke-static {v${call.registerC}, v$listener}, Lfr/nesquik/detox/Scope;->decorate($builder$callback)$callback
            move-result-object v$listener
        """.trimIndent())
        // A single call after the host saved the challenge and requested its foreground service.
        val service=mutableClassDefBy("Lcom/urbandroid/ddc/service/ChallengeService;")
        val start=service.methods.single { it.name=="start" && it.parameterTypes.map { p -> p.toString() } ==
            listOf("Landroid/content/Context;", "Lcom/urbandroid/ddc/model/Challenge\$ChallengeType;", "J", "Ljava/lang/String;") }
        val ops=start.implementation!!.instructions
        val save=ops.indices.single { ops[it].getReference<MethodReference>()?.name=="setCurrentChallenge" }
        val launch=ops.indices.single { it>save && ops[it].getReference<MethodReference>()?.name=="startForegroundService" }
        val ctx=(ops[launch] as FiveRegisterInstruction).registerC
        if(ops[launch+1].opcode!=Opcode.RETURN_VOID) throw PatchException("Unknown native launch path")
        start.addInstructions(launch+1,"invoke-static {v$ctx}, $ui->confirmed(Landroid/content/Context;)V")
        val resume=mutableClassDefBy("Lcom/urbandroid/ddc/activity/MainActivity;").methods.single { it.name=="onResume" }
        val r=resume.implementation!!.instructions
        val superCall=r.indices.single { r[it].opcode==Opcode.INVOKE_SUPER && r[it].getReference<MethodReference>()?.name=="onResume" }
        resume.addInstructions(superCall+1,"invoke-static/range {p0 .. p0}, $ui->resume(Landroid/app/Activity;)V")
    }
}
