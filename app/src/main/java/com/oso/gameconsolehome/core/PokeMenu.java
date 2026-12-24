package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.graphics.Bitmap;
import android.provider.Settings;
import android.view.KeyEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The Game Boy themes' menus: pages of rows that open one another, an app's options, and the Watch Next
 * screen (PokéNav, Pokégear). It keeps what's open and moves through it; the theme draws it, makes its
 * sounds and says what its own pages hold.
 */
public final class PokeMenu {
    private static final int WIDE_JUMP = 5;

    /** The world the menu opens over. */
    public interface World {
        void menuOpened();
        void menuClosed();
        void launched();
        void say(String text);

        void moveSound();
        void selectSound();
        void launchSound();
        void openSound();

        /** How many rows fit on screen. */
        int rows(boolean wide);
        int watchRows();

        /** Finishes an app's options (Up Next, Information...) with the theme's own title and rows. */
        void options(Page page, Catalog.App app);
    }

    public static final class Item {
        public final String label, badge;
        public final Bitmap icon;
        final Catalog.App app;
        final Runnable action;

        private Item(String label, String badge, Bitmap icon, Catalog.App app, Runnable action) {
            this.label = label;
            this.badge = badge;
            this.icon = icon;
            this.app = app;
            this.action = action;
        }
    }

    public final class Page {
        public String title, footer = "";
        /** A list across the screen, rather than a box at its side. */
        public final boolean wide;
        public final List<Item> items = new ArrayList<>();

        private Page(String title, boolean wide) {
            this.title = title;
            this.wide = wide;
        }

        public Page add(String label, String badge, Runnable action) {
            items.add(new Item(label, badge, null, null, action));
            return this;
        }

        public Page open(String label, String badge, Supplier<Page> page) {
            return add(label, badge, () -> {
                world.selectSound();
                push(page);
            });
        }

        /** An app: OK opens it, holding OK brings up its options. */
        public Page app(Catalog.App a, String badge) {
            items.add(appItem(a, a.label, badge));
            return this;
        }

        /** A row that opens an app, under a name of its own. */
        public Item appItem(Catalog.App a, String label, String badge) {
            return new Item(label, badge, a.icon, a, () -> {
                world.launchSound();
                launch(a.intent, a.pkg, "Couldn't open " + a.label + ".");
            });
        }

        public Page intent(String label, String badge, Intent intent, String fallbackPkg) {
            return add(label, badge, () -> {
                world.selectSound();
                launch(intent, fallbackPkg, label + " is unavailable on this TV.");
            });
        }

        /** Every app that isn't hidden and is wanted here. */
        public Page apps(Predicate<Catalog.App> wanted, Function<Catalog.App, String> badge) {
            for (Catalog.App a : host.catalog().apps) {
                if (!host.hiddenApps().contains(a.pkg) && wanted.test(a)) app(a, badge.apply(a));
            }
            return this;
        }

        /** The Watch Next screen, when there's anything on it. */
        public Page watchNext(String label) {
            int n = host.watchNext().all().size();
            return n == 0 ? this : add(label, String.valueOf(n), () -> openWatch(null));
        }

        /** Watch Next, Live TV, then the video and music apps. */
        public Page media(String watchLabel, String videoBadge, String musicBadge) {
            watchNext(watchLabel);
            Catalog cat = host.catalog();
            if (cat.liveTv != null) intent("Live TV", "LIVE", cat.liveTv, cat.liveTvFallbackPkg);
            return apps(a -> a.kind == Catalog.Kind.VIDEO || a.kind == Catalog.Kind.MUSIC,
                    a -> a.kind == Catalog.Kind.MUSIC ? musicBadge : videoBadge);
        }

        public Page inputs(String badge) {
            for (Catalog.Input in : host.catalog().inputs) intent(in.title, badge, in.intent, null);
            return this;
        }

        public Page themes(String current, String badge) {
            for (String[] t : host.themes()) {
                add(t[1], current.equals(t[0]) ? badge : "", () -> {
                    world.selectSound();
                    close();
                    host.switchTheme(t[0]);
                });
            }
            return this;
        }

