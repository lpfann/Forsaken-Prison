package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import Spiel.model.Biome;
import Spiel.model.Terrain;

import static org.junit.Assert.assertEquals;

/** Jedes Gebiet hat eigene Texturen und eigenes Licht. */
public class BiomeArtTest {

    @Test
    public void everyBiomeLooksDifferent() {
        Set<String> floors = new HashSet<>();
        Set<String> walls = new HashSet<>();
        Set<Integer> lights = new HashSet<>();
        for (Biome b : Biome.values()) {
            floors.add(Arrays.toString(BiomeArt.floor(b, 0)));
            walls.add(Arrays.toString(BiomeArt.wall(b, 0)));
            lights.add(BiomeArt.ambient(b));
        }
        assertEquals(Biome.values().length, floors.size());
        assertEquals(Biome.values().length, walls.size());
        assertEquals(Biome.values().length, lights.size());
    }

    @Test
    public void everyHazardAndDecorIsDrawn() {
        int[] empty = new int[BiomeArt.SIZE * BiomeArt.SIZE];
        for (Biome b : Biome.values()) {
            if (b.getHazard() != Terrain.NONE) {
                assertEquals(b.name(), false, Arrays.equals(empty, BiomeArt.hazard(b.getHazard(), 0)));
            }
            for (int v = 0; v < 2 && b != Biome.KERKER; v++) {
                assertEquals(b.name(), false, Arrays.equals(empty, BiomeArt.decor(b, v)));
            }
        }
    }
}
