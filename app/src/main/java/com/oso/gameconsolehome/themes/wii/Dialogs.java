package com.oso.gameconsolehome.themes.wii;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.HomeItem;

/** What the console asks before it does something. */
final class Dialogs {
    private static final String CANCEL = "Cancel";

    private Dialogs() {}

    /** What can be done with a channel; only an app has anything. */
    static void channel(Nav nav, HomeItem it) {
        if (it.kind != HomeItem.Kind.APP) return;
        Dialog.Question q = new Dialog.Question(it.label);
        for (String choice : AppActions.choices(it.removable))
            q.answer(choice.equals(AppActions.HIDE) ? "Move to SD Card" : choice, () -> nav.act(it, choice));
        nav.ask(q.answer(CANCEL, () -> { }));
    }

    static void onCard(Nav nav, HomeItem it) {
        nav.ask(new Dialog.Question(it.label).answer("Start", () -> nav.launch(it))
                .answer("Move to Wii", () -> nav.restore(it)).answer(CANCEL, () -> { }));
    }

    static void restart(Nav nav) {
        nav.ask(new Dialog.Question("Restart the console?").answer("Yes", () -> nav.power(Nav.Power.RESTART)).answer("No", () -> { }));
    }
}
