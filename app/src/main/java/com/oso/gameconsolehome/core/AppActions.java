package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

/**
 * What every theme offers for an app (its options menu): Information, Delete for apps the user installed,
 * and Hide. Themes show the choices in their own style and report the result in their own way.
 */
public final class AppActions {
    public static final String INFO = "Information", DELETE = "Delete", HIDE = "Hide";

    public interface Feedback {
        /** A short message for the theme to show. */
        void say(String text);

        /** The app list changed (an app was hidden). */
        void changed();
    }

    private AppActions() {}

    public static String[] choices(boolean removable) {
        return removable ? new String[] {INFO, DELETE, HIDE} : new String[] {INFO, HIDE};
    }

    public static void run(String choice, String pkg, String title, Theme.Host host, Feedback fb) {
        switch (choice) {
            case INFO: {
                Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + Catalog.realPackage(pkg)));
                if (!host.launch(info, null)) fb.say("Information isn't available for this app.");
                break;
            }
            case DELETE: {
                // Android's own uninstall confirmation; the catalog updates when the package goes
                Intent del = new Intent(Intent.ACTION_DELETE,
                        Uri.parse("package:" + Catalog.realPackage(pkg)));
                if (!host.launch(del, null)) fb.say(title + " can't be deleted.");
                break;
            }
            case HIDE:
                host.hiddenApps().hide(pkg);
                fb.changed();
                fb.say(title + " is hidden. Settings can show it again.");
                break;
            default:
                break;
        }
    }
}
