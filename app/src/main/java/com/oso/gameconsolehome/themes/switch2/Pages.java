package com.oso.gameconsolehome.themes.switch2;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.themes.switch2.SidePage.Entry;
import com.oso.gameconsolehome.themes.switch2.SidePage.Section;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** What the home's buttons open: the console's own pages, with what a TV has for each. */
final class Pages {
    private final Ui ui;
    private final Tiles tiles;
    private final Nav nav;
    private final Supplier<Model> model;

    Pages(Ui ui, Tiles tiles, Nav nav, Supplier<Model> model) {
        this.ui = ui;
        this.tiles = tiles;
        this.nav = nav;
        this.model = model;
    }

    void choose(Dock.Item it) {
        switch (it) {
            case ONLINE:
                nav.sound(Nav.Sound.ONLINE);
                nav.open(online());
                break;
            case CHAT:
                nav.sound(Nav.Sound.CHAT);
                nav.open(user(1));
                break;
            case NEWS:
                nav.sound(Nav.Sound.NEWS);
                nav.open(new News(ui, nav));
                break;
            case SHOP:
                nav.sound(Nav.Sound.SHOP);
                nav.store();
                break;
            case ALBUM:
                nav.sound(Nav.Sound.ALBUM);
                nav.album();
                break;
            case SHARE:
                nav.sound(Nav.Sound.SHARE);
                inputs();
                break;
            case CONTROLLERS:
                nav.sound(Nav.Sound.CONTROLLERS);
                nav.launcher().openAccessories();
                break;
            case CARDS:
                nav.sound(Nav.Sound.CARDS);
                nav.open(software(AllSoftware.Tab.GAMES));
                break;
            case SETTINGS:
                nav.sound(Nav.Sound.SETTINGS);
                nav.open(settings());
                break;
            default:
                nav.sound(Nav.Sound.SLEEP);
                power();
        }
    }

    Page software(AllSoftware.Tab tab) { return new AllSoftware(ui, tiles, nav, this, tab); }

    // ---------------------------------------------------------------- the sheets

    /** Only apps have options; the inputs and Live TV don't. */
    static boolean hasOptions(HomeItem it) { return it.kind == HomeItem.Kind.APP; }

    void options(HomeItem it) {
        Sheet.Question q = new Sheet.Question(Glyph.CARD, it.label);
        for (String choice : AppActions.choices(it.removable)) q.answer(choice, () -> nav.act(it, choice));
        nav.sound(Nav.Sound.SELECT);
        nav.ask(q);
    }

    private void inputs() {
        Sheet.Question q = new Sheet.Question(Glyph.SHARE, "Which input would you like to view?");
        for (HomeItem it : model.get().inputs) q.answer(it.label, () -> nav.launch(it));
        if (model.get().inputs.isEmpty()) q.answer("There are no inputs", () -> { });
        nav.ask(q);
    }

    private void power() {
        nav.ask(new Sheet.Question(Glyph.POWER, "Sleep Mode")
                .answer("Sleep Mode", () -> nav.power(Nav.Power.SLEEP))
                .answer("Turn Off", () -> nav.power(Nav.Power.TURN_OFF))
                .answer("Restart", () -> nav.power(Nav.Power.RESTART)));
    }

    // ---------------------------------------------------------------- System Settings

    private Page settings() {
        LauncherSettings l = nav.launcher();
        return new SidePage(ui, nav, Glyph.GEAR, null, "System Settings", () -> Arrays.asList(
                new Section("Themes", this::themes),
                new Section("Data Management", () -> Arrays.asList(
                        new Entry("Sort Software", l::cycleSort).value(l.sortLabel()),
                        new Entry("Show Hidden Software", l::showHiddenApps).value(l.hiddenLabel())
                                .about("Software you hide from its Options is left out of every theme."))),
                new Section("User", () -> Arrays.asList(new Entry(Gamer.tag(), () -> nav.open(user(0))).picture(Gamer.picture()).about(Gamer.tier()))),
                new Section("Controllers & Accessories", () -> Arrays.asList(new Entry("Pair Controllers and Remotes", l::openAccessories))).group(),
                new Section("Audio", () -> Arrays.asList(new Entry("TV Sound", l::openSound))),
                new Section("System", () -> Arrays.asList(new Entry("TV Settings", l::openTvSettings)
                        .about("The network, the display and everything else about this TV.")))));
    }

    private List<Entry> themes() {
        List<Entry> out = new ArrayList<>();
        for (Palette p : new Palette[] {Palette.WHITE, Palette.BLACK}) {
            out.add(new Entry(p.label, () -> nav.wear(p)).swatch(p == Palette.WHITE ? 0xffffffff : 0xff000000).chosen(p == ui.palette));
        }
        out.addAll(consoles());
        return out;
    }

    /** Every theme the launcher has. */
    private List<Entry> consoles() {
        LauncherSettings l = nav.launcher();
        List<Entry> out = new ArrayList<>();
        List<String[]> all = l.themes();
        for (int i = 0; i < all.size(); i++) {
            int at = i;
            boolean current = i == l.activeTheme();
            Entry e = new Entry(all.get(i)[1], current ? null : () -> l.switchTheme(at)).chosen(current);
            out.add(i == 0 ? e.heading("Consoles") : e);
        }
        return out;
    }

    // ---------------------------------------------------------------- the player's

    Page user(int section) {
        return new SidePage(ui, nav, null, Gamer.picture(), Gamer.tag() + "'s Page", () -> Arrays.asList(
                new Section("Profile", this::profile),
                new Section("Friend List", this::friends).note("Online: " + Gamer.friendsOnline()))).at(section);
    }

    private Page online() {
        return new SidePage(ui, nav, Glyph.CONTROLLER, null, "Nintendo Switch Online", () -> Arrays.asList(
                new Section("Nintendo Classics", this::consoles),
                new Section("Missions & Rewards", this::missions),
                new Section("Online Play", this::friends).note("Online: " + Gamer.friendsOnline())));
    }

    private List<Entry> profile() {
        List<Entry> out = new ArrayList<>();
        out.add(new Entry(Gamer.tag(), null).picture(Gamer.picture()).about(Gamer.tier().isEmpty() ? "Online" : Gamer.tier()).value(Gamer.score()));
        for (HomeItem it : model.get().recent) {
            Entry e = new Entry(it.label, () -> nav.launch(it)).picture(it.icon).about(it.opens == 1 ? "Opened once" : "Opened " + it.opens + " times");
            out.add(out.size() == 1 ? e.heading("Play Activity") : e);
        }
        return out;
    }

    private List<Entry> friends() {
        List<Entry> out = new ArrayList<>();
        for (Gamer.Friend f : Gamer.friends()) out.add(new Entry(f.tag, null).picture(f.picture()).about(f.presence));
        if (out.isEmpty()) out.add(new Entry("There are no friends to show.", null));
        return out;
    }

    private List<Entry> missions() {
        List<Entry> out = new ArrayList<>();
        for (Gamer.Game g : Gamer.games()) out.add(new Entry(g.name, null).picture(g.art()).about(g.progress()));
        if (out.isEmpty()) out.add(new Entry("There are no missions to show.", null));
        return out;
    }
}
