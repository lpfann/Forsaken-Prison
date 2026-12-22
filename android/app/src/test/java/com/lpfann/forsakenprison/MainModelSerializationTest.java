package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import Spiel.model.MainModel;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Items.Langbogen;
import Spiel.model.Entities.Items.Schwert;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class MainModelSerializationTest {

    private static byte[] serialize(MainModel model) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bos)) {
            out.writeObject(model);
        }
        return bos.toByteArray();
    }

    private static MainModel deserialize(byte[] bytes) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (MainModel) in.readObject();
        }
    }

    @Test
    public void saveLoadRoundTripPreservesGameState() throws Exception {
        MainModel model = new MainModel();
        model.getPlayer().setLvl(3);
        model.getPlayer().setXp(42);
        model.getPlayer().setHp(57);
        model.getPlayer().setCoins(123);
        model.getPlayer().setX(240);
        model.getPlayer().setY(200);
        model.getPlayer().setSmallpotions(2);
        Item startBow = model.getPlayer().getInventar().getFirst();
        model.getPlayer().useItem(startBow);
        Langbogen extraBow = new Langbogen();
        extraBow.setPlayer(model.getPlayer());
        model.getPlayer().getInventar().add(extraBow);
        model.getPlayer().getInventar().add(new Schwert.Dolch());
        model.setCurrentDungeonLevel(4);

        int entityCount = model.getEntities().size();
        int effectCount = model.getEffects().size();
        char[][] mapCopy = new char[model.map.length][];
        for (int i = 0; i < model.map.length; i++) {
            mapCopy[i] = model.map[i].clone();
        }

        byte[] saved = serialize(model);

        // Original mutieren: Laden darf die gespeicherten Werte wiederherstellen.
        model.getPlayer().setHp(1);
        model.getPlayer().setLvl(9);
        model.getPlayer().setXp(100);
        model.getPlayer().setCoins(0);
        model.getPlayer().setX(40);
        model.getPlayer().setY(40);
        model.getPlayer().setBogen(null);
        model.setCurrentDungeonLevel(1);

        MainModel loaded = deserialize(saved);
        assertNotNull(loaded);
        assertEquals(57, loaded.getPlayer().getHp());
        assertEquals(3, loaded.getPlayer().getLvl());
        assertEquals(42, loaded.getPlayer().getXp());
        assertEquals(123, loaded.getPlayer().getCoins());
        assertEquals(240, loaded.getPlayer().getX());
        assertEquals(200, loaded.getPlayer().getY());
        assertEquals(2, loaded.getPlayer().getSmallpotions());
        assertEquals(4, loaded.getCurrentDungeonLevel());
        assertEquals(entityCount, loaded.getEntities().size());
        assertEquals(effectCount, loaded.getEffects().size());
        assertEquals(2, loaded.getPlayer().getInventar().size());
        boolean hasDolch = false;
        boolean hasLangbogen = false;
        for (Item item : loaded.getPlayer().getInventar()) {
            if ("Dolch".equals(item.getName())) {
                hasDolch = true;
            }
            if (item instanceof Langbogen) {
                hasLangbogen = true;
            }
        }
        assertTrue(hasDolch);
        assertTrue(hasLangbogen);
        Bogen loadedBow = loaded.getPlayer().getBogen();
        assertNotNull(loadedBow);
        assertTrue(loadedBow instanceof Kurzbogen);
        assertEquals(2, loadedBow.getDamage());
        assertEquals(5, loadedBow.getRange());
        assertSame(loaded.getPlayer(), loadedBow.getPlayer());
        assertEquals(mapCopy.length, loaded.map.length);
        for (int i = 0; i < mapCopy.length; i++) {
            assertTrue(java.util.Arrays.equals(mapCopy[i], loaded.map[i]));
        }
        // Frisch geladenes Model startet pausiert wie im Original.
        assertTrue(loaded.isWait());
    }
}
