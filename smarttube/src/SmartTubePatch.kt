package fr.nesquik.tv.patch

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

private const val ROOT = "Lcom/liskovsoft/smartyoutubetv2/"
private const val COMMON = "${ROOT}common/"
private const val PLAYER = "${ROOT}tv/ui/playback/PlaybackFragment;"
private const val CTRL = "${COMMON}exoplayer/controller/ExoPlayerController;"
private const val VIDEO = "${COMMON}app/models/data/Video;"
private const val DIALOG = "${COMMON}app/presenters/AppDialogPresenter;"
private const val MENU = "${COMMON}app/presenters/dialogs/menu/VideoMenuPresenter;"
private const val EXO = "Lcom/google/android/exoplayer2/SimpleExoPlayer;"
private const val MASK = "Lfr/nesquik/tv/Mask;"

@Suppress("unused")
val smartTubeSegments = bytecodePatch(
    name = "SmartTube Visual Segments",
    description = "Masques, sauts, réglage des zones en lecture et sous-titres arrondis.",
    default = false
) {
    compatibleWith(Compatibility(name = "SmartTube", packageName = "org.smarttube.stable",
        apkFileType = ApkFileType.APK, appIconColor = 0xD9232E,
        targets = listOf("32.97","32.80","32.71").map { AppTarget(version = it, minSdk = 21) }))
    extendWith("extensions/smarttube-segments.dex")

    finalize {
        fun fail(why: String): Nothing = throw PatchException("SmartTube layout changed: $why")
        fun type(name: String) = mutableClassDefByOrNull(name) ?: fail(name)
        fun method(owner: String, sig: String) = type(owner).methods.singleOrNull {
            it.toString() == "$owner->$sig" && it.implementation != null
        } ?: fail(sig)
        fun field(owner: String, sig: String) {
            if (type(owner).fields.none { it.toString() == "$owner->$sig" }) fail(sig)
        }
        fun anchor(owner: String, sig: String, ref: String): Int {
            val ins = method(owner,sig).implementation!!.instructions.toList()
            return ins.indices.singleOrNull {
                (ins[it] as? ReferenceInstruction)?.reference.toString() == ref
            } ?: fail("$sig / $ref")
        }
        field(MENU,"mVideo:$VIDEO")
        field(MENU,"mDialogPresenter:$DIALOG")
        field(VIDEO,"videoId:Ljava/lang/String;")
        field(PLAYER,"mPlayer:$EXO")
        method(PLAYER,"getVideo()$VIDEO")
        method("${ROOT}tv/ui/playback/mod/surface/SurfacePlaybackFragment;","getSurfaceView()Landroid/view/View;")
        val ui = "${COMMON}app/models/playback/ui/"
        method(DIALOG,"appendSingleButton(${ui}OptionItem;)V")
        method("${ui}UiOptionItem;","from(Ljava/lang/CharSequence;Ljava/lang/CharSequence;${ui}OptionCallback;)${ui}OptionItem;")
        for (flow in listOf("Signed","Unsigned"))
            anchor(MENU,"prepareAndShowDialog$flow()V","$MENU->appendReturnToBackgroundVideoButton()V")
        method(MENU,"appendReturnToBackgroundVideoButton()V").apply {
            if (implementation!!.registerCount !in 3..16) fail("menu registers")
            addInstructions(0, """
                iget-object v0, p0, $MENU->mDialogPresenter:$DIALOG
                iget-object v1, p0, $MENU->mVideo:$VIDEO
                invoke-static {v0, v1}, Lfr/nesquik/tv/Editor;->append($DIALOG$VIDEO)V
            """)
        }
        // Open the video editor from the HQ panel before the native category list.
        val base = "${COMMON}app/models/playback/BasePlayerController;"
        val hq = "${COMMON}app/models/playback/controllers/HQDialogController;"
        val panel = "onHighQualityClicked()V"
        val quality = anchor(hq,panel,"$hq->addQualityCategories()V")
        field(hq,"mAppDialogPresenter:$DIALOG")
        method(base,"getVideo()$VIDEO")
        method(DIALOG,"closeDialog()V")
        anchor(hq,panel,"$DIALOG->showDialog(Ljava/lang/CharSequence;Ljava/lang/Runnable;)V")
        method(hq,panel).apply {
            if(implementation!!.registerCount !in 3..16 || quality!=1 ||
                anchor(hq,panel,"$hq->fitVideoIntoDialog()V")!=0) fail("playback menu")
            addInstructions(quality, """
                invoke-virtual {p0}, $base->getVideo()$VIDEO
                move-result-object v1
                iget-object v0, p0, $hq->mAppDialogPresenter:$DIALOG
                invoke-static {v0, v1}, Lfr/nesquik/tv/Editor;->appendPlayer($DIALOG$VIDEO)V
            """)
        }
        // Keep ExoPlayer's text, positioning, spans and bitmap renderer intact.
        val painter = "Lcom/google/android/exoplayer2/ui/SubtitlePainter;"
        val span = "Lcom/liskovsoft/sharedutils/misc/PaddingBackgroundColorSpan;"
        val caption = "Lfr/nesquik/tv/CaptionCorners;"
        val canvas = "Landroid/graphics/Canvas;"
        val paintType = "Landroid/graphics/Paint;"
        val line = "drawBackground($canvas${paintType}IIIIILjava/lang/CharSequence;III)V"
        anchor(painter,"setupTextLayout()V","$span-><init>(I)V")
        val rectangle = "Landroid/graphics/Rect;"
        val lineIndex = anchor(span,line,"$canvas->drawRect($rectangle$paintType)V")
        method(span,line).apply {
            val call=implementation!!.instructions.elementAt(lineIndex) as? FiveRegisterInstruction ?: fail("line registers")
            if(call.opcode!=Opcode.INVOKE_VIRTUAL || call.registerCount!=3)fail("line draw")
            replaceInstruction(lineIndex,
                "invoke-static {v${call.registerC}, v${call.registerD}, v${call.registerE}}, $caption->line($canvas$rectangle$paintType)V")
        }
        val textLayout="drawTextLayout($canvas)V"
        val windowIndex=anchor(painter,textLayout,"$canvas->drawRect(FFFF$paintType)V")
        method(painter,textLayout).apply {
            val call=implementation!!.instructions.elementAt(windowIndex) as? RegisterRangeInstruction ?: fail("window registers")
            if(call.opcode!=Opcode.INVOKE_VIRTUAL_RANGE || call.registerCount!=6)fail("window draw")
            replaceInstruction(windowIndex,
                "invoke-static/range {v${call.startRegister} .. v${call.startRegister+5}}, $caption->rounded(${canvas}FFFF$paintType)V")
        }

        val created = anchor(PLAYER,"createPlayer()V","$CTRL->setPlayer($EXO)V")
        method(PLAYER,"createPlayer()V").apply {
            if (implementation!!.registerCount !in 2..16 ||
                implementation!!.instructions.elementAt(created+1).opcode != Opcode.RETURN_VOID) fail("player registers")
            addInstructions(created+1, """
                iget-object v0, p0, $PLAYER->mPlayer:$EXO
                invoke-static {p0, v0}, $MASK->attach($PLAYER$EXO)V
            """)
        }
        method(PLAYER,"destroyPlayerObjects()V").addInstruction(0,"invoke-static/range {p0 .. p0}, $MASK->detach($PLAYER)V")
        val changed = anchor(PLAYER,"setVideo($VIDEO)V","$CTRL->setVideo($VIDEO)V")
        method(PLAYER,"setVideo($VIDEO)V").addInstruction(changed+1,"invoke-static/range {p0 .. p1}, $MASK->video($PLAYER$VIDEO)V")
        method(CTRL,"setPositionMs(J)V").addInstruction(0,"invoke-static/range {p1 .. p2}, $MASK->seek(J)V")
        for (event in listOf("onPositionDiscontinuity(I)V","onPlayerStateChanged(ZI)V","onSeekProcessed()V",
                "onPlaybackParametersChanged(Lcom/google/android/exoplayer2/PlaybackParameters;)V"))
            method(CTRL,event).addInstruction(0,"invoke-static {}, $MASK->event()V")

        // The knob is loaded after SponsorBlock rectangles. v3 is overwritten with
        // the knob paint before any use. Avoid altering the native segment list.
        val bar = "${ROOT}tv/ui/mod/leanback/misc/SeekBar;"
        val draw = "onDraw(Landroid/graphics/Canvas;)V"
        val track = "$bar->mBackgroundRect:Landroid/graphics/RectF;"
        val knob = anchor(bar,draw,"$bar->mKnobx:I")
        val paint = anchor(bar,draw,"$bar->mKnobPaint:Landroid/graphics/Paint;")
        anchor(bar,draw,track)
        method(PLAYER,"setPositionMs(J)V")
        method(bar,draw).apply {
            val code = implementation!!.instructions.toList()
            if (implementation!!.registerCount != 6 || paint != knob+6 ||
                code.subList(knob,paint+1).map { it.opcode } != listOf(Opcode.IGET,Opcode.INT_TO_FLOAT,
                    Opcode.INVOKE_VIRTUAL,Opcode.MOVE_RESULT,Opcode.DIV_INT_LIT8,Opcode.INT_TO_FLOAT,Opcode.IGET_OBJECT) ||
                (code[paint] as com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction).registerA != 3)
                fail("progress bar registers")
            addInstructions(knob+1, """
                iget-object v3, p0, $track
                invoke-static {p0, p1, v3}, $MASK->markers(Landroid/view/View;Landroid/graphics/Canvas;Landroid/graphics/RectF;)V
            """)
        }

        val provider = "${ROOT}tv/ui/playback/previewtimebar/StoryboardSeekDataProvider;"
        val bitmap = "Landroid/graphics/Bitmap;"
        val callback = "Landroidx/leanback/widget/PlaybackSeekDataProvider\$ResultCallback;"
        val delivery = type(provider).methods.singleOrNull {
            it.accessFlags and 8 != 0 && it.parameterTypes.joinToString("") == "${callback}I$bitmap" &&
                it.implementation?.instructions?.any { ins ->
                    (ins as? ReferenceInstruction)?.reference.toString() == "$callback->onThumbnailLoaded(${bitmap}I)V"
                } == true
        } ?: fail("storyboard callback")
        delivery.addInstructions(0,"""
            invoke-static/range {p2 .. p2}, $MASK->thumbnail($bitmap)$bitmap
            move-result-object p2
        """)
    }
}
