package dev.vortexnode.sbrowserx.extension;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import fr.nesquik.sbrowser.homepage.Homepage;

public class SBrowserXNativeStartPageView extends ViewGroup {
    public SBrowserXNativeStartPageView(Context context) { super(context); }

    public static void syncOnQuickAccessView(ViewGroup page) {
        if (!Homepage.prepareQuickAccess(page)) return;
        page.setBackground(new Drawable());
        boolean existing = false;
        for (int i = 0; i < page.getChildCount(); i++) {
            var child = page.getChildAt(i);
            if (child instanceof SBrowserXNativeStartPageView) {
                existing = true;
                continue;
            }
            child.setAlpha(0f);
            child.setImportantForAccessibility(4);
            if (child instanceof ViewGroup) ((ViewGroup) child).setDescendantFocusability(393216);
        }
        if (!existing) page.addView(new SBrowserXNativeStartPageView(page.getContext()));
    }
}
