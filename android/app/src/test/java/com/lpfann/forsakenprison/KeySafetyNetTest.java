package com.lpfann.forsakenprison;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Stairs;
import Spiel.model.MainModel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class KeySafetyNetTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void healthyLevelIsLeftAlone() {
        for (int i = 0; i < 20; i++) {
            MainModel model = new MainModel();
            Key key = keys(model).get(0);
            assertFalse(model.ensureKeyAndStairs());
            assertEquals(1, keys(model).size());
            assertTrue(key == keys(model).get(0));
        }
    }

    @Test
    public void missingKeyIsRecreatedOnAReachableTile() {
        for (int i = 0; i < 10; i++) {
            MainModel model = new MainModel();
            removeKey(model);
            assertTrue(model.ensureKeyAndStairs());
            assertPlayable(model);
            assertFalse(model.ensureKeyAndStairs());
        }
    }

    @Test
    public void oldStyleSaveWithoutKeyIsRepairedOnLoad() throws Exception {
        MainModel model = new MainModel();
        // Alte Stände: Schlüssel trug das Kartenzeichen 'S'.
        Key key = keys(model).get(0);
        key.setIcon('S');
        model.map[key.getY() / 40][key.getX() / 40] = 'S';
        model.entities.remove(key);

        assertPlayable(reload(model));
    }

    @Test
    public void unreachableKeyIsReplaced() {
        MainModel model = new MainModel();
        Key key = keys(model).get(0);
        int x = key.getX() / 40;
        int y = key.getY() / 40;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx != 0 || dy != 0) {
                    model.map[y + dy][x + dx] = '*';
                }
            }
        }
        assertTrue(model.ensureKeyAndStairs());
        assertEquals(1, keys(model).size());
        assertFalse(key == keys(model).get(0));
    }

    @Test
    public void missingStairsAreRecreatedOnLoad() throws Exception {
        MainModel model = new MainModel();
        Stairs stairs = model.getDungeon().getStairs();
        model.map[stairs.getY() / 40][stairs.getX() / 40] = ' ';
        model.entities.remove(stairs);

        assertPlayable(reload(model));
    }

    @Test
    public void unlockedStairsNeedNoKey() {
        MainModel model = new MainModel();
        removeKey(model);
        model.getDungeon().getStairs().setLocked(false);
        assertFalse(model.ensureKeyAndStairs());
        assertTrue(keys(model).isEmpty());
    }

    @Test
    public void levelChangeProducesAPlayableLevel() {
        MainModel model = new MainModel();
        for (int i = 0; i < 5; i++) {
            model.changeLevel();
            assertPlayable(model);
        }
    }

    private MainModel reload(MainModel model) throws Exception {
        File save = folder.newFile();
        AtomicSaveFile.writeObject(save, model);
        MainModel loaded = (MainModel) AtomicSaveFile.readObject(save);
        ModelLifecycle.prepareForDisplay(loaded);
        return loaded;
    }

    private static void removeKey(MainModel model) {
        Key key = keys(model).get(0);
        model.map[key.getY() / 40][key.getX() / 40] = ' ';
        model.entities.remove(key);
    }

    private static List<Key> keys(MainModel model) {
        List<Key> keys = new ArrayList<>();
        for (NPC e : model.getEntities()) {
            if (e instanceof Key) {
                keys.add((Key) e);
            }
        }
        return keys;
    }

    private static void assertPlayable(MainModel model) {
        Stairs stairs = model.getDungeon().getStairs();
        assertTrue(model.getEntities().contains(stairs));
        assertTrue(stairs.isLocked());
        assertEquals(1, keys(model).size());
        Key key = keys(model).get(0);
        char[][] map = model.map;
        boolean[][] blocked = new boolean[map.length][map[0].length];
        for (NPC e : model.getEntities()) {
            if (e instanceof Chest || e instanceof Merchant || e instanceof Stairs) {
                blocked[e.getY() / 40][e.getX() / 40] = true;
            }
        }
        boolean[][] seen = new boolean[map.length][map[0].length];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{model.getPlayer().getX() / 40, model.getPlayer().getY() / 40});
        while (!queue.isEmpty()) {
            int[] t = queue.remove();
            int x = t[0];
            int y = t[1];
            if (y < 0 || x < 0 || y >= map.length || x >= map[0].length
                    || seen[y][x] || map[y][x] == '*') {
                continue;
            }
            seen[y][x] = true;
            if (!blocked[y][x]) {
                queue.add(new int[]{x + 1, y});
                queue.add(new int[]{x - 1, y});
                queue.add(new int[]{x, y + 1});
                queue.add(new int[]{x, y - 1});
            }
        }
        assertTrue("key reachable", seen[key.getY() / 40][key.getX() / 40]);
        assertTrue("stairs reachable", seen[stairs.getY() / 40][stairs.getX() / 40]);
    }
}
