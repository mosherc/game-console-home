package com.oso.gameconsolehome.themes.wii;

/** A movement as the recording has it: how far along it was at each frame, 60 a second. */
final class Frames {
    /** The home running under a channel's banner, from its tile to the whole screen, and how bright the home is meanwhile. */
    static final Frames ZOOM = new Frames(0, .003f, .010f, .033f, .048f, .060f, .077f, .100f, .118f, .143f, .170f, .210f, .240f,
            .288f, .340f, .390f, .453f, .525f, .605f, .690f, .777f, .858f, .930f, .980f, 1);
    static final Frames DIM = new Frames(1, .94f, .85f, .78f, .72f, .65f, .58f, .51f, .435f, .37f, .305f, .25f, .20f,
            .155f, .11f, .08f, .05f, .04f, .017f, .008f, 0, 0, 0, 0, 0);
    /** The home lifting off the Message Board, and the wheels its buttons are on turning over. */
    static final Frames LID = keyed(0, 0, 1, .043f, 3, .407f, 5, .79f, 7, .952f, 9, 1, 13, 1);
    static final Frames WHEEL = keyed(0, 0, 2, .1f, 4, .28f, 6, .38f, 8, .5f, 10, .76f, 12, 1, 13, 1);
    /** One settings page pushing the last aside. */
    static final Frames PUSH = new Frames(0, .015f, .056f, .118f, .198f, .289f, .390f, .494f, .595f, .691f, .779f, .849f, .902f,
            .931f, .944f, .956f, .966f, .975f, .982f, .987f, .991f, .995f, .998f, 1);

    final long ms;
    private final float[] at;

    private Frames(float... at) {
        this.at = at;
        ms = Math.round((at.length - 1) * 1000 / 60f);
    }

    /** From only some of the frames, each followed by its value. */
    private static Frames keyed(float... keys) {
        float[] at = new float[(int) keys[keys.length - 2] + 1];
        for (int k = 0; k + 3 < keys.length; k += 2)
            for (int f = (int) keys[k]; f <= keys[k + 2]; f++) at[f] = Ui.lerp(keys[k + 1], keys[k + 3], (f - keys[k]) / (keys[k + 2] - keys[k]));
        return new Frames(at);
    }

    /** How far along it is, p (0 to 1) of the way through its time. */
    float at(float p) {
        float f = Ui.clamp(p) * (at.length - 1);
        int i = Math.min((int) f, at.length - 2);
        return Ui.lerp(at[i], at[i + 1], f - i);
    }
}
