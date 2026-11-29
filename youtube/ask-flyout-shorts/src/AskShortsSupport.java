package app.morphe.extension.youtube.patches.ask;

import static app.morphe.extension.shared.StringRef.str;
import static app.morphe.extension.youtube.patches.ask.AskPanelCommand.WIRE_TYPE_LENGTH_DELIMITED;
import static app.morphe.extension.youtube.patches.ask.AskPanelCommand.WIRE_TYPE_VARINT;

import app.morphe.extension.shared.Logger;
import app.morphe.extension.youtube.patches.ask.AskFlyoutMenuPatch.MessageAccess;
import app.morphe.extension.youtube.patches.ask.AskPanelCommand.Field;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import app.morphe.extension.youtube.settings.Settings;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** Connects Shorts cards to the same native row and click handler as Ask flyout menu. */
public final class AskShortsSupport {
    private static final int MENU_ITEM = 1;
    private static final int NAVIGATION_ITEM = 66_441_108;
    private static final int SERVICE_ITEM = 66_441_155;
    private static final int CONDITIONAL_SERVICE_ITEM = 77_258_115;
    private static final int CONDITIONAL_NAVIGATION_ITEM = 77_262_503;
    private static final int ITEM_ICON = 2;
    private static final int ITEM_ENDPOINT = 3;
    private static final int ICON_TYPE = 1;
    private static final int SPARK = 1090;
    private static final int SHARE = 48;
    private static final int SHARE_ARROW = 100;
    private static final int SHARE_ENTITY_SERVICE = 387_863_284;
    private static final int LEGACY_SHARE_ENTITY = 90_650_344;
    private static final int SERIALIZED_SHARE_ENTITY = 1;
    private static final int SHARED_VIDEO_ID = 1;
    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    private AskShortsSupport() {
    }

    /**
     * A null result leaves ordinary menus to upstream. A Shorts menu is handled here
     * even if its native Share action does not identify a video.
     */
    public static Object interceptMenu(MessageAccess menu) {
        if (!FlyoutUtils.isShortsFeedMenu()) {
            return null;
        }
        if (menu == null || !Settings.ASK_SUMMARIZE_FLYOUT_MENU.get()) {
            return menu;
        }
        try {
            byte[] original = menu.patch_toByteArray();
            String videoId = shareVideoId(AskPanelCommand.parse(original));
            if (videoId == null) {
                return menu;
            }

            // A feed Short is a recording. Use the ready row so its ID never depends on
            // the global flyout ID during the asynchronous live-status update.
            byte[] withItem = AskMenuItem.addToMenu(original, videoId, str("morphe_ask_summarize_title"), false);
            return withItem == null ? menu : menu.patch_parseSameType(withItem);
        } catch (Exception ex) {
            Logger.printException(() -> "Ask Shorts menu could not be prepared", ex);
            return menu;
        }
    }

    /** Seeds the existing menu eligibility check with a positively identified Shorts card. */
    public static boolean isEligibleShort(List<Field> fields, String videoId) {
        return FlyoutUtils.isShortsFeedMenu() && videoId.equals(shareVideoId(fields));
    }

    static String shareVideoId(List<Field> fields) {
        if (fields == null) {
            return null;
        }
        String videoId = null;
        for (Field field : fields) {
            if (field.number != MENU_ITEM || field.wireType != WIRE_TYPE_LENGTH_DELIMITED) {
                continue;
            }
            List<Field> item = AskPanelCommand.parse(field.value);
            if (item == null) {
                continue;
            }
            for (Field renderer : item) {
                if (renderer.wireType != WIRE_TYPE_LENGTH_DELIMITED || !isMenuItem(renderer.number)) {
                    continue;
                }
                long icon = varint(messageField(renderer.value, ITEM_ICON), ICON_TYPE);
                // Keep any Gemini row the app or Ask flyout menu already put in the model.
                if (icon == SPARK) {
                    return null;
                }
                if (icon != SHARE && icon != SHARE_ARROW) {
                    continue;
                }
                byte[] endpoint = messageField(renderer.value, ITEM_ENDPOINT);
                List<Field> commands = endpoint == null ? null : AskPanelCommand.parse(endpoint);
                if (commands == null) {
                    return null;
                }
                for (Field command : commands) {
                    if (command.wireType != WIRE_TYPE_LENGTH_DELIMITED ||
                            (command.number != SHARE_ENTITY_SERVICE && command.number != LEGACY_SHARE_ENTITY)) {
                        continue;
                    }
                    String target = decodeShareVideoId(command.value);
                    if (target == null || (videoId != null && !videoId.equals(target))) {
                        return null;
                    }
                    videoId = target;
                }
            }
        }
        return videoId;
    }

    private static boolean isMenuItem(int number) {
        return number == NAVIGATION_ITEM || number == SERVICE_ITEM ||
                number == CONDITIONAL_SERVICE_ITEM || number == CONDITIONAL_NAVIGATION_ITEM;
    }

    private static String decodeShareVideoId(byte[] endpoint) {
        byte[] encoded = messageField(endpoint, SERIALIZED_SHARE_ENTITY);
        if (encoded == null || encoded.length > 4096) {
            return null;
        }
        try {
            String entity = URLDecoder.decode(new String(encoded, StandardCharsets.US_ASCII), "UTF-8");
            byte[] id = messageField(Base64.getUrlDecoder().decode(entity), SHARED_VIDEO_ID);
            if (id != null && id.length == 11) {
                String videoId = new String(id, StandardCharsets.US_ASCII);
                if (VIDEO_ID.matcher(videoId).matches()) {
                    return videoId;
                }
            }
        } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {
            // Invalid ShareEntity.
        }
        return null;
    }

    private static byte[] messageField(byte[] message, int number) {
        List<Field> fields = message == null ? null : AskPanelCommand.parse(message);
        if (fields != null) {
            for (Field field : fields) {
                if (field.number == number && field.wireType == WIRE_TYPE_LENGTH_DELIMITED) {
                    return field.value;
                }
            }
        }
        return null;
    }

    private static long varint(byte[] message, int number) {
        List<Field> fields = message == null ? null : AskPanelCommand.parse(message);
        if (fields != null) {
            for (Field field : fields) {
                if (field.number == number && field.wireType == WIRE_TYPE_VARINT) {
                    return field.varint;
                }
            }
        }
        return -1;
    }
}
