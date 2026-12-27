package fr.nesquik.patch.playlistdate

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

private const val OFFICIAL = "Lapp/morphe/extension/youtube/patches/PlaylistSearchPatch;"
private const val DIALOG = "Lapp/morphe/extension/youtube/patches/utils/SearchDialog;"
private const val HELPER = "Lfr/nesquik/playlistdate/PlaylistDateDialog;"
private const val EVENTS = "Lfr/nesquik/playlistdate/WatchLaterEvents;"
private const val REQUEST_CLASSES = "Lapp/morphe/extension/youtube/patches/utils/requests/"

private object PlaylistActionBar : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    filters = listOf(string("Unhandled menu item %s"), opcode(Opcode.RETURN_VOID)),
)

private val dialogArguments = listOf(
    "Landroid/content/Context;", "Ljava/lang/String;", "Ljava/util/function/Consumer;",
)

private data class PlaylistEditSchema(
    val completionClass: String,
    val callbackRequest: String,
    val request: String,
    val action: String,
    val response: String,
    val result: String,
    val addedVideo: String,
    val repeatedField: String,
    val completionMethod: String = "n",
    val copiesResponseToLocal: Boolean = false,
)

@Suppress("unused")
val playlistDateFilter = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter", "21.30.216", "2.4.0-dev.9",
    PlaylistEditSchema("Lalcm;", "Laksp;", "Lbfpk;", "Lbjbp;", "Lbfpl;", "Lbfpo;", "Lbfpp;", "Lbadh;"),
)

@Suppress("unused")
val playlistDateFilter2147483 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.47.483)", "21.47.483", "2.4.0-dev.12",
    PlaylistEditSchema("Lalyr;", "Lalos;", "Lbhsv;", "Lbljr;", "Lbhsw;", "Lbhsz;", "Lbhta;", "Lbcch;"),
)

@Suppress("unused")
val playlistDateFilter2149124 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.49.124)", "21.49.124", "2.6.0-dev.2",
    PlaylistEditSchema("Lamrx;", "Lamhr;", "Lbivx;", "Lbmng;", "Lbivy;", "Lbiwb;", "Lbiwc;", "Lbdef;", "o"),
)

@Suppress("unused")
val playlistDateFilter2149128 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.49.128)", "21.49.128", "2.7.0-dev.1 or 2.6.0-dev.12",
    PlaylistEditSchema("Lamrx;", "Lamhr;", "Lbivx;", "Lbmng;", "Lbivy;", "Lbiwb;", "Lbiwc;", "Lbdef;", "o"),
)

@Suppress("unused")
val playlistDateFilter2150522 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.50.522)", "21.50.522", "2.7.0-dev.5",
    PlaylistEditSchema("Lanic;", "Lamxo;", "Lbjub;", "Lbnlo;", "Lbjuc;", "Lbjuf;", "Lbjug;", "Lbecd;", "o", true),
)

@Suppress("unused")
val playlistDateFilter2150523 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.50.523)", "21.50.523", "2.7.0-dev.6",
    PlaylistEditSchema("Lanic;", "Lamxo;", "Lbjub;", "Lbnlo;", "Lbjuc;", "Lbjuf;", "Lbjug;", "Lbecd;", "o", true),
)

@Suppress("unused")
val playlistDateFilter2150524 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.50.524)", "21.50.524", "2.7.0-dev.9 or 2.8.0-dev.3",
    PlaylistEditSchema("Lanic;", "Lamxo;", "Lbjub;", "Lbnlo;", "Lbjuc;", "Lbjuf;", "Lbjug;", "Lbecd;", "o", true),
)

@Suppress("unused")
val playlistDateFilter2151370 = playlistDateFilterPatch(
    "YouTube: Playlist Search & Date Filter (21.51.370)", "21.51.370", "2.9.0-dev.3",
    PlaylistEditSchema("Lanms;", "Lancl;", "Lbjzu;", "Lbnro;", "Lbjzv;", "Lbjzy;", "Lbjzz;", "Lbehr;", "o", false),
)

