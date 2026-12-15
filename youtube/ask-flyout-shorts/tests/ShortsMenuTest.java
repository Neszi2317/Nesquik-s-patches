package app.morphe.extension.youtube.patches.ask;

import static java.nio.charset.StandardCharsets.UTF_8;

import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.patches.ask.AskFlyoutMenuPatch.CommandExecutorAccess;
import app.morphe.extension.youtube.patches.ask.AskFlyoutMenuPatch.MenuItemAccess;
import app.morphe.extension.youtube.patches.ask.AskFlyoutMenuPatch.MessageAccess;
import app.morphe.extension.youtube.patches.ask.AskPanelCommand.ProtoWriter;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import app.morphe.extension.youtube.settings.Settings;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

public final class ShortsMenuTest {
    private static final String SHORT = "xYzAbc01_-9";
    private static final String OTHER = "abcdefghijk";

    public static void main(String[] args) throws Exception {
        FlyoutUtils.shorts = true;
        byte[] share = share(SHORT, false);

        Message shortMenu = new Message(menu(share));
        Message result = add(shortMenu);
        byte[] ask = field(result.data, 1);
        equal(SHORT, AskMenuItem.getVideoId(ask), "ID comes from Share, even with an unrelated pending video");
        check(!AskMenuItem.isLoading(ask), "Short row is immediately actionable");
        equal(1090L, AskPanelCommand.parse(field(field(ask, 66_441_155), 2)).getFirst().varint, "spark icon");
        equal("Résumé officiel", new String(field(field(field(field(ask, 66_441_155), 1), 1), 1), UTF_8),
                "uses the official label key");
        check(Arrays.equals(lastItem(result.data), share), "original Share row retained after the new row");
        check(add(result) == result, "idempotent on the same protobuf");
        equal(SHORT, AskMenuItem.getVideoId(field(add(new Message(menu(share(SHORT, true)))).data, 1)),
                "legacy Share endpoint and percent-encoded padding");

        Message subscriptionMenu = new Message(menu(
                sheetShare(SHORT, 48), row(73, null, false), row(159, null, false)));
        Message subscriptionResult = add(subscriptionMenu);
        equal(SHORT, AskMenuItem.getVideoId(field(subscriptionResult.data, 1)),
                "subscriptions menu with Share opening an action sheet");
        check(add(subscriptionResult) == subscriptionResult, "nested Share re-entry does not add a duplicate");
        byte[] shortIconResult = add(new Message(menu(sheetShare(SHORT, 884)))).data;
        equal(SHORT, AskMenuItem.getVideoId(lastItem(shortIconResult)), "native Shorts share icon");

        Message conflict = new Message(menu(share, sheetShare(OTHER, 100)));
        check(add(conflict) == conflict, "conflicting targets leave the menu alone");
        Message missing = new Message(menu(row(48, null, false)));
        check(add(missing) == missing, "missing native target does not use global video ID");
        Message playlistOnly = new Message(menu(share(null, false)));
        check(add(playlistOnly) == playlistOnly, "playlist-only Share is not a video");
        Message invalid = new Message(menu(share("bad id", false)));
        check(add(invalid) == invalid, "invalid ID");
        Message stockSpark = new Message(menu(row(1090, null, false), share));
        check(add(stockSpark) == stockSpark, "keep an existing native Spark row");
        Message runsCommand = new Message(concat(menu(share), scalar(19, 1)));
        check(add(runsCommand) == runsCommand, "command-only menu is never replaced");

        AskShortsSupport.recordCardId(SHORT);
        equal(SHORT, AskMenuItem.getVideoId(field(add(missing).data, 1)),
                "fallback uses the ID resolved from the clicked card in this menu");
        check(add(conflict) == conflict, "explicit Share conflict cannot use the card fallback");
        check(add(stockSpark) == stockSpark, "native Spark blocks the card fallback");
        AskShortsSupport.recordCardId(OTHER);
        check(add(missing) == missing, "IDs from different sender ancestors are ambiguous");
        AskShortsSupport.clearCardId();
        check(add(missing) == missing, "fresh menu never receives the previous video's ID");
        FlyoutUtils.shorts = false;
        AskShortsSupport.recordCardId(OTHER);
        FlyoutUtils.shorts = true;
        check(add(missing) == missing, "previous regular menu never contributes a Shorts ID");

        Settings.ASK_SUMMARIZE_FLYOUT_MENU.enabled = false;
        check(add(shortMenu) == shortMenu, "official setting disables the row");
        Settings.ASK_SUMMARIZE_FLYOUT_MENU.enabled = true;
        FlyoutUtils.shorts = false;
        check(AskShortsSupport.interceptMenu(shortMenu) == null, "ordinary menus use the upstream path");
        check(AskMenuItem.addToMenu(shortMenu.data, SHORT, "Original", false) == null,
                "ordinary share-only menu remains ineligible");
        byte[] regular = AskMenuItem.addToMenu(menu(row(59, null, false), share), OTHER, "Original", true);
        byte[] regularAsk = AskPanelCommand.parse(regular).get(1).value;
        equal(OTHER, AskMenuItem.getVideoId(regularAsk), "ordinary path still uses its own ID");
        check(AskMenuItem.isLoading(regularAsk), "ordinary live-status loading behavior retained");

        if (args.length == 0 || !args[0].equals("player")) {
            verifyNativePanelRequest(ask);
        }

        System.out.println("PASS: selected ID, Spark, localization key, ordering, nested Share, fresh card fallback, duplicate guard, malformed targets, setting and regular menus");
    }

