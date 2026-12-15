import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public final class VerifyShortsDex {
    private static final String ASK = "Lapp/morphe/extension/youtube/patches/ask/";
    private static final String OFFICIAL = ASK + "AskFlyoutMenuPatch;";
    private static final String HELPER = ASK + "AskShortsSupport;";
    private static final String MENU_ITEM = ASK + "AskMenuItem;";
    private static final String FLYOUT = "Lapp/morphe/extension/youtube/patches/utils/FlyoutUtils;";
    private static final String PLAYER = "Lapp/neszi/asknative/AskNative;";

    public static void main(String[] args) throws Exception {
        var apk = DexFileFactory.loadDexContainer(new File(args[0]), Opcodes.getDefault());
        var subset = new DexPool(Opcodes.getDefault());
        Map<String, Integer> calls = new HashMap<>();

        for (String name : apk.getDexEntryNames()) {
            for (var type : apk.getEntry(name).getDexFile().getClasses()) {
                if (type.getType().startsWith(ASK)) {
                    subset.internClass(type);
                }
                for (Method method : type.getMethods()) {
                    if (method.getImplementation() == null) {
                        continue;
                    }
                    for (var instruction : method.getImplementation().getInstructions()) {
                        if (instruction instanceof ReferenceInstruction reference
                                && reference.getReference() instanceof MethodReference target) {
                            if (target.getDefiningClass().startsWith(ASK) || target.getDefiningClass().equals(PLAYER) || target.getDefiningClass().equals(FLYOUT)) {
                                calls.merge(method.getDefiningClass() + method.getName() + " -> "
                                        + target.getDefiningClass() + target.getName(), 1, Integer::sum);
                            }
                        }
                    }
                }
            }
        }

        require(calls, OFFICIAL, "addMenuItem", HELPER, "interceptMenu");
        require(calls, HELPER, "interceptMenu", MENU_ITEM, "addToMenu");
        require(calls, MENU_ITEM, "addToMenu", HELPER, "isEligibleShort");
        require(calls, FLYOUT, "extractFlyoutIdFromObject", HELPER, "clearCardId");
        require(calls, FLYOUT, "setFlyoutVideoId", HELPER, "recordCardId");
        require(calls, OFFICIAL, "onMenuItemTapped", MENU_ITEM, "getVideoId");
        boolean delegated = calls.containsKey(OFFICIAL + "showAskPanel -> " + OFFICIAL + "executePanelCommand");
        if (delegated) require(calls, OFFICIAL, "showAskPanel", OFFICIAL, "executePanelCommand");
        if (calls.containsKey(FLYOUT + "extractFlyoutIdFromObject -> " + FLYOUT + "getLockupVideoId"))
            require(calls, FLYOUT, "extractFlyoutIdFromObject", HELPER, "recordCardId");
        require(calls, OFFICIAL, delegated ? "executePanelCommand" : "showAskPanel", ASK + "AskFlyoutMenuPatch$CommandExecutorAccess;", "patch_executeCommand");
        if (args.length == 3 && args[2].equals("player")) {
            require(calls, OFFICIAL, "showAskPanel", PLAYER, "adaptPanelCommand");
            require(calls, OFFICIAL, "onMenuItemTapped", PLAYER, "onNativeMenuTap");
        }
        int nativeMenuHooks = calls.entrySet().stream()
                .filter(it -> !it.getKey().startsWith(ASK) && it.getKey().endsWith(" -> " + OFFICIAL + "addMenuItem"))
                .mapToInt(Map.Entry::getValue).sum();
        if (nativeMenuHooks < 3) {
            throw new AssertionError("Expected upstream feed and history menu sites, got " + nativeMenuHooks);
        }
        if (args.length > 1) {
            var data = new FileDataStore(new File(args[1]));
            try {
                subset.writeTo(data);
            } finally {
                data.close();
            }
        }
        System.out.println("PASS: official native row, tap, panel and " + nativeMenuHooks + " native menu sites");
    }

    private static void require(Map<String, Integer> calls, String source, String method, String owner, String target) {
        String key = source + method + " -> " + owner + target;
        if (calls.getOrDefault(key, 0) != 1) {
            throw new AssertionError("Expected one invocation of " + key + ": " + calls.get(key));
        }
    }
}