private fun playlistDateFilterPatch(
    name: String,
    version: String,
    officialVersion: String,
    edit: PlaylistEditSchema,
) = bytecodePatch(
    name = name,
    description = "Adds publication and Watch later addition-date filters to the official Playlist search dialog. " +
        "Imports Takeout dates and records confirmed Watch later additions locally. Select official Playlist search ($officialVersion).",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "YouTube",
        packageName = "com.google.android.youtube",
        apkFileType = ApkFileType.APK,
        appIconColor = 0xFF0033,
        targets = listOf(AppTarget(version = version, minSdk = 29, isExperimental = version in setOf("21.49.124", "21.49.128", "21.50.522", "21.50.523", "21.50.524", "21.51.370"))),
    ))

    extendWith("extensions/nesquik-playlist-date.dex")

    finalize {
        if (packageMetadata.versionName != version) return@finalize

        val actionBar = PlaylistActionBar.method.implementation!!.instructions
        val officialIsEnabled = actionBar.any {
            val method = (it as? ReferenceInstruction)?.reference as? MethodReference
            method?.definingClass == OFFICIAL && method.name == "addSearchMenuItem"
        }
        if (!officialIsEnabled) {
            throw PatchException("Select the official Morphe Playlist search patch ($officialVersion).")
        }

        val official = mutableClassDefBy(OFFICIAL)
        if (version != "21.30.216") {
            val addMenuItem = official.methods.single { it.name == "addSearchMenuItem" }
            val menuInstructions = addMenuItem.implementation!!.instructions
            val showAsActionIndex = menuInstructions.indices.singleOrNull {
                menuInstructions[it].calls("Landroid/view/MenuItem;->setShowAsAction(I)V")
            } ?: throw PatchException("Could not locate the Playlist search button's action display policy.")
            val call = menuInstructions[showAsActionIndex] as Instruction35c

            // Some compact playlist menus omit YouTube's general search item. Morphe uses
            // it to choose the insertion order, while the browse ID controls visibility.
            val anchorIndex = menuInstructions.indices.singleOrNull { index ->
                val read = menuInstructions[index] as? OneRegisterInstruction
                val lookup = menuInstructions.getOrNull(index + 1) as? Instruction35c
                val result = menuInstructions.getOrNull(index + 2) as? OneRegisterInstruction
                val guard = menuInstructions.getOrNull(index + 3) as? OneRegisterInstruction
                read?.opcode == Opcode.SGET && (read as? ReferenceInstruction)?.reference.toString() == "$OFFICIAL->MENU_SEARCH_ID:I" &&
                    lookup?.calls("Landroid/view/Menu;->findItem(I)Landroid/view/MenuItem;") == true &&
                    lookup.registerD == read.registerA && result?.opcode == Opcode.MOVE_RESULT_OBJECT &&
                    guard?.opcode == Opcode.IF_EQZ && guard.registerA == result.registerA
            } ?: throw PatchException("Could not locate the native search item check in Playlist search.")
            val orderIndex = menuInstructions.indices.singleOrNull {
                menuInstructions[it].calls("Landroid/view/MenuItem;->getOrder()I")
            } ?: throw PatchException("Could not locate the Playlist search button's menu order.")
            val order = menuInstructions[orderIndex] as Instruction35c
            val anchor = menuInstructions[anchorIndex + 2] as OneRegisterInstruction
            if (order.registerC != anchor.registerA) {
                throw PatchException("Unexpected native search item register in Playlist search.")
            }
            addMenuItem.replaceInstruction(anchorIndex + 3, "nop")
            addMenuItem.replaceInstruction(orderIndex,
                "invoke-static { v${order.registerC} }, $HELPER->getSearchAnchorOrder(Landroid/view/MenuItem;)I")
            addMenuItem.replaceInstruction(showAsActionIndex,
                "invoke-static { v${call.registerC} }, $HELPER->keepSearchInActionBar(Landroid/view/MenuItem;)V")
        }

        val method = official.methods.single { it.name == "showSearchDialog" }
        val instructions = method.implementation!!.instructions
        val callIndex = instructions.indices.singleOrNull { index ->
            val call = instructions[index] as? Instruction35c
            val target = call?.reference as? MethodReference
            call?.opcode == Opcode.INVOKE_STATIC && target?.definingClass == DIALOG &&
                target.name == "show" && target.parameterTypes.map(CharSequence::toString) == dialogArguments
        } ?: throw PatchException("Unsupported official Playlist search dialog. Use Morphe patches $officialVersion.")

        // The original consumer captures the activity and playlist ID immediately before show().
        val show = instructions[callIndex] as Instruction35c
        val capture = instructions.getOrNull(callIndex - 1) as? Instruction35c
        val constructor = capture?.reference as? MethodReference
        if (capture?.opcode != Opcode.INVOKE_DIRECT || capture.registerCount != 3 ||
            capture.registerC != show.registerE || capture.registerD != show.registerC ||
            constructor?.name != "<init>" || constructor.parameterTypes.map(CharSequence::toString) !=
                listOf("Landroid/app/Activity;", "Ljava/lang/String;")
        ) {
            throw PatchException("Unsupported Playlist search callback. Use Morphe patches $officialVersion.")
        }
        val args = "v${show.registerC}, v${show.registerD}, v${show.registerE}, v${capture.registerE}"
        method.replaceInstruction(callIndex,
            "invoke-static { $args }, $HELPER->show(" +
                "Landroid/app/Activity;Ljava/lang/String;Ljava/util/function/Consumer;Ljava/lang/String;)V"
        )

        // The native edit handler receives a typed response after the request completes.
        // Pin the descriptor and verify the casts and fields used by the runtime reader.
        val schema = mapOf(
            edit.request to mapOf("d" to "Ljava/lang/String;", "e" to edit.repeatedField),
            edit.action to mapOf("d" to "I", "e" to "Ljava/lang/String;"),
            edit.response to mapOf("d" to "I", "j" to edit.repeatedField),
            edit.result to mapOf("b" to "I", "c" to "Ljava/lang/Object;"),
            edit.addedVideo to mapOf("c" to "Ljava/lang/String;", "d" to "Ljava/lang/String;"),
        )
        for ((type, fields) in schema) {
            val cls = classDefByOrNull(type) ?: throw PatchException("Unexpected YouTube playlist response type $type")
            if (!fields.all { (name, descriptor) -> cls.fields.any { it.name == name && it.type == descriptor } }) {
                throw PatchException("Unexpected YouTube playlist response fields in $type")
            }
        }

        val outcome = mutableClassDefByOrNull(edit.completionClass)?.methods?.singleOrNull {
            it.name == edit.completionMethod && it.parameterTypes.map(CharSequence::toString) ==
                listOf(edit.callbackRequest, "Ljava/lang/Object;") && it.returnType == "V"
        } ?: throw PatchException("Unsupported YouTube playlist edit completion for $version.")
        val nativeInstructions = outcome.implementation!!.instructions
        val responseParameter = outcome.implementation!!.registerCount - 1
        val responseCopy = if (edit.copiesResponseToLocal) {
            (nativeInstructions.firstOrNull() as? TwoRegisterInstruction)?.takeIf {
                it.opcode == Opcode.MOVE_OBJECT_FROM16 && it.registerB == responseParameter
            } ?: throw PatchException("Unexpected YouTube playlist edit response copy.")
        } else null
        val castOffset = if (responseCopy == null) 0 else 1
        val responseRegister = responseCopy?.registerA ?: responseParameter
        val responseCast = nativeInstructions.getOrNull(castOffset)
        val requestCast = nativeInstructions.getOrNull(castOffset + 6)
        if (responseCast?.opcode != Opcode.CHECK_CAST ||
            ((responseCast as? ReferenceInstruction)?.reference as? TypeReference)?.type != edit.response ||
            (responseCast as OneRegisterInstruction).registerA != responseRegister ||
            requestCast?.opcode != Opcode.CHECK_CAST ||
            ((requestCast as? ReferenceInstruction)?.reference as? TypeReference)?.type != edit.request) {
            throw PatchException("Unexpected YouTube playlist edit completion layout.")
        }
        val requestRegister = (requestCast as OneRegisterInstruction).registerA
        if (requestRegister > 15 || responseRegister > 15 || requestRegister == responseRegister) {
            throw PatchException("Unexpected YouTube playlist edit completion registers.")
        }
        outcome.addInstruction(castOffset + 7,
            "invoke-static { v$requestRegister, v$responseRegister }, " +
                "$EVENTS->nativeResponse(Ljava/lang/Object;Ljava/lang/Object;)V")

        // Morphe 2.7 routes player saves through a native command (covered above).
        // The editor is mandatory. Older extensions also have a separate WL request.
        for (name in listOf("EditPlaylistRequest", "SaveToWatchLaterRequest")) {
            val request = mutableClassDefByOrNull(REQUEST_CLASSES + name + ";")
            if (request == null && name == "SaveToWatchLaterRequest") continue
            patchMorpheWatchLaterRequest(
                request ?: throw PatchException("Missing Morphe playlist editor. Select Playlist search ($officialVersion)."),
                name, officialVersion,
            )
        }
    }
}