    private static void verifyNativePanelRequest(byte[] ask) throws Exception {
        byte[] welcomeRequest = askToken(OTHER, true);
        byte[] summaryRequest = askToken(OTHER, false);
        byte[] summarySuggestion = concat(scalar(31, 268), concat(wrap(13, summaryRequest), scalar(11, 42)));
        byte[] panel = concat(text(1, "PAyouchat"), concat(wrap(6, welcomeRequest), wrap(7, summarySuggestion)));
        // Prime the same cache that a prior eligible video would populate.
        setTemplateField("templateVideoId", OTHER);
        setTemplateField("templatePanel", panel);
        try { setTemplateField("templateOfSession", true); }
        catch (NoSuchFieldException olderMorphe) { /* Older Ask uses the cached panel directly. */ }

        var command = new AtomicReference<byte[]>();
        CommandExecutorAccess executor = command::set;
        AskFlyoutMenuPatch.setCommandExecutor(executor);
        check(AskFlyoutMenuPatch.onMenuItemTapped(new Message(ask)), "native click consumed");
        check(FlyoutUtils.dismissed, "native flyout dismissed");
        Utils.pending.run();
        check(command.get() != null, "native panel command sent");

        byte[] welcome = field(field(field(field(command.get(), 138_681_778), 2), 138_681_066), 6);
        byte[] summary = field(field(field(field(field(command.get(), 138_681_778), 2), 138_681_066), 7), 13);
        equal(SHORT, AskPanelCommand.getVideoIdOfToken(new String(welcome, UTF_8)), "native welcome targets the selected Short");
        String requested = AskFlyoutMenuPatch.onGetPanelRequest(new String(welcome, UTF_8));
        equal(new String(summary, UTF_8), requested, "native continuation switches to the summary");
        equal(SHORT, AskPanelCommand.getVideoIdOfToken(requested), "native summary targets the selected Short");

        java.lang.ref.Reference.reachabilityFence(executor);
        System.out.println("PASS: native tap dismisses the menu, opens the panel and requests the selected Short summary");
    }

    private static byte[] askToken(String videoId, boolean welcome) {
        byte[] request = concat(scalar(1, 1), concat(text(2, videoId),
                concat(wrap(5, scalar(welcome ? 4 : 6, 1)), text(7, "synthetic fixture for the native Ask request"))));
        String requestToken = Base64.getUrlEncoder().withoutPadding().encodeToString(wrap(162, request));
        byte[] wrapper = concat(text(2, "PAyouchat"), text(3, requestToken));
        return Base64.getUrlEncoder().withoutPadding().encode(wrap(377_091_426, wrapper));
    }

    private static void setTemplateField(String name, Object value) throws Exception {
        var field = AskPanelCommand.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static Message add(Message menu) {
        return (Message) AskFlyoutMenuPatch.addMenuItem(menu);
    }

    private static byte[] share(String videoId, boolean legacy) {
        byte[] entity = videoId == null ? text(2, "PLexample") : text(1, videoId);
        String payload = Base64.getUrlEncoder().encodeToString(entity);
        if (legacy) {
            payload = payload.replace("=", "%3D");
        }
        return row(legacy ? 100 : 48, wrap(legacy ? 90_650_344 : 387_863_284, text(1, payload)), legacy);
    }

    private static byte[] sheetShare(String videoId, int icon) {
        // A native action sheet opens before its onShow requests share/get_share_panel.
        byte[] entity = concat(text(1, videoId), scalar(10, 1));
        byte[] service = wrap(387_863_284,
                text(1, Base64.getEncoder().encodeToString(entity).replace("=", "%3D")));
        byte[] onShow = wrap(5, wrap(169_495_254, service));
        byte[] elements = wrap(204_158_123, wrap(278_463_287, concat(text(4, "share-sheet"), onShow)));
        return row(icon, elements, false);
    }

    private static byte[] row(int icon, byte[] endpoint, boolean navigation) {
        byte[] rendered = wrap(2, scalar(1, icon));
        if (endpoint != null) {
            rendered = concat(rendered, wrap(3, endpoint));
        }
        return wrap(navigation ? 66_441_108 : 66_441_155, rendered);
    }

    private static byte[] menu(byte[]... rows) {
        var writer = new ProtoWriter();
        for (byte[] row : rows) {
            writer.writeLengthDelimited(1, row);
        }
        return writer.toByteArray();
    }

    private static byte[] field(byte[] message, int number) {
        return AskPanelCommand.parse(message).stream().filter(it -> it.number == number).findFirst().orElseThrow().value;
    }

    private static byte[] lastItem(byte[] menu) {
        return AskPanelCommand.parse(menu).getLast().value;
    }

    private static byte[] wrap(int field, byte[] data) {
        var writer = new ProtoWriter();
        writer.writeLengthDelimited(field, data);
        return writer.toByteArray();
    }

    private static byte[] text(int field, String value) {
        return wrap(field, value.getBytes(UTF_8));
    }

    private static byte[] scalar(int field, long value) {
        var writer = new ProtoWriter();
        writer.writeVarint(field, value);
        return writer.toByteArray();
    }

    private static byte[] concat(byte[] left, byte[] right) {
        var writer = new ProtoWriter();
        writer.writeRaw(left);
        writer.writeRaw(right);
        return writer.toByteArray();
    }

    private static void equal(Object expected, Object actual, String description) {
        check(expected.equals(actual), description + ": got " + actual);
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }

    private record Message(byte[] data) implements MenuItemAccess {
        @Override
        public byte[] patch_toByteArray() {
            return data;
        }

        @Override
        public MessageAccess patch_parseSameType(byte[] bytes) {
            return new Message(bytes);
        }
    }
}
