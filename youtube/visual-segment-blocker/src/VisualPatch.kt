package fr.nesquik.visual.patch

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.*
import app.morphe.patcher.string
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.*
import com.android.tools.smali.dexlib2.iface.reference.*

private const val YT = "Lapp/morphe/extension/youtube/"
private const val FLY = "${YT}patches/utils/FlyoutUtils;"
private const val RUN = "Lfr/nesquik/visual/Blocker;"
private const val UI = "Lfr/nesquik/visual/Editor;"
private const val SETTINGS = "${YT}settings/preference/YouTubePreferenceFragment;"

// Install before the host prepares/sorts/indexes the populated preference screen.
// Morphe 2.8 keeps the screen in a local variable, so the former field store no
// longer exists. Match the actual screen getter/result and the initializer call.
internal fun installSettingsHook(initialize: MutableMethod) {
    val code = initialize.implementation!!.instructions
    val receiver = initialize.implementation!!.registerCount - 1
    val mainScreen = code.indices.singleOrNull { i ->
        val instruction = code[i] as? FiveRegisterInstruction
        val method = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        instruction?.opcode == Opcode.INVOKE_VIRTUAL && instruction.registerCount == 2 &&
            method?.name == "initializeMainScreen" && method.returnType == "V" &&
            method.parameterTypes.map(CharSequence::toString) == listOf("Landroid/preference/PreferenceScreen;") &&
            method.definingClass == "Lapp/morphe/extension/shared/settings/preference/ToolbarPreferenceFragment;" &&
            instruction.registerC == receiver
    }
    val screenStore = code.indices.singleOrNull { i ->
        val instruction = code[i]
        val field = (instruction as? ReferenceInstruction)?.reference as? FieldReference
        instruction.opcode == Opcode.IPUT_OBJECT && field?.definingClass == SETTINGS &&
            field.name == "preferenceScreen" && field.type == "Landroid/preference/PreferenceScreen;" &&
            (instruction as TwoRegisterInstruction).registerB == receiver
    }
    val anchor = if (mainScreen != null) {
        val call = code[mainScreen] as FiveRegisterInstruction
        val resultIndex = if (screenStore == mainScreen - 1) mainScreen - 2 else mainScreen - 1
        val result = code.getOrNull(resultIndex) as? OneRegisterInstruction
        val getter = code.getOrNull(resultIndex - 1) as? FiveRegisterInstruction
        if (result?.opcode != Opcode.MOVE_RESULT_OBJECT || result.registerA != call.registerD ||
            getter?.opcode != Opcode.INVOKE_VIRTUAL || getter.registerCount != 1 ||
            getter.registerC != receiver ||
            (getter as? ReferenceInstruction)?.reference.toString() !=
                "Landroid/preference/PreferenceFragment;->getPreferenceScreen()Landroid/preference/PreferenceScreen;" ||
            (screenStore == mainScreen - 1 && (code[screenStore] as TwoRegisterInstruction).registerA != result.registerA)) {
            throw PatchException("Visual Segment Blocker: Settings screen not recognized")
        }
        mainScreen
    } else {
        // Older supported releases use a field assignment before preparing the screen.
        (screenStore ?: throw PatchException("Visual Segment Blocker: Settings screen not recognized")) + 1
    }
    initialize.addInstruction(anchor,
        "invoke-static/range {p0 .. p0}, $UI->settings(Landroid/preference/PreferenceFragment;)V")
}

private object TimeBar : Fingerprint(returnType = "V", filters = listOf(string("timed_markers_width")))
private object Controller : Fingerprint(filters = listOf(
    string("playVideo called on player response with no videoStreamingData.")
))
private object Renderer : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/player/ui/PlayerView;",
    name = "<init>", parameters = listOf("Landroid/content/Context;", "Landroid/util/AttributeSet;"),
    filters = listOf(string("videoView has already been set"))
)
private object Card : Fingerprint(
    returnType = "V", parameters = listOf("L", "Ljava/util/Map;"),
    strings = listOf("com.google.android.libraries.youtube.rendering.elements.sender_view",
        "com.google.android.libraries.youtube.innertube.endpoint.tag",
        "com.google.android.libraries.youtube.innertube.bundle",
        "com.google.android.libraries.youtube.logging.interaction_logger")
)

