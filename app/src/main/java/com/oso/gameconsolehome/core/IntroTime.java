package com.oso.gameconsolehome.core;

/** How far a drawn intro has got. A debug snapshot can hold it at one moment; nothing else does. */
public final class IntroTime {
    /** The system property holding that moment, in seconds. */
    public static final String HELD_AT = "gch.introAt";

    private IntroTime() {}

    /** t in seconds, or the moment it's held at. */
    public static float at(float t) {
        String held = System.getProperty(HELD_AT);
        return held != null ? Float.parseFloat(held) : t;
    }

    /** Whether a snapshot is holding it, so an intro mustn't end. */
    public static boolean held() { return System.getProperty(HELD_AT) != null; }
}
