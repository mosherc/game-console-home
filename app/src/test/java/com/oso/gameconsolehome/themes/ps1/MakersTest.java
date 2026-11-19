package com.oso.gameconsolehome.themes.ps1;

import static org.junit.Assert.assertEquals;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.Maker;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class MakersTest {
    @Test
    public void publisherComesFromThePackage() {
        assertEquals("Netflix", Makers.publisher("com.netflix.ninja"));
        assertEquals("Google", Makers.publisher("com.google.android.youtube.tv"));
        assertEquals("Amazon", Makers.publisher("com.amazon.amazonvideo.livingroom"));
        assertEquals("Twitch", Makers.publisher("tv.twitch.android.app"));
        assertEquals("Sony", Makers.publisher("com.sony.dtv.tvx"));
        assertEquals("X", Makers.publisher("x"));
    }

    @Test
    public void theLargestMakersTakeTheSpots() {
        List<App> apps = new ArrayList<>();
        for (int maker = 0; maker < 12; maker++) {
            for (int i = 0; i < 12 - maker; i++) apps.add(new App("com.maker" + (char) ('a' + maker) + ".app" + i, "App " + i));
        }
        List<Maker> makers = Makers.group(apps, 10);
        assertEquals(10, makers.size());
        assertEquals(12, makers.get(0).apps.size());
        assertEquals(3, makers.get(9).apps.size());
    }

    @Test
    public void fewMakersLeaveSpotsEmpty() {
        List<App> apps = new ArrayList<>();
        apps.add(new App("com.netflix.ninja", "Netflix"));
        apps.add(new App("com.google.android.youtube.tv", "YouTube"));
        apps.add(new App("com.google.android.music", "Music"));
        apps.add(new App("com.spotify.tv.android", "Spotify"));
        assertEquals(3, Makers.group(apps, 10).size());
    }

    @Test
    public void tiesKeepAlphabeticalOrder() {
        List<App> apps = new ArrayList<>();
        apps.add(new App("com.zeta.app", "Zeta"));
        apps.add(new App("com.alpha.app", "Alpha"));
        apps.add(new App("com.mid.app", "Mid"));
        List<Maker> makers = Makers.group(apps, 10);
        assertEquals("Alpha", makers.get(0).name);
        assertEquals("Mid", makers.get(1).name);
        assertEquals("Zeta", makers.get(2).name);
    }
}
