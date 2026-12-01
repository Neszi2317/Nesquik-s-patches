package local.reddit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference

private const val UI = "Llocal/reddit/filter/PermanentHideUi;"
private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val LIST = "Ljava/util/List;"
private const val LINK = "Lcom/reddit/domain/model/Link;"
private const val ITEM = "Lcom/reddit/sharing/actions/ActionItem;"
private const val SHEET = "Lcom/reddit/sharing/actions/ActionSheet;"
private const val ICON = "Lcom/reddit/ui/compose/icons/IconEnum;"
private const val TRIGGER = "Lcom/reddit/sharing/SharingNavigator\$ShareTrigger;"
private const val SHARE_SOURCE = "Lcom/reddit/sharing/custom/model/ShareEntryPoint;"
private const val HANDLER = "Lcom/reddit/sharing/actions/handler/a;"
private const val ACTION_EVENT = "Lva0;"
private const val DISMISS = "Llng;->W0(Llng;)V"
private const val FEED_MODEL = "Lcej;"
private const val RENDER_ROW = "Lnac;"
private const val PERSISTENT_LIST = "Lp7q;"
private const val FEED_STATE = "Lbsj;"
private const val LOADED_FEED = "Lyrj;"
private const val FEED_ROWS = "$LOADED_FEED->a:$PERSISTENT_LIST"
private const val COPY_FEED = "$LOADED_FEED->b($LOADED_FEED$PERSISTENT_LIST" + "Lxrj;I)$LOADED_FEED"
private const val NATIVE_RENDER = "$RENDER_ROW->c(Lqbj;Lzac;I)V"
private const val COMPOSE_FACTORY = "Landroidx/compose/runtime/g;->j($OBJECT)Ly0z;"
private const val PERSISTENT_COPY = "Lhee;->e0(Ljava/lang/Iterable;)$PERSISTENT_LIST"

private fun Method.code() = implementation?.instructions?.toList().orEmpty()
private fun Method.params() = parameterTypes.map(CharSequence::toString)
private fun Method.refersTo(ref: String) = code().any { (it as? ReferenceInstruction)?.reference.toString() == ref }
private fun <T> List<T>.one(site: String): T = singleOrNull()
    ?: throw PatchException("Reddit permanent hide: expected one $site, got $size")
private fun requireSite(valid: Boolean, site: String) {
    if (!valid) throw PatchException("Reddit permanent hide: changed $site")
}
private fun MutableMethod.replaceBody(smali: String) {
    removeInstructions(code().size)
    addInstructions(0, smali.trimIndent())
}