@Suppress("unused")
val visualSegmentBlocker = bytecodePatch(
    name = "Visual Segment Blocker",
    description = "Mask a touch-selected area, hide the full picture or skip each local time range. Enable Save to Watch later and Seekbar in Morphe Patches.",
    default = false
) {
    compatibleWith(Compatibility(name = "YouTube", packageName = "com.google.android.youtube",
        apkFileType = ApkFileType.APK, appIconColor = 0xFF0033,
        targets = listOf("21.49.124", "21.49.128", "21.50.524").map { AppTarget(version = it, minSdk = 29, isExperimental = it == "21.50.524") }))
    extendWith("extensions/visual-segments.dex")

    finalize {
        fun fail(reason: String): Nothing = throw PatchException("Visual Segment Blocker: $reason")
        fun entry(type: String, signature: String) = mutableClassDefByOrNull(type)?.methods
            ?.singleOrNull { it.toString() == "$type->$signature" && it.implementation != null }
            ?: fail("Missing $signature. Check your Morphe version and enable Save to Watch later and Seekbar.")
        fun Instruction.ref() = (this as? ReferenceInstruction)?.reference

        // Check an actual injection. Merely having FlyoutUtils in the shared dex is insufficient.
        if (Card.method.implementation!!.instructions.none {
            it.ref().toString() == "$FLY->extractFlyoutIdFromMap(Ljava/util/Map;)V"
        }) fail("Enable Save to Watch later or AI channel filter in Morphe Patches.")

        entry(FLY,"addFlyoutButton(Ljava/lang/Object;Landroid/graphics/drawable/Drawable;Ljava/lang/String;Landroid/view/View\$OnClickListener;I)I")
        entry(FLY,"addVideoFlyoutButtons(Ljava/lang/Object;I)I").apply {
            addInstruction(0,"invoke-static/range {p0 .. p1}, $UI->menu(Ljava/lang/Object;I)I")
            addInstruction(1,"move-result p1")
        }

        // The map and direct routes now fan into a shared RenderNext decoder.
        // Mark a map as a card even when its payload is absent, so a failed decode
        // cannot fall back to the currently playing video.
        val fromObject = entry(FLY,"extractFlyoutIdFromObject(Ljava/lang/Object;)V")
        val fromMap = entry(FLY,"extractFlyoutIdFromMap(Ljava/util/Map;)V")
        val decode = "extractFlyoutId(Ljava/lang/Object;Landroid/view/View;)V"
        val sharedDecoder = fromMap.implementation!!.instructions.any {
            it.ref().toString() == "$FLY->$decode"
        }
        if (sharedDecoder) {
            if (fromObject.implementation!!.instructions.none { it.ref().toString() == "$FLY->$decode" })
                fail("Unrecognized direct flyout decoder")
            fun capture(method: MutableMethod, expected: Int) {
                val instructions = method.implementation!!.instructions.toList()
                val stores = instructions.indices.reversed().filter {
                    instructions[it].opcode == Opcode.SPUT_OBJECT &&
                        instructions[it].ref().toString() == "$FLY->flyoutVideoId:Ljava/lang/String;"
                }
                if (stores.size != expected) fail("Unrecognized flyout ID stores in ${method.name}")
                for (i in stores) {
                    val r = (instructions[i] as OneRegisterInstruction).registerA
                    method.addInstruction(i+1,"invoke-static/range {v$r .. v$r}, $UI->card(Ljava/lang/String;)V")
                }
            }
            capture(entry(FLY,decode),2)
            capture(entry(FLY,"setFlyoutVideoId(Ljava/lang/String;)V"),1)
            fromMap.addInstruction(0,"invoke-static/range {p0 .. p0}, $UI->newCard(Ljava/lang/Object;)V")
            fromObject.addInstruction(0,"invoke-static/range {p0 .. p0}, $UI->newCard(Ljava/lang/Object;)V")
        } else {
            if (fromMap.implementation!!.instructions.none {
                it.ref().toString() == "$FLY->extractFlyoutIdFromObject(Ljava/lang/Object;)V"
            }) fail("Unrecognized legacy flyout decoder")
            // Snapshot only the IDs actually written while decoding a menu. No fallback to a playing video.
            entry(FLY,"extractFlyoutIdFromObject(Ljava/lang/Object;)V")
                .addInstruction(0,"invoke-static/range {p0 .. p0}, $UI->newCard(Ljava/lang/Object;)V")
            val lockup = "$FLY->getLockupVideoId([B)Ljava/lang/String;"
            val writes = mutableMapOf<String, Int>()
            mutableClassDefByOrNull(FLY)!!.methods.filter {
                it.name in listOf("extractFlyoutIdFromObject", "setFlyoutVideoId")
            }.forEach { method ->
                val code = method.implementation!!.instructions.toList()
                val stores = code.indices.reversed().filter {
                    code[it].opcode == Opcode.SPUT_OBJECT &&
                        code[it].ref().toString() == "$FLY->flyoutVideoId:Ljava/lang/String;"
                }
                // Morphe 2.7 also decodes cards without a description from the lockup.
                val fallback = code.indices.filter { code[it].ref().toString() == lockup }
                if (fallback.isNotEmpty()) {
                    val i = fallback.singleOrNull() ?: fail("Ambiguous lockup reader")
                    if (method.name != "extractFlyoutIdFromObject" || i+2 !in stores ||
                        code[i+1].opcode != Opcode.MOVE_RESULT_OBJECT ||
                        (code[i+1] as OneRegisterInstruction).registerA != (code[i+2] as OneRegisterInstruction).registerA
                    ) fail("Unrecognized lockup ID store")
                }
                writes[method.name] = stores.size - fallback.size
                stores.forEach {
                    val r = (code[it] as OneRegisterInstruction).registerA
                    method.addInstruction(it+1,"invoke-static/range {v$r .. v$r}, $UI->card(Ljava/lang/String;)V")
                }
            }
            if (writes != mapOf("extractFlyoutIdFromObject" to 1, "setFlyoutVideoId" to 1)) fail("Unrecognized card and history ID stores")
        }

        installSettingsHook(entry(SETTINGS,"initialize()V"))
        entry("${YT}addon/AddOnManager;","registerAddOns()V")
            .addInstruction(0,"invoke-static {}, $RUN->register()V")
        val info = "${YT}patches/VideoInformation;"
        entry(info,"getLoadedVideoId()Ljava/lang/String;")
        entry(info,"localPlaybackTime()J")
        entry(info,"getVideoLength()J")
        entry(info,"isLiveStream()Z")
        entry(info,"seekTo(J)Z")
        entry(info,"updatePlaybackSpeedValue(F)Z").addInstruction(0,"invoke-static {}, $RUN->refreshSoon()V")
        entry(info,"setVideoId(Ljava/lang/String;)V")
            .addInstruction(0,"invoke-static/range {p0 .. p0}, $RUN->loading(Ljava/lang/String;)V")

        Renderer.method.apply {
            val code = implementation!!.instructions.toList()
            val i = code.indices.singleOrNull { code[it].opcode == Opcode.IPUT_OBJECT &&
                (code[it].ref() as? FieldReference)?.type == "Landroid/view/View;" }
                ?: fail("Could not isolate the video renderer")
            val r = (code[i] as TwoRegisterInstruction).registerA
            addInstruction(i+1,"invoke-static/range {v$r .. v$r}, $RUN->attach(Landroid/view/View;)V")
        }

        // The relative seek path delegates to this same absolute method.
        val controller = Controller.classDef
        val seekRef = controller.methods.singleOrNull { it.name == "patch_seekTo" }
            ?.implementation?.instructions?.mapNotNull { it.ref() as? MethodReference }
            ?.singleOrNull { it.definingClass == controller.type && it.parameterTypes.firstOrNull().toString() == "J" }
            ?: fail("Missing local seek bridge")
        controller.methods.single { it.toString() == seekRef.toString() }
            .addInstruction(0,"invoke-static/range {p1 .. p2}, $RUN->seek(J)V")

        // Match the native track geometry, not a screen width or a hard-coded obfuscated field.
        // Seekbar patches may replace Canvas.drawCircle with a static custom-thumb call.
        entry(TimeBar.classDef.type,"onDraw(Landroid/graphics/Canvas;)V").apply {
            val code = implementation!!.instructions.toList()
            val thumb = code.indexOfLast {
                val call = it.ref() as? MethodReference
                call?.name == "drawCircle" && it is FiveRegisterInstruction && it.registerCount == 5
            }
            if (thumb < 0) fail("Missing seekbar thumb")
            val circle = code[thumb] as FiveRegisterInstruction
            val rect = "Landroid/graphics/Rect;"
            val geometry = (4 until thumb).singleOrNull { i ->
                if (code[i].ref().toString() != "$rect->set(IIII)V") return@singleOrNull false
                val set = code[i] as? FiveRegisterInstruction ?: return@singleOrNull false
                val field = code[i-4] as? TwoRegisterInstruction ?: return@singleOrNull false
                val track = code[i-4].ref() as? FieldReference ?: return@singleOrNull false
                code[i-4].opcode == Opcode.IGET_OBJECT && field.registerA == set.registerC &&
                    track.definingClass == definingClass && track.type == rect &&
                    code[i-2].ref().toString() == "$rect->left:I" &&
                    code[i-1].ref().toString() == "$rect->right:I"
            } ?: fail("Unrecognized seekbar bounds")
            val owner = (code[geometry-4] as TwoRegisterInstruction).registerB
            val bounds = (code[geometry] as FiveRegisterInstruction).registerC
            val shared = code.any { (it.ref() as? MethodReference)?.name == "drawSegmentTimeBars" }
            val draw = if (shared) "drawSharedMarkers" else "drawMarkers"
            val markers = "Lfr/nesquik/visual/Markers;"
            addInstruction(thumb,"invoke-static {v${circle.registerC}, v${circle.registerE}}, $markers->$draw(Landroid/graphics/Canvas;F)V")
            addInstruction(geometry+1,"invoke-static {v$owner, v$bounds}, $markers->recordTrack(Landroid/view/View;$rect)V")
        }

        // Preserve the host's decision on every other video.
        val previews = "${YT}patches/SeekbarThumbnailPreviewPatch;"
        for ((type, signature) in listOf(previews to "disableBigBoardUpdate()Z",
            "${YT}patches/DisablePreciseSeekingGesturePatch;" to "isGestureDisabled()Z")) {
            entry(type,signature).addInstructionsWithLabels(0, """
                invoke-static {}, $RUN->guardPreview()Z
                move-result v0
                if-eqz v0, :ordinary
                return v0
                :ordinary
                nop
            """)
        }
        entry(previews,"setFineScrubbingPreviewBitmap(Landroid/graphics/Bitmap;)V").apply {
            addInstruction(0,"invoke-static/range {p0 .. p0}, $RUN->preview(Landroid/graphics/Bitmap;)Landroid/graphics/Bitmap;")
            addInstruction(1,"move-result-object p0")
        }
        val inline = "${YT}patches/LoadVideoPatch\$InlinePlaybackInterface;"
        entry("${YT}patches/LoadVideoPatch;","initializeInlinePlayback($inline)V")
            .addInstruction(0,"invoke-static/range {p0 .. p0}, $RUN->inline($inline)V")
    }
}
