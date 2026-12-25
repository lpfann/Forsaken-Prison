package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MerchantTest {

    private static List<Merchant> merchants(MainModel m) {
        List<Merchant> found = new ArrayList<>();
        for (NPC e : m.getEntities()) {
            if (e instanceof Merchant) {
                found.add((Merchant) e);
            }
        }
        return found;
    }

    private static int tile(int px, MainModel m) {
        return px / m.getFIELDSIZE();
    }

    /** Floor tiles reachable from the player; doors count as passable. */
    private static int reachable(MainModel m, int bx, int by) {
        char[][] map = m.map;
        boolean[][] seen = new boolean[map.length][map[0].length];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{tile(m.getPlayer().getX(), m), tile(m.getPlayer().getY(), m)});
        seen[queue.peek()[1]][queue.peek()[0]] = true;
        int count = 0;
        while (!queue.isEmpty()) {
            int[] t = queue.poll();
            count++;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int x = t[0] + d[0];
                int y = t[1] + d[1];
                if (y >= 0 && y < map.length && x >= 0 && x < map[y].length && !seen[y][x]
                        && map[y][x] != '*' && !(x == bx && y == by)) {
                    seen[y][x] = true;
                    queue.add(new int[]{x, y});
                }
            }
        }
        return count;
    }

    @Test
    public void everyNewLevelHasOneMerchantThatBlocksNoPath() {
        MainModel m = new MainModel();
        for (int level = 1; level <= 8; level++) {
            assertEquals(1, merchants(m).size());
            Merchant t = merchants(m).get(0);
            int x = tile(t.getX(), m);
            int y = tile(t.getY(), m);
            assertEquals('N', m.map[y][x]);
            // only the merchant's own tile gets lost
            assertEquals(reachable(m, -1, -1) - 1, reachable(m, x, y));
            m.changeLevel();
        }
    }

    @Test
    public void stockIsSmallPricedAndScaledToLevel() {
        MainModel m = new MainModel();
        for (int level = 1; level <= 10; level++) {
            List<Merchant.Offer> offers = merchants(m).get(0).getOffers();
            assertTrue(offers.size() >= 3 && offers.size() <= 6);
            for (Merchant.Offer o : offers) {
                assertTrue(o.getPrice() > 0);
                assertNotNull(o.getItem().getName());
                assertTrue(o.getItem().getItemlvl() <= level + 1);
                assertFalse(o.isSold());
            }
            m.changeLevel();
        }
    }

    @Test
    public void buyingNeedsCoinsAndWorksOnce() {
        MainModel m = new MainModel();
        Merchant t = merchants(m).get(0);
        Player p = m.getPlayer();
        for (int i = 0; i < t.getOffers().size(); i++) {
            Merchant.Offer o = t.getOffers().get(i);
            p.setCoins(o.getPrice() - 1);
            assertFalse(t.buy(i, p));
            assertEquals(o.getPrice() - 1, p.getCoins());
            int before = possessions(p);
            p.setCoins(o.getPrice() + 7);
            assertTrue(t.buy(i, p));
            assertEquals(7, p.getCoins());
            assertEquals(before + 1, possessions(p));
            p.setCoins(100000);
            assertFalse(t.buy(i, p));
        }
    }

    private static int possessions(Player p) {
        return p.getInventar().size() + p.getSmallpotions() + p.getMediumpotions()
                + p.getBigpotions() + p.getManapotions();
    }

    @Test
    public void stockAndPurchasesSurviveSaveAndLoad() throws Exception {
        MainModel m = new MainModel();
        Merchant t = merchants(m).get(0);
        m.getPlayer().setCoins(100000);
        assertTrue(t.buy(0, m.getPlayer()));
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bos)) {
            out.writeObject(m);
        }
        MainModel loaded;
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bos.toByteArray()))) {
            loaded = (MainModel) in.readObject();
        }
        List<Merchant.Offer> offers = merchants(loaded).get(0).getOffers();
        assertEquals(t.getOffers().size(), offers.size());
        assertTrue(offers.get(0).isSold());
        assertEquals(t.getOffers().get(1).getPrice(), offers.get(1).getPrice());
        assertEquals(t.getOffers().get(1).getItem().getName(), offers.get(1).getItem().getName());
    }

    @Test
    public void merchantIsOfferedOnlyWhenAdjacent() {
        MainModel m = new MainModel();
        Merchant t = merchants(m).get(0);
        Player p = m.getPlayer();
        int f = m.getFIELDSIZE();
        p.setX(t.getX() + f);
        p.setY(t.getY());
        // facing him, so no door or chest happens to be in front
        p.setOrientierung(MainModel.Richtung.LEFT);
        assertEquals(t, p.merchantToTrade());
        p.setX(t.getX() + 2 * f);
        assertNull(p.merchantToTrade());
        p.setX(t.getX() + f);
        p.setY(t.getY() + f);
        assertNull(p.merchantToTrade());
    }
}
