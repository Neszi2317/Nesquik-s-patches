package app.neszi.askshorts

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.*
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val ASK = "Lapp/morphe/extension/youtube/patches/ask/"
private const val OFFICIAL = "${ASK}AskFlyoutMenuPatch;"
private const val ACCESS = "${ASK}AskFlyoutMenuPatch\$MessageAccess;"
private const val MENU_ITEM = "${ASK}AskMenuItem;"
private const val HELPER = "${ASK}AskShortsSupport;"
private const val FLYOUT_UTILS = "Lapp/morphe/extension/youtube/patches/utils/FlyoutUtils;"

@Suppress("unused")
val askShortsSupport = bytecodePatch(
    name = "Ask Flyout Menu – Shorts Support",
    description = "Adds the official Ask summary row to supported Shorts card menus. " +
        "Requires Morphe's Ask flyout menu and its Feed setting. YouTube controls summary availability.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "YouTube",
            packageName = "com.google.android.youtube",
            apkFileType = ApkFileType.APK,
            appIconColor = 0xFF0033,
            targets = listOf(
                AppTarget(version = "21.30.216", minSdk = 29),
                AppTarget(version = "21.46.522", minSdk = 29),
                AppTarget(version = "21.47.483", minSdk = 29),
                AppTarget(version = "21.49.128", minSdk = 29, isExperimental = true),
            ),
        )
    )
    extendWith("extensions/ask-shorts.dex")

    // Official Ask and the Nesquik player button are independent bundles. The
    // official hooks are present by finalize, and the player button uses other methods.
    finalize {
        val official = mutableClassDefByOrNull(OFFICIAL)
            ?: throw PatchException("Missing official Ask flyout menu extension.")
        // Morphe 2.7 removed isPatchIncluded. Check the actual menu injection
        // instead of treating a bundled extension class as an enabled patch.
        var installed = false
        classDefForEach { cls ->
            if (!installed && !cls.type.startsWith("Lapp/morphe/extension/")) {
                installed = cls.methods.any { method ->
                    method.implementation?.instructions?.any { ins ->
                        (ins.opcode == Opcode.INVOKE_STATIC || ins.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                            (ins as? ReferenceInstruction)?.reference.toString() ==
                                "$OFFICIAL->addMenuItem($ACCESS)Ljava/lang/Object;"
                    } == true
                }
            }
        }
        if (!installed) throw PatchException("Enable the official Ask flyout menu patch with Shorts Support.")
        val menuHook = official.methods.singleOrNull {
            it.name == "addMenuItem" && it.parameterTypes.map(CharSequence::toString) == listOf(ACCESS)
                && it.returnType == "Ljava/lang/Object;"
        } ?: throw PatchException("Unsupported official Ask flyout menu entry point.")
        val menu = mutableClassDefByOrNull(MENU_ITEM)?.methods?.singleOrNull {
            it.name == "addToMenu" && it.parameterTypes.map(CharSequence::toString) ==
                listOf("[B", "Ljava/lang/String;", "Ljava/lang/String;", "Z") && it.returnType == "[B"
        } ?: throw PatchException("Unsupported official Ask menu item builder.")

        val flyout = mutableClassDefByOrNull(FLYOUT_UTILS)
            ?: throw PatchException("Missing native feed flyout helpers.")
        val modernDecoder = flyout.methods.singleOrNull {
            it.toString() == "$FLYOUT_UTILS->extractFlyoutId(Ljava/lang/Object;Landroid/view/View;)V"
        }
        if (modernDecoder != null) {
            val wrappers = flyout.methods.filter {
                it.toString() == "$FLYOUT_UTILS->extractFlyoutIdFromMap(Ljava/util/Map;)V" ||
                    it.toString() == "$FLYOUT_UTILS->extractFlyoutIdFromObject(Ljava/lang/Object;)V"
            }
            if (wrappers.size != 2 || wrappers.any { method ->
                method.implementation?.instructions?.none {
                    (it as? ReferenceInstruction)?.reference.toString() == modernDecoder.toString()
                } != false
            }) throw PatchException("Unsupported RenderNext flyout entry points.")
            val setter = flyout.methods.singleOrNull {
                it.toString() == "$FLYOUT_UTILS->setFlyoutVideoId(Ljava/lang/String;)V"
            } ?: throw PatchException("Unsupported RenderNext flyout card setter.")
            for ((method, count) in listOf(modernDecoder to 2, setter to 1)) {
                val ins = method.implementation!!.instructions.toList()
                val stores = ins.indices.reversed().filter {
                    ins[it].opcode == Opcode.SPUT_OBJECT &&
                        (ins[it] as? ReferenceInstruction)?.reference.toString() ==
                            "$FLYOUT_UTILS->flyoutVideoId:Ljava/lang/String;"
                }
                if (stores.size != count) throw PatchException("Unsupported RenderNext flyout ID stores.")
                stores.forEach { index ->
                    val r = (ins[index] as OneRegisterInstruction).registerA
                    method.addInstruction(index + 1, "invoke-static/range {v$r .. v$r}, $HELPER->recordCardId(Ljava/lang/String;)V")
                }
            }
            wrappers.forEach { it.addInstruction(0, "invoke-static {}, $HELPER->clearCardId()V") }
        } else {
            val readSource = flyout.methods.singleOrNull {
                it.name == "extractFlyoutIdFromObject" && it.parameterTypes.map(CharSequence::toString) ==
                    listOf("Ljava/lang/Object;") && it.returnType == "V"
            } ?: throw PatchException("Unsupported feed flyout source hook.")
            val readCardId = flyout.methods.singleOrNull {
                it.name == "setFlyoutVideoId" && it.parameterTypes.map(CharSequence::toString) ==
                    listOf("[B", "Ljava/lang/String;") && it.returnType == "V"
            } ?: throw PatchException("Unsupported feed flyout card lookup.")
            val cardCode = readCardId.implementation?.instructions?.toList()
                ?: throw PatchException("Missing feed flyout card lookup instructions.")
            val cardStore = cardCode.indices.singleOrNull {
                val instruction = cardCode[it]
                val field = (instruction as? ReferenceInstruction)?.reference as? FieldReference
                instruction.opcode == Opcode.SPUT_OBJECT && field?.definingClass == FLYOUT_UTILS
                    && field.name == "flyoutVideoId" && field.type == "Ljava/lang/String;"
            } ?: throw PatchException("Feed flyout video ID store is ambiguous.")
            val cardRegister = (cardCode[cardStore] as OneRegisterInstruction).registerA

            // A Short in the new feed can lack a description. Only capture a
            // lockup ID after Morphe writes it to this menu's video field.
            val source = readSource.implementation!!.instructions.toList()
            for (i in source.indices.reversed()) {
                if ((source[i] as? ReferenceInstruction)?.reference.toString() !=
                    "$FLYOUT_UTILS->getLockupVideoId([B)Ljava/lang/String;") continue
                val store = source.getOrNull(i + 2)
                if (store?.opcode != Opcode.SPUT_OBJECT ||
                    (store as? ReferenceInstruction)?.reference.toString() !=
                        "$FLYOUT_UTILS->flyoutVideoId:Ljava/lang/String;")
                    throw PatchException("Unsupported Shorts lockup ID store.")
                val id = (store as OneRegisterInstruction).registerA
                readSource.addInstruction(i + 3,
                    "invoke-static/range { v$id .. v$id }, $HELPER->recordCardId(Ljava/lang/String;)V")
            }
            readSource.addInstruction(0, "invoke-static {}, $HELPER->clearCardId()V")
            readCardId.addInstruction(
                cardStore + 1,
                "invoke-static/range { v$cardRegister .. v$cardRegister }, $HELPER->recordCardId(Ljava/lang/String;)V",
            )
        }

        val code = menu.implementation?.instructions?.toList()
            ?: throw PatchException("Missing official Ask menu item instructions.")
        // In the pinned official extension the first iterator is the one for
        // the native menu fields. Its two zero-initialized registers hold the
        // loop counter and the initial eligibility flag respectively.
        val iterators = code.indices.filter {
            (code[it] as? ReferenceInstruction)?.reference.toString() ==
                "Ljava/util/List;->iterator()Ljava/util/Iterator;"
        }
        val iterator = iterators.singleOrNull()
            ?: throw PatchException("Unsupported Ask menu field iteration.")
        val iteratorCall = code[iterator] as? FiveRegisterInstruction
        val zero = code.getOrNull(iterator + 2) as? OneRegisterInstruction
        val seed = code.getOrNull(iterator + 3) as? TwoRegisterInstruction
        val flag = seed?.registerA
        val build = code.indexOfFirst {
            val reference = (it as? ReferenceInstruction)?.reference as? MethodReference
            reference?.definingClass == MENU_ITEM && reference.name == "build"
        }
        if (iteratorCall == null || code.getOrNull(iterator + 1)?.opcode != Opcode.MOVE_RESULT_OBJECT
            || zero?.opcode != Opcode.CONST_4 || (zero as? NarrowLiteralInstruction)?.narrowLiteral != 0
            || seed?.opcode != Opcode.MOVE || seed.registerB != zero.registerA
            || build <= iterator + 3 || code[build - 1].opcode != Opcode.RETURN_OBJECT
            || code[build - 2].opcode != Opcode.IF_NEZ
            || (code[build - 2] as? OneRegisterInstruction)?.registerA != flag
        ) {
            throw PatchException("Unsupported Ask menu eligibility bytecode.")
        }
        val fields = iteratorCall.registerC
        val videoId = menu.implementation!!.registerCount - 3
        if (fields > 15 || videoId > 15) {
            throw PatchException("Ask menu arguments exceed the supported register range.")
        }

        menu.replaceInstruction(
            iterator + 3,
            "invoke-static { v$fields, p1 }, $HELPER->isEligibleShort(Ljava/util/List;Ljava/lang/String;)Z",
        )
        menu.addInstructions(iterator + 4, "move-result v$flag")

        if ((menuHook.implementation?.registerCount ?: 0) < 2) {
            throw PatchException("Missing scratch register in the official Ask menu entry point.")
        }
        menuHook.addInstructionsWithLabels(
            0,
            """
                invoke-static/range { p0 .. p0 }, $HELPER->interceptMenu($ACCESS)Ljava/lang/Object;
                move-result-object v0
                if-eqz v0, :original
                return-object v0
                :original
                nop
            """,
        )
    }
}
