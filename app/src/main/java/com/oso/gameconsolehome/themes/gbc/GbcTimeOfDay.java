package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Computes real-world sunrise and sunset times using standard NOAA solar geometry and maps the
 * current local time into Pokemon Crystal time-of-day phases (Morning, Day, Dusk, Night) with
 * smooth twilight crossfade between the Day and Night tilesets.
 */
final class GbcTimeOfDay {
    enum Mode {
        AUTO("AUTO"),
        DAY("DAY"),
        DUSK("DUSK"),
        NIGHT("NIGHT");

        final String label;
        Mode(String label) { this.label = label; }

        Mode next() {
            Mode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    enum Phase {
        MORNING("MORN"),
        DAY("DAY"),
        DUSK("DUSK"),
        NIGHT("NITE");

        final String shortName;
        Phase(String shortName) { this.shortName = shortName; }
    }

    static final class Snapshot {
        final Phase phase;
        /** 0.0 = pure Day tileset, 1.0 = pure Night tileset (smoothly blended across dawn/dusk). */
        final float nightBlend;
        /** Subtle atmospheric ARGB overlay tint (warm amber at dusk/dawn, 0 during pure day/night). */
        final int tintColor;
        final float sunriseHour;
        final float sunsetHour;

        Snapshot(Phase phase, float nightBlend, int tintColor, float sunriseHour, float sunsetHour) {
            this.phase = phase;
            this.nightBlend = nightBlend;
            this.tintColor = tintColor;
            this.sunriseHour = sunriseHour;
            this.sunsetHour = sunsetHour;
        }
    }

    private final double latDeg;
    private final double lonDeg;
    private final boolean hasRealCoords;

    GbcTimeOfDay(Context ctx) {
        double lat = 38.0; // Mid-latitude default if passive location is unavailable
        double lon = TimeZone.getDefault().getRawOffset() / 3600000.0 * 15.0;
        boolean found = false;
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                Location loc = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
                if (loc != null) {
                    lat = loc.getLatitude();
                    lon = loc.getLongitude();
                    found = true;
                }
            }
        } catch (SecurityException ignored) {
            // No location permission required; timezone solar longitude fallback works offline.
        }
        this.latDeg = Math.max(-60.0, Math.min(60.0, lat));
        this.lonDeg = lon;
        this.hasRealCoords = found;
    }

    Snapshot evaluate(Mode mode) {
        Calendar cal = Calendar.getInstance();
        int dayOfYear = cal.get(Calendar.DAY_OF_YEAR);
        float tzHours = cal.getTimeZone().getOffset(cal.getTimeInMillis()) / 3600000.0f;
        float[] sun = computeSunriseSunset(dayOfYear, latDeg, lonDeg, tzHours, hasRealCoords);
        float sunrise = sun[0];
        float sunset = sun[1];

        if (mode == Mode.DAY) {
            return new Snapshot(Phase.DAY, 0f, 0, sunrise, sunset);
        }
        if (mode == Mode.DUSK) {
            return new Snapshot(Phase.DUSK, 0.42f, Color.argb(46, 255, 110, 40), sunrise, sunset);
        }
        if (mode == Mode.NIGHT) {
            return new Snapshot(Phase.NIGHT, 1f, 0, sunrise, sunset);
        }

        float nowH = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
                + cal.get(Calendar.SECOND) / 3600f;

        // Dawn transition: [sunrise - 0.5h .. sunrise + 0.5h] (nightBlend 1 -> 0)
        // Morning glow:    [sunrise + 0.5h .. sunrise + 1.5h]
        // Pure Day:        [sunrise + 1.5h .. sunset  - 0.75h]
        // Dusk transition: [sunset  - 0.75h .. sunset + 0.45h] (nightBlend 0 -> 1)
        // Pure Night:      outside [sunrise - 0.5h .. sunset + 0.45h]
        float dawnStart = sunrise - 0.50f;
        float dawnEnd = sunrise + 0.50f;
        float mornEnd = sunrise + 1.50f;
        float duskStart = sunset - 0.75f;
        float duskEnd = sunset + 0.45f;

        if (nowH >= dawnStart && nowH < dawnEnd) {
            float t = (nowH - dawnStart) / (dawnEnd - dawnStart);
            float nightBlend = 1f - t;
            float glow = (float) Math.sin(t * Math.PI);
            int tint = Color.argb(Math.round(glow * 36f), 255, 155, 85);
            return new Snapshot(Phase.MORNING, nightBlend, tint, sunrise, sunset);
        }
        if (nowH >= dawnEnd && nowH < mornEnd) {
            float t = 1f - (nowH - dawnEnd) / (mornEnd - dawnEnd);
            int tint = Color.argb(Math.round(t * 20f), 255, 215, 130);
            return new Snapshot(Phase.MORNING, 0f, tint, sunrise, sunset);
        }
        if (nowH >= mornEnd && nowH < duskStart) {
            return new Snapshot(Phase.DAY, 0f, 0, sunrise, sunset);
        }
        if (nowH >= duskStart && nowH < duskEnd) {
            float t = (nowH - duskStart) / (duskEnd - duskStart);
            float glow = (float) Math.sin(t * Math.PI);
            int tint = Color.argb(Math.round(glow * 52f), 255, 105, 38);
            return new Snapshot(Phase.DUSK, t, tint, sunrise, sunset);
        }
        return new Snapshot(Phase.NIGHT, 1f, 0, sunrise, sunset);
    }

    /**
     * NOAA approximation of local civil sunrise and sunset hours (0..24).
     */
    private static float[] computeSunriseSunset(int dayOfYear, double latDeg, double lonDeg,
                                                float tzHours, boolean useLonOffset) {
        double gamma = 2.0 * Math.PI / 365.0 * (dayOfYear - 1);
        double eqTimeMin = 229.18 * (0.000075
                + 0.001868 * Math.cos(gamma) - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma) - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918
                - 0.399912 * Math.cos(gamma) + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma) + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma) + 0.001480 * Math.sin(3 * gamma);

        double latRad = Math.toRadians(latDeg);
        double zenith = Math.toRadians(90.833);
        double cosH = (Math.cos(zenith) / (Math.cos(latRad) * Math.cos(decl)))
                - Math.tan(latRad) * Math.tan(decl);
        cosH = Math.max(-0.99, Math.min(0.99, cosH));
        double haDeg = Math.toDegrees(Math.acos(cosH));

        double solarNoonMin = useLonOffset
                ? (720.0 - 4.0 * lonDeg - eqTimeMin + tzHours * 60.0)
                : (720.0 - eqTimeMin);
        float sunrise = (float) ((solarNoonMin - haDeg * 4.0) / 60.0);
        float sunset = (float) ((solarNoonMin + haDeg * 4.0) / 60.0);
        return new float[]{
                Math.max(4.5f, Math.min(9.0f, sunrise)),
                Math.max(15.5f, Math.min(22.0f, sunset))
        };
    }
}
