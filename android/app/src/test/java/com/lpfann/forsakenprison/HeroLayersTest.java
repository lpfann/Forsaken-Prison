package com.lpfann.forsakenprison;

import Spiel.model.MainModel;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HeroLayersTest {

    private static List<HeroLayers.Layer> order(MainModel.Richtung r) {
        return Arrays.asList(HeroLayers.drawOrder(LightMaskKey.dirIndex(r)));
    }

    @Test
    public void everyDirectionDrawsEveryLayerOnce() {
        for (MainModel.Richtung r : MainModel.Richtung.values()) {
            assertEquals(HeroLayers.Layer.values().length, order(r).size());
            assertEquals(HeroLayers.Layer.values().length,
                    new java.util.HashSet<>(order(r)).size());
        }
    }

    @Test
    public void shieldIsBehindTheBodyOnlyWhenFacingAway() {
        for (MainModel.Richtung r : MainModel.Richtung.values()) {
            List<HeroLayers.Layer> o = order(r);
            boolean behind = o.indexOf(HeroLayers.Layer.SHIELD) < o.indexOf(HeroLayers.Layer.BASE);
            assertEquals(r == MainModel.Richtung.UP, behind);
        }
    }

    @Test
    public void armorPiecesLieOnTopOfTheBase() {
        List<HeroLayers.Layer> o = order(MainModel.Richtung.DOWN);
        int base = o.indexOf(HeroLayers.Layer.BASE);
        assertEquals(0, base);
        assertTrue(o.indexOf(HeroLayers.Layer.BODY) < o.indexOf(HeroLayers.Layer.GLOVES));
    }

    @Test
    public void baseIsAlwaysVisibleAndPiecesOnlyWhenWorn() {
        assertTrue(HeroLayers.visible(HeroLayers.Layer.BASE, false, false, false, false, false));
        assertFalse(HeroLayers.visible(HeroLayers.Layer.HELMET, false, true, true, true, true));
        assertTrue(HeroLayers.visible(HeroLayers.Layer.SHIELD, false, false, false, true, false));
    }

    /** Der Kontaktbogen des Generators muss dieselbe Reihenfolge zeigen wie das Spiel. */
    @Test
    public void generatorUsesTheSameOrder() throws IOException {
        String script = new String(Files.readAllBytes(Paths.get("../tools/gen_hero_armor.py")),
                StandardCharsets.UTF_8);
        for (MainModel.Richtung r : MainModel.Richtung.values()) {
            StringBuilder line = new StringBuilder("'" + r.name() + "': [");
            for (HeroLayers.Layer l : order(r)) {
                line.append('\'').append(l.name().toLowerCase(Locale.ROOT)).append("', ");
            }
            line.setLength(line.length() - 2);
            assertTrue(r.name(), script.contains(line.append(']').toString()));
        }
    }
}