        public Page settings() {
            add("App Sort", host.appSort().label, PokeMenu.this::nextSort);
            setting("Display", Settings.ACTION_DISPLAY_SETTINGS, null);
            setting("Audio", Settings.ACTION_SOUND_SETTINGS, ".SoundActivity");
            setting("Network", Settings.ACTION_WIFI_SETTINGS, null);
            setting("Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null);
            setting("Apps Manager", Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity");
            setting("System Info", Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity");
            setting("All Settings", Settings.ACTION_SETTINGS, ".MainSettings");
            return add("Hidden Apps", String.valueOf(host.hiddenApps().count()), PokeMenu.this::showHidden);
        }

        private void setting(String label, String action, String preferred) {
            Intent i = host.catalog().setting(action, preferred);
            if (i != null) intent(label, "", i, null);
        }
    }

    /** An open page, how to make it again, and where its selection was. */
    private static final class Level {
        final Supplier<Page> make;
        /** The page is an app's options, which have none of their own. */
        final boolean options;
        Page page;
        int sel, scroll;

        Level(Supplier<Page> make, boolean options) {
            this.make = make;
            this.options = options;
        }
    }

    /** The Watch Next screen: every app's shows, or one app's at a time. */
    public final class Watch {
        private final List<String> pkgs = new ArrayList<>(), labels = new ArrayList<>();
        private int filter;
        public List<WatchNext.Item> items = Collections.emptyList();
        public int sel, scroll;

        private Watch(String pkg) {
            listApps();
            if (pkg != null) filter = Math.max(0, pkgs.indexOf(Catalog.realPackage(pkg)));
            items = shows();
        }

        public String filterLabel() { return labels.get(filter); }

        private void listApps() {
            pkgs.clear();
            labels.clear();
            pkgs.add("");
            labels.add("ALL");
            for (Catalog.App a : host.catalog().apps) {
                if (host.hiddenApps().contains(a.pkg) || host.watchNext().forPackage(a.pkg).isEmpty()) continue;
                pkgs.add(Catalog.realPackage(a.pkg));
                labels.add(a.label);
            }
        }

        private List<WatchNext.Item> shows() {
            return filter == 0 ? host.watchNext().all() : host.watchNext().forPackage(pkgs.get(filter));
        }

        private void refresh() {
            WatchNext.Item was = Selection.at(items, sel);
            String pkg = pkgs.get(filter);
            listApps();
            filter = Math.max(0, pkgs.indexOf(pkg));
            items = shows();
            sel = Selection.keep(items, was, sel, WatchNext::same);
            clamp();
        }

        private void turn(int d) {
            filter = Math.floorMod(filter + d, pkgs.size());
            items = shows();
            sel = scroll = 0;
        }

        private void clamp() { scroll = scrollTo(sel, scroll, world.watchRows()); }
    }

    private final Theme.Host host;
    private final World world;
    private final Deque<Level> levels = new ArrayDeque<>();
    private Watch watch;
    private boolean appPressed;

    public PokeMenu(Theme.Host host, World world) {
        this.host = host;
        this.world = world;
    }

    // ---------------------------------------------------------------- what's showing

    public Page page() { return levels.isEmpty() ? null : levels.peek().page; }

    public int selected() { return levels.isEmpty() ? 0 : levels.peek().sel; }

    public int scroll() { return levels.isEmpty() ? 0 : levels.peek().scroll; }

    /** The Watch Next screen while it's open over the pages, else null. */
    public Watch watch() { return watch; }

    // ---------------------------------------------------------------- opening and closing

    public Page newPage(String title, boolean wide) { return new Page(title, wide); }

    /** Opens a page over the world. */
    public void open(Supplier<Page> page) {
        levels.clear();
        watch = null;
        push(page);
    }

    private void push(Supplier<Page> page) { push(new Level(page, false)); }

    private void push(Level level) {
        level.page = level.make.get();
        levels.push(level);
        appPressed = false;
        world.menuOpened();
    }

    public void close() {
        levels.clear();
        watch = null;
        appPressed = false;
        world.menuClosed();
    }

    /** Back to the page this was opened from, as it is now, or to the world. */
    public void back() {
        if (watch != null) watch = null;
        else levels.poll();
        if (levels.isEmpty()) {
            close();
            return;
        }
        remake(levels.peek());
        world.menuOpened();
    }

    /** What the pages list has changed: makes what's open again, resting where it was. */
    public void refresh() {
        if (!levels.isEmpty()) remake(levels.peek());
        if (watch == null) return;
        watch.refresh();
        if (watch.items.isEmpty()) back();
    }

    private void remake(Level l) {
        Item was = Selection.at(l.page.items, l.sel);
        l.page = l.make.get();
        l.sel = Selection.keep(l.page.items, was, l.sel, PokeMenu::same);
        clamp(l);
    }

    private static boolean same(Item a, Item b) {
        return a.app != null && b.app != null ? a.app.pkg.equals(b.app.pkg) && a.label.equals(b.label) : a.label.equals(b.label);
    }

    private void clamp(Level l) { l.scroll = scrollTo(l.sel, l.scroll, world.rows(l.page.wide)); }

    private static int scrollTo(int sel, int scroll, int rows) {
        return Math.max(0, Math.max(sel - rows + 1, Math.min(scroll, sel)));
    }

    private void openWatch(String pkg) {
        world.openSound();
        watch = new Watch(pkg);
        world.menuOpened();
    }

    private void openOptions(Catalog.App app) {
        world.openSound();
        push(new Level(() -> optionsPage(app), true));
    }

    private Page optionsPage(Catalog.App app) {
        Page p = new Page(app.label, false);
        int shows = host.watchNext().forPackage(app.pkg).size();
        if (shows > 0) p.add("UP NEXT (" + shows + ")", "", () -> openWatch(app.pkg));
        for (String choice : AppActions.choices(app.removable)) {
            p.add(choice.toUpperCase(Locale.US), "", () -> {
                world.selectSound();
                AppActions.run(choice, app.pkg, app.label, host, new AppActions.Feedback() {
                    @Override public void say(String text) { PokeMenu.this.say(text); }

                    @Override public void changed() { back(); }
                });
            });
        }
        world.options(p, app);
        return p;
    }

    // ---------------------------------------------------------------- shared rows

    /** The next app sort, on whichever page shows it. */
    public void nextSort() {
        world.selectSound();
        host.setAppSort(host.appSort().next());
        refresh();
    }

    public void showHidden() {
        world.selectSound();
        int n = host.hiddenApps().count();
        host.hiddenApps().showAll();
        say(n == 0 ? "No apps are hidden." : "Restored " + n + " hidden app" + (n == 1 ? "" : "s") + "!");
    }

    private void launch(Intent intent, String fallbackPkg, String missed) {
        if (host.launch(intent, fallbackPkg)) world.launched();
        else say(missed);
    }

    /** The world's own message box takes over from the menu. */
    private void say(String text) {
        close();
        world.say(text);
    }

    // ---------------------------------------------------------------- keys

    public void key(KeyEvent e) {
        if (watch != null) watchKey(e);
        else if (!levels.isEmpty()) pageKey(levels.peek(), e);
    }

    /** OK let go: an app opens now, unless it was held for its options. */
    public void okReleased() {
        if (!appPressed) return;
        appPressed = false;
        Item item = levels.isEmpty() || watch != null ? null : Selection.at(page().items, selected());
        if (item != null) item.action.run();
    }

    private void pageKey(Level l, KeyEvent e) {
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;
        int n = l.page.items.size();
        Item item = Selection.at(l.page.items, l.sel);
        if (item != null && item.app != null && !l.options
                && (PokeKeys.isOk(k) ? !first && appPressed : first && isOptions(k))) {
            appPressed = false;
            openOptions(item.app);
            return;
        }
        int dir = PokeKeys.direction(k);
        if (dir != -1) {
            appPressed = false;
            boolean across = dir == PokeKeys.LEFT || dir == PokeKeys.RIGHT;
            if (n == 0 || across && !l.page.wide) return;
            if (across) l.sel = Math.max(0, Math.min(n - 1, l.sel + (dir == PokeKeys.LEFT ? -WIDE_JUMP : WIDE_JUMP)));
            else l.sel = Math.floorMod(l.sel + (dir == PokeKeys.UP ? -1 : 1), n);
            clamp(l);
            world.moveSound();
        } else if (!first) {
            return;
        } else if (PokeKeys.isBack(k)) {
            world.moveSound();
            back();
        } else if (PokeKeys.isMenu(k)) {
            world.moveSound();
            close();
        } else if (PokeKeys.isOk(k) && item != null) {
            // an app opens on release, so holding OK can bring up its options instead
            if (item.app != null) appPressed = true;
            else item.action.run();
        }
    }

    private static boolean isOptions(int k) {
        return k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_INFO || k == KeyEvent.KEYCODE_BUTTON_X
                || k == KeyEvent.KEYCODE_BUTTON_Y;
    }

    private void watchKey(KeyEvent e) {
        int k = e.getKeyCode();
        int dir = PokeKeys.direction(k);
        if (dir == PokeKeys.UP || dir == PokeKeys.DOWN) {
            if (watch.items.isEmpty()) return;
            watch.sel = Math.floorMod(watch.sel + (dir == PokeKeys.UP ? -1 : 1), watch.items.size());
            watch.clamp();
            world.moveSound();
        } else if (dir != -1) {
            if (watch.pkgs.size() < 2) return;
            watch.turn(dir == PokeKeys.RIGHT ? 1 : -1);
            world.moveSound();
        } else if (e.getRepeatCount() > 0) {
            return;
        } else if (PokeKeys.isBack(k)) {
            world.moveSound();
            back();
        } else if (PokeKeys.isMenu(k)) {
            world.moveSound();
            close();
        } else if (PokeKeys.isOk(k) && Selection.at(watch.items, watch.sel) != null) {
            WatchNext.Item show = watch.items.get(watch.sel);
            world.selectSound();
            if (host.launch(show.launchIntent(host.catalog()), show.packageName)) close();
            else say("Couldn't resume " + show.title + ".");
        }
    }
}