@Suppress("unused")
val redditPermanentlyHidePosts = bytecodePatch(
    name = "Reddit: Permanently Hide Posts",
    description = "Adds a local hide action to post menus. Manage the hidden post IDs in Reddit's content filter settings.",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "Reddit", packageName = "com.reddit.frontpage",
        targets = listOf(AppTarget(version = "2026.48.0", isExperimental = true)),
    ))
    dependsOn(contentFiltersPatch)
    execute {
        requireSite(packageMetadata.versionName == "2026.48.0", "Reddit version")
        val config = mutableClassDefBy("Llocal/reddit/filter/BundledConfig;")
        config.methods.filter { it.name == "permanentHideEnabled" && it.returnType == "Z" }
            .one("feature flag").replaceBody("const/4 v0, 0x1\nreturn v0")
        val ui = mutableClassDefBy(UI)
        fun bridge(name: String, body: String) = ui.methods.filter { it.name == name }.one("$name bridge").replaceBody(body)

        val item = classDefBy(ITEM)
        val itemParams = listOf("I", "I", STRING, STRING, "Ljava/lang/Integer;", ICON,
            "Z", "Z", "Z", "Z", LIST, "I", "Landroid/os/Bundle;", "Z", "Z", STRING, STRING)
        requireSite(item.methods.any { it.name == "<init>" && it.params() == itemParams && AccessFlags.PUBLIC.isSet(it.accessFlags) }, "ActionItem constructor")
        requireSite(item.fields.any { it.name == "a" && it.type == "I" && AccessFlags.PUBLIC.isSet(it.accessFlags) } &&
            item.fields.any { it.name == "B" && it.type == "Landroid/os/Bundle;" && AccessFlags.PUBLIC.isSet(it.accessFlags) }, "ActionItem ID and extras")
        requireSite(classDefBy(ICON).methods.any { it.name == "<clinit>" && it.refersTo("HideFilled") }, "native eye icon")
        requireSite(classDefBy(LINK).methods.any { it.name == "getKindWithId" && it.params().isEmpty() && it.returnType == STRING }, "Link identifier")
        val navigator = Fingerprint(
            parameters = listOf("Landroid/content/Context;", "L", LINK, LIST, SHARE_SOURCE, TRIGGER, "Lcom/reddit/listing/common/ListingType;"),
            returnType = "V",
            custom = { method, _ -> method.refersTo("$LINK->getKindWithId()$STRING") && method.code().any {
                (it as? ReferenceInstruction)?.reference.toString().endsWith(")$SHEET")
            } },
        ).matchAll().one("native post actions navigator").method
        navigator.addInstructions(0, """
            invoke-static/range {p3 .. p4}, $UI->addMenuItem($OBJECT$LIST)$LIST
            move-result-object p4
        """.trimIndent())

        // The recommendation menu uses a post fullname directly, without a ShareablePostData object.
        val recommendation = "Lcom/reddit/onboardingfeedscomponents/communityrecommendation/impl/feed/actions/OnCustomElementOverflowMenuOpenedEventHandler\$setupAndShowActionSheet\$1;"
        val event = "Lcom/reddit/onboardingfeedscomponents/communityrecommendation/impl/feed/events/OnCustomElementOverflowMenuOpened;"
        requireSite(classDefBy(event).methods.any { it.refersTo("OnCustomElementOverflowMenuOpened(linkKindWithId=") }, "recommendation post event")
        val recommendationMethod = mutableClassDefBy(recommendation).methods.filter { it.name == "invokeSuspend" }.one("recommendation menu")
        val recommendationCode = recommendationMethod.code()
        val recommendationRead = recommendationCode.indices.filter { index ->
            (recommendationCode[index] as? ReferenceInstruction)?.reference.toString() == "$recommendation->\$event:$event" &&
                (recommendationCode.getOrNull(index + 1) as? ReferenceInstruction)?.reference.toString() ==
                "$event->d:Lcom/reddit/feeds/ui/OverflowMenuTrigger;"
        }.one("recommendation menu event read")
        val rowListCall = recommendationCode.filterIsInstance<RegisterRangeInstruction>().filter {
            (it as? ReferenceInstruction)?.reference.toString().contains("\$showCustomFeedElementActionSheet\$2;-><init>")
        }.one("recommendation sheet continuation")
        val actionsRegister = rowListCall.startRegister + 4
        val eventRegister = (recommendationCode[recommendationRead] as TwoRegisterInstruction).registerA
        requireSite(eventRegister == 2 && actionsRegister == 13, "recommendation menu register layout")
        recommendationMethod.addInstructions(recommendationRead + 1, """
            iget-object v6, v$eventRegister, $event->a:$STRING
            invoke-static {v6, v$actionsRegister}, $UI->addMenuItemForFullname($STRING$LIST)$LIST
            move-result-object v$actionsRegister
        """.trimIndent())

        val click = mutableClassDefBy(HANDLER).methods.filter {
            it.params().firstOrNull() == ACTION_EVENT && it.refersTo(DISMISS) && it.refersTo("$ITEM->a:I")
        }.one("native action selection")
        val clickCode = click.code()
        val clickedItem = clickCode.indices.filter { index ->
            (clickCode[index] as? ReferenceInstruction)?.reference.toString() == "$ACTION_EVENT->a:$ITEM" &&
                (clickCode.getOrNull(index + 1) as? ReferenceInstruction)?.reference.toString() == "$ITEM->a:I"
        }.one("selected ActionItem")
        val selected = clickCode[clickedItem] as TwoRegisterInstruction
        val sheetRead = clickCode.filter { (it as? ReferenceInstruction)?.reference.toString() == "$HANDLER->b:Llng;" }
            .one("action sheet object") as TwoRegisterInstruction
        val itemRegister = selected.registerA
        val sheetRegister = sheetRead.registerA
        requireSite(itemRegister == 14 && sheetRegister == 3, "action handler registers")
        click.addInstructionsWithLabels(clickedItem + 1, """
            invoke-static {v$itemRegister}, $UI->handleMenuItem($OBJECT)Z
            move-result v$itemRegister
            if-nez v$itemRegister, :local_action
            iget-object v$itemRegister, v${selected.registerB}, $ACTION_EVENT->a:$ITEM
            goto :native_action
            :local_action
            invoke-static {v$sheetRegister}, $DISMISS
            sget-object v$itemRegister, Lkotlin/Unit;->a:Lkotlin/Unit;
            return-object v$itemRegister
        """.trimIndent(), ExternalLabel("native_action", clickCode[clickedItem + 1]))

        requireSite(classDefBy("Landroidx/compose/runtime/g;").methods.any {
            it.toString() == COMPOSE_FACTORY && it.refersTo("Landroidx/compose/runtime/ParcelableSnapshotMutableState;")
        }, "Compose snapshot state factory")
        requireSite(classDefBy("Lhee;").methods.any { it.toString() == PERSISTENT_COPY } &&
            classDefBy(RENDER_ROW).methods.any { it.toString() == NATIVE_RENDER } &&
            classDefBy(RENDER_ROW).methods.any { it.toString() == "$RENDER_ROW->b()$STRING" }, "native immutable rows")
        bridge("newRevision", """
            const/4 v0, 0x0
            invoke-static {v0}, $COMPOSE_FACTORY
            move-result-object v0
            return-object v0
        """)
        bridge("readRevision", """
            check-cast p0, Lz4i0;
            invoke-interface {p0}, Lz4i0;->getValue()$OBJECT
            return-void
        """)
        bridge("writeRevision", """
            check-cast p0, Ly0z;
            invoke-interface {p0, p1}, Ly0z;->setValue($OBJECT)V
            return-void
        """)
        bridge("renderKey", """
            check-cast p0, $RENDER_ROW
            invoke-interface {p0}, $RENDER_ROW->b()$STRING
            move-result-object p0
            return-object p0
        """)
        bridge("persistentList", """
            invoke-static {p0}, $PERSISTENT_COPY
            move-result-object p0
            return-object p0
        """)

        val converter = Fingerprint(strings = listOf("FeedConverter.convert("), parameters = listOf(FEED_MODEL), returnType = RENDER_ROW).method
        requireSite(converter.refersTo("Llocal/reddit/filter/RedditContentFilter;->hideFeedPost($OBJECT)Z"), "shared filter dependency")
        val converterClass = mutableClassDefBy(converter.definingClass)
        val originalName = "neszi_originalFeedConversion"
        val original = ImmutableMethod(converter.definingClass, originalName, converter.parameters, RENDER_ROW,
            AccessFlags.PRIVATE.value, null, null, converter.implementation).toMutable()
        val wrapper = ImmutableMethod(converter.definingClass, converter.name, converter.parameters, converter.returnType,
            converter.accessFlags, converter.annotations, converter.hiddenApiRestrictions, MutableMethodImplementation(3)).toMutable()
        wrapper.addInstructions(0, """
            invoke-direct {p0, p1}, ${converter.definingClass}->$originalName($FEED_MODEL)$RENDER_ROW
            move-result-object v0
            invoke-static {p1, v0}, $UI->registerRow($OBJECT$OBJECT)V
            return-object v0
        """.trimIndent())
        converterClass.methods.remove(converter)
        converterClass.methods.add(original)
        converterClass.methods.add(wrapper)

        // Project the whole loaded state once, before consumers derive their lazy-list keys and indices.
        val loadedFeed = classDefBy(LOADED_FEED)
        requireSite(loadedFeed.methods.any { it.refersTo("Feed(sections=") } &&
            loadedFeed.fields.any { it.toString() == FEED_ROWS } &&
            loadedFeed.methods.any { it.toString() == COPY_FEED }, "feed view-state copy")
        val project = ImmutableMethod(converter.definingClass, "neszi_projectLoadedFeed",
            listOf(ImmutableMethodParameter(FEED_STATE, null, null)), FEED_STATE,
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value, null, null, MutableMethodImplementation(5)).toMutable()
        project.addInstructionsWithLabels(0, """
            instance-of v0, p0, $LOADED_FEED
            if-eqz v0, :done
            check-cast p0, $LOADED_FEED
            iget-object v0, p0, $FEED_ROWS
            invoke-static {v0}, $UI->projectRows($LIST)$LIST
            move-result-object v1
            if-eq v0, v1, :done
            check-cast v1, $PERSISTENT_LIST
            const/4 v2, 0x0
            const/16 v3, 0x864
            invoke-static {p0, v1, v2, v3}, $COPY_FEED
            move-result-object p0
            :done
            return-object p0
        """.trimIndent())
        // 0x864 preserves the loading flag, anchor, load-state and trailing row in the native copy.
        converterClass.methods.add(project)
        val feed = Fingerprint(strings = listOf("Feed.ViewModel.createViewState"), returnType = FEED_STATE).method
        val feedCode = feed.code()
        val feedReturn = feedCode.indices.filter { feedCode[it].opcode == Opcode.RETURN_OBJECT }.one("loaded feed return")
        val feedRegister = (feedCode[feedReturn] as OneRegisterInstruction).registerA
        feed.addInstructions(feedReturn, """
            invoke-static/range {v$feedRegister .. v$feedRegister}, ${converter.definingClass}->${project.name}($FEED_STATE)$FEED_STATE
            move-result-object v$feedRegister
        """.trimIndent())

        // Nested cards and independent Compose surfaces also draw through the feed row interface.
        // Their argument registers and original render calls are preserved by a typed bridge.
        val bridgeParams = listOf(RENDER_ROW, "Lqbj;", "Lzac;", "I")
        val render = ImmutableMethod(converter.definingClass, "neszi_renderVisibleRow",
            bridgeParams.map { ImmutableMethodParameter(it, null, null) },
            "V", AccessFlags.PUBLIC.value or AccessFlags.STATIC.value, null, null, MutableMethodImplementation(5)).toMutable()
        render.addInstructionsWithLabels(0, """
            invoke-static {p0}, $UI->hideRow($OBJECT)Z
            move-result v0
            if-nez v0, :done
            invoke-interface {p0, p1, p2, p3}, $NATIVE_RENDER
            :done
            return-void
        """.trimIndent())
        val bridgeRef = ImmutableMethodReference(converter.definingClass, render.name, bridgeParams, "V")
        val renderUsers = Fingerprint(custom = { method, _ -> method.refersTo(NATIVE_RENDER) }).matchAll()
        requireSite(renderUsers.isNotEmpty(), "feed row render call sites")
        var renderCalls = 0
        for (match in renderUsers) {
            val method = match.method
            for ((index, instruction) in method.code().withIndex()) {
                if ((instruction as? ReferenceInstruction)?.reference.toString() != NATIVE_RENDER) continue
                val replacement = when (instruction) {
                    is FiveRegisterInstruction -> BuilderInstruction35c(Opcode.INVOKE_STATIC,
                        instruction.registerCount, instruction.registerC, instruction.registerD, instruction.registerE,
                        instruction.registerF, instruction.registerG, bridgeRef)
                    is RegisterRangeInstruction -> BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,
                        instruction.startRegister, instruction.registerCount, bridgeRef)
                    else -> throw PatchException("Unsupported Reddit feed renderer instruction: ${instruction.opcode}")
                }
                method.implementation!!.replaceInstruction(index, replacement)
                renderCalls++
            }
        }
        converterClass.methods.add(render)
        println("Reddit permanent hide: native menus, local selection, reactive view-state projection, $renderCalls row render calls")
    }
}
