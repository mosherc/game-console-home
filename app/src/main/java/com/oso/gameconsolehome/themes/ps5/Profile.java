package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The profile, as the console lays out its own: the cover across the top, the big round picture overlapping
 * it beside the online ID, the trophy and friend counts and the "About me" text, then games played and
 * friends as rows. The player's Xbox profile stands in for the account (as it does in Explore's widgets), but
 * the games are the ones played on this TV. Down to the friends slides the page up under them.
 */
final class Profile {
    interface Listener {
        void sound(Home.Sound s);

        void open(HomeItem it);
    }

    private static final float LEFT = 172, COVER_B = 300, AVATAR_CX = 302, AVATAR_CY = 300, AVATAR_R = 130;
    private static final float NAME_X = 480, NAME_BASELINE = 372, SUB_BASELINE = 418, STATS_BASELINE = 482;
    private static final float BIO_BASELINE = 546, BIO_LEADING = 36, BIO_W = 1240;
    private static final float GAMES_HEADING = 680, GAME_T = 712, GAME = 240, GAME_PITCH = 268, GAME_LABEL_DOWN = 50;
    private static final float FRIENDS_HEADING = 1140, FRIEND_CY = 1256, FRIEND_R = 84, FRIEND_PITCH = 236;
    /** How far the page rises when the friends row takes focus. */
    private static final float FRIENDS_LIFT = 540;
    private static final int GAMES = 0, FRIENDS = 1;
    private static final int BACKDROP = Color.rgb(16, 17, 21), COVER_TOP = Color.rgb(40, 62, 104),
            COVER_BOTTOM = Color.rgb(22, 30, 48);

    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Listener listener;
    private final Paint name, sub, stat, bio, heading, label, labelDim, onWhite, centreLabel, centreDim;
    private final Paint cover = new Paint();
    private final RectF box = new RectF();
    private final Tween fade = new Tween();
    private final Spring lift = new Spring(Spring.ROW), gameScroll = new Spring(Spring.ROW), friendScroll = new Spring(Spring.ROW);
    private List<HomeItem> games = new ArrayList<>();
    private boolean open;
    private int row, game, friend;

    Profile(SstType type, Ps5Ui ui, Tiles tiles, Listener listener) {
        this.ui = ui;
        this.tiles = tiles;
        this.listener = listener;
        name = Lettering.style(type.medium, 56, Color.WHITE);
        sub = Lettering.style(type.light, 28, Ps5Ui.DIM);
        stat = Lettering.style(type.medium, 28, Color.WHITE);
        bio = Lettering.style(type.light, 28, Color.WHITE);
        heading = Lettering.style(type.medium, 30, Color.WHITE);
        label = Lettering.style(type.light, 25, Color.WHITE);
        labelDim = Lettering.style(type.light, 22, Ps5Ui.DIM);
        onWhite = Lettering.style(type.medium, 20, Color.rgb(24, 24, 27));
        centreLabel = new Paint(label);
        centreLabel.setTextAlign(Paint.Align.CENTER);
        centreDim = new Paint(labelDim);
        centreDim.setTextAlign(Paint.Align.CENTER);
        cover.setShader(new LinearGradient(0, 0, Ps5View.W, COVER_B, COVER_TOP, COVER_BOTTOM, Shader.TileMode.CLAMP));
    }

    boolean isOpen() { return open; }

    boolean animating() { return fade.value != fade.to || lift.moving() || gameScroll.moving() || friendScroll.moving(); }

    /** Opens on the games played here, the most recent first. */
    void open(List<HomeItem> played) {
        open = true;
        games = played;
        row = games.isEmpty() && !Gamer.friends().isEmpty() ? FRIENDS : GAMES;
        game = 0;
        friend = 0;
        gameScroll.set(0);
        friendScroll.set(0);
        lift.set(row == FRIENDS ? 1 : 0);
        fade.to(1, 200, new LinearInterpolator());
        listener.sound(Home.Sound.SELECT);
    }