// Morphe 2.8 moved the edit HTTP request into PlaylistRoutes.send.
// Keep the 2.7 sendRequest path and instrument the 2.8 fetch path without
// touching unrelated route calls (move, remove, or whole-playlist actions).
internal fun patchMorpheWatchLaterRequest(request: MutableClass, name: String, officialVersion: String) {
    val old = request.methods.singleOrNull { candidate ->
        candidate.name == "sendRequest" && candidate.parameterTypes.firstOrNull() == "Ljava/lang/String;" &&
            candidate.returnType == "Lorg/json/JSONObject;"
    }
    val direct = old ?: request.methods.singleOrNull { candidate ->
        name == "EditPlaylistRequest" && candidate.name == "fetch" &&
            candidate.parameterTypes.map(CharSequence::toString) == listOf(
                "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/util/Map;",
            ) && candidate.returnType == "Ljava/lang/String;"
    } ?: throw PatchException("Unsupported Morphe Watch later response. Use $officialVersion.")

    // Snapshot the original instruction indexes before mutating.
    val instructions = direct.implementation!!.instructions.toList()
    val bodyIndex = instructions.indices.singleOrNull { index ->
        val call = instructions[index] as? Instruction35c
        call?.opcode == Opcode.INVOKE_STATIC && call.registerCount == 3 &&
            call.reference.toString() == REQUEST_CLASSES + "PlaylistRoutes;->editPlaylistBody(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)[B"
    } ?: throw PatchException("Could not locate Morphe playlist edit body in $name.")
    val body = instructions[bodyIndex] as Instruction35c
    val bodyArgs = "v${body.registerC}, v${body.registerD}, v${body.registerE}"

    if (old == null) {
        val sendDescriptor = REQUEST_CLASSES + "PlaylistRoutes;->send(Lapp/morphe/extension/shared/requests/Route\$CompiledRoute;[BLjava/util/Map;Ljava/lang/String;)Lorg/json/JSONObject;"
        val sendIndex = instructions.indices.singleOrNull { index ->
            val call = instructions[index] as? Instruction35c
            index > bodyIndex && call?.opcode == Opcode.INVOKE_STATIC && call.registerCount == 4 &&
                call.reference.toString() == sendDescriptor
        } ?: throw PatchException("Could not locate Morphe playlist edit response in $name.")
        val send = instructions[sendIndex] as Instruction35c
        val bodyResult = instructions.getOrNull(bodyIndex + 1) as? OneRegisterInstruction
        val response = instructions.getOrNull(sendIndex + 1) as? OneRegisterInstruction
        if (bodyResult?.opcode != Opcode.MOVE_RESULT_OBJECT || bodyResult.registerA != send.registerD ||
            response?.opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Unexpected Morphe playlist edit response registers in $name.")
        }
        // Record the actual JSONObject (including null on failure), before parseResponse converts it to String.
        val register = response.registerA
        direct.addInstruction(sendIndex + 2, "invoke-static/range { v$register .. v$register }, " +
            "$EVENTS->morpheResponse(Lorg/json/JSONObject;)V")
    } else {
        for (index in instructions.indices.reversed()) {
            val instruction = instructions[index]
            if (instruction.opcode != Opcode.RETURN_OBJECT) continue
            val register = (instruction as OneRegisterInstruction).registerA
            direct.replaceInstruction(index, "invoke-static/range { v$register .. v$register }, " +
                "$EVENTS->morpheResponse(Lorg/json/JSONObject;)V")
            direct.addInstruction(index + 1, "return-object v$register")
        }
    }
    direct.replaceInstruction(bodyIndex, "invoke-static { $bodyArgs }, " +
        "$EVENTS->morpheAddBody(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)[B")
}

private fun Instruction.calls(descriptor: String) = opcode == Opcode.INVOKE_INTERFACE &&
    (this as? Instruction35c)?.reference.toString() == descriptor