    /** The apps changed while open: the focus stays in range. */
    void set(List<HomeItem> played) {
        games = played;
        game = Math.max(0, Math.min(game, games.size() - 1));
    }

    void hide() {
        open = false;
        fade.to(0, 200, new LinearInterpolator());
    }

    // ---------------------------------------------------------------- drawing

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        lift.step(now);
        gameScroll.step(now);
        friendScroll.step(now);
        ui.box(c, 0, 0, Ps5View.W, Ps5View.H, 0, BACKDROP, a);
        c.save();
        c.translate(0, -FRIENDS_LIFT * lift.value);
        // the cover: Explore's backdrop, as the console starts a profile on a stock one
        Bitmap art = tiles.backdrop(Ps5Model.EXPLORE_KEY);
        box.set(0, 0, Ps5View.W, COVER_B);
        if (art != null) tiles.picture(c, art, box, 0, a);
        else {
            cover.setAlpha(Math.round(255 * a));
            c.drawRect(box, cover);
        }
        header(c, a);
        games(c, a);
        friends(c, a);
        c.restore();
    }

    private void header(Canvas c, float a) {
        ui.box(c, AVATAR_CX - AVATAR_R - 6, AVATAR_CY - AVATAR_R - 6, AVATAR_CX + AVATAR_R + 6, AVATAR_CY + AVATAR_R + 6,
                AVATAR_R + 6, BACKDROP, a);
        tiles.circle(c, Gamer.picture(), AVATAR_CX, AVATAR_CY, AVATAR_R, a);
        Lettering.text(c, Gamer.tag(), NAME_X, NAME_BASELINE, name, a);
        String tier = Gamer.tier(), where = Gamer.location();
        String line = tier.isEmpty() ? where : where.isEmpty() ? tier + " member" : tier + " member  ·  " + where;
        if (!line.isEmpty()) Lettering.text(c, line, NAME_X, SUB_BASELINE, sub, a);

        float x = NAME_X + 14;
        ui.trophy(c, x, STATS_BASELINE - 10, 30, Ps5Ui.GOLD, a);
        x = statText(c, String.valueOf(Gamer.achievements()), x + 24, a) + 48;
        ui.box(c, x - 14, STATS_BASELINE - 24, x + 14, STATS_BASELINE + 4, 14, Color.WHITE, a);
        Lettering.text(c, "G", x - 7, STATS_BASELINE - 3, onWhite, a);
        x = statText(c, Gamer.score(), x + 26, a) + 52;
        ui.people(c, x, STATS_BASELINE - 12, 32, Color.WHITE, a);
        int online = Gamer.friendsOnline();
        x = statText(c, Gamer.friends().size() + (Gamer.friends().size() == 1 ? " friend" : " friends"), x + 28, a);
        if (online > 0) {
            ui.box(c, x + 28, STATS_BASELINE - 16, x + 40, STATS_BASELINE - 4, 6, Ps5Ui.ONLINE, a);
            Lettering.text(c, online + " online", x + 50, STATS_BASELINE, sub, a);
        }

        String about = Gamer.bio().trim();
        List<String> lines = Lettering.wrap(about.isEmpty() ? "No About me yet." : about, bio, BIO_W, 3);
        Lettering.lines(c, lines, LEFT, BIO_BASELINE + BIO_LEADING, BIO_LEADING, bio, about.isEmpty() ? a * 0.6f : a, false);
    }

    /** A stat's text after its icon; returns where it ends. */
    private float statText(Canvas c, String s, float x, float a) {
        Lettering.text(c, s, x, STATS_BASELINE, stat, a);
        return x + stat.measureText(s);
    }

    private void games(Canvas c, float a) {
        Lettering.text(c, "Games", LEFT, GAMES_HEADING, heading, a);
        if (games.isEmpty()) {
            Lettering.text(c, "Games you play on this TV show here.", LEFT, GAME_T + 40, labelDim, a);
            return;
        }
        long now = System.currentTimeMillis();
        float dx = -gameScroll.value * GAME_PITCH, base = GAME_T + GAME + GAME_LABEL_DOWN;
        for (int i = 0; i < games.size(); i++) {
            float l = LEFT + i * GAME_PITCH + dx;
            if (l > Ps5View.W) break;
            if (l + GAME < 0) continue;
            HomeItem g = games.get(i);
            tiles.draw(c, g, l, GAME_T, GAME, a);
            String ago = Home.ago(now - g.lastOpened);
            boolean focused = row == GAMES && i == game;
            if (focused) {
                ui.ring(c, l, GAME_T, l + GAME, GAME_T + GAME, GAME * Tiles.RADIUS, a);
                Lettering.text(c, Lettering.fit(g.label, label, GAME_PITCH * 2.4f), l, base, label, a);
                Lettering.text(c, "Last played " + ago.toLowerCase(Locale.ROOT), l, base + 32, labelDim, a);
            } else if (row != GAMES || i != game + 1 && i != game + 2) {
                // the focused game's name runs on under its neighbours, so theirs give way
                Lettering.text(c, ago, l, base, labelDim, a);
            }
        }
    }

    private void friends(Canvas c, float a) {
        List<Gamer.Friend> friends = Gamer.friends();
        Lettering.text(c, "Friends", LEFT, FRIENDS_HEADING, heading, a);
        if (friends.isEmpty()) {
            Lettering.text(c, "No friends to show yet.", LEFT, FRIENDS_HEADING + 60, labelDim, a);
            return;
        }
        float dx = -friendScroll.value * FRIEND_PITCH;
        for (int i = 0; i < friends.size(); i++) {
            float cx = LEFT + FRIEND_R + i * FRIEND_PITCH + dx;
            if (cx - FRIEND_R > Ps5View.W) break;
            if (cx + FRIEND_R < 0) continue;
            Gamer.Friend f = friends.get(i);
            tiles.circle(c, f.picture(), cx, FRIEND_CY, FRIEND_R, a);
            if (f.online) {
                float d = FRIEND_R * 0.72f;
                ui.box(c, cx + d - 15, FRIEND_CY + d - 15, cx + d + 15, FRIEND_CY + d + 15, 15, BACKDROP, a);
                ui.box(c, cx + d - 10, FRIEND_CY + d - 10, cx + d + 10, FRIEND_CY + d + 10, 10, Ps5Ui.ONLINE, a);
            }
            boolean focused = row == FRIENDS && i == friend;
            if (focused) ui.ring(c, cx - FRIEND_R, FRIEND_CY - FRIEND_R, cx + FRIEND_R, FRIEND_CY + FRIEND_R, FRIEND_R, a);
            float base = FRIEND_CY + FRIEND_R + 44;
            Lettering.text(c, Lettering.fit(f.tag, centreLabel, FRIEND_PITCH - 16), cx, base, centreLabel, a);
            if (focused) Lettering.text(c, Lettering.fit(f.presence, centreDim, FRIEND_PITCH * 1.6f), cx, base + 32, centreDim, a);
        }
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        if (Keys.back(k)) {
            if (e.getRepeatCount() == 0) {
                listener.sound(Home.Sound.BACK);
                hide();
            }
            return true;
        }
        int games = this.games.size(), friends = Gamer.friends().size();
        if (Keys.ok(k) && row == GAMES && games > 0) {
            if (e.getRepeatCount() == 0) {
                listener.sound(Home.Sound.SELECT);
                listener.open(this.games.get(game));
            }
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN && row == GAMES && friends > 0) {
            row = FRIENDS;
            lift.to(1);
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP && row == FRIENDS && games > 0) {
            row = GAMES;
            lift.to(0);
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int step = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            if (row == GAMES) {
                int to = game + step;
                if (to < 0 || to >= games) return true;
                game = to;
                gameScroll.to(Math.max(0, game - 4));
            } else {
                int to = friend + step;
                if (to < 0 || to >= friends) return true;
                friend = to;
                friendScroll.to(Math.max(0, friend - 5));
            }
            listener.sound(Home.Sound.MOVE);
        }
        return true;
    }
}
