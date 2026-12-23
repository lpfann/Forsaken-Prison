package com.lpfann.forsakenprison;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Pinnt das Auto-Wiederholen von Angriff/Schuss an die echte Modell-Cooldown:
 * Polling im Touch-Takt loest mehrere Treffer im Cooldown-Rhythmus aus,
 * schnelleres Aufrufen umgeht den Cooldown nicht.
 */
public class HoldAttackTest {

    private static final long TICK_MS = 16L;
    private static final long POLL_MS = 80L;
    private static final long DURATION_MS = 2000L;
    private static final int MIN_HIT_GAP_MS = 512; // >500ms braucht der Delay strikt
    private static final int MONSTER_HP = 10_000;
    private static final int HIT_DAMAGE = 3; // basedamage, keine Waffe

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, MONSTER_HP, 0, "Testmonster", 'T', main);
        }
    }

    private static final class Fixture {
        final MainModel model = new MainModel();
        final Player player;
        final TestMonster monster;

        Fixture() {
            model.getEntities().clear();
            model.getEffects().clear();
            for (int y = 0; y < model.map.length; y++) {
                for (int x = 0; x < model.map[y].length; x++) {
                    model.map[y][x] = ' ';
                }
            }
            player = model.getPlayer();
            player.setX(5 * 40);
            player.setY(5 * 40);
            player.setOrientierung(MainModel.Richtung.DOWN);
            player.setDelay(0);
            model.map[5][5] = 'P';

            // Random dungeon rooms carry random entities; replace them with one room
            // that deterministically contains player and monster.
            model.getDungeon().getRooms().clear();
            Room room = new Room(0, 0, 8, 8, model.getDungeon());
            player.setRoom(room);

            monster = new TestMonster(5, 6, model);
            monster.setHp(MONSTER_HP);
            monster.setDefence(0);
            model.map[6][5] = 'T';
            model.getEntities().add(monster);
            room.getEntities().add(monster);
            monster.setRoom(room);
        }

        void tick() {
            setDelta(TICK_MS * 1_000_000L);
            player.doLogic(TICK_MS * 1_000_000L);
        }

        void setDelta(long nanos) {
            try {
                Field delta = MainModel.class.getDeclaredField("delta");
                delta.setAccessible(true);
                delta.setLong(model, nanos);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("MainModel.delta nicht setzbar", e);
            }
        }

        int hits() {
            return (MONSTER_HP - monster.getHp()) / HIT_DAMAGE;
        }
    }

    /** Simuliert Ticks zu 16ms und ruft attackmonster alle pollMs auf; liefert Trefferzeitpunkte. */
    private static List<Integer> simulate(Fixture f, long pollMs) {
        List<Integer> hitTimes = new ArrayList<>();
        int lastHits = 0;
        for (long t = 0; t <= DURATION_MS; t += TICK_MS) {
            if (t % pollMs == 0) {
                f.player.attackmonster();
            }
            int hits = f.hits();
            if (hits > lastHits) {
                hitTimes.add((int) t);
                lastHits = hits;
            }
            f.tick();
        }
        return hitTimes;
    }

    private static void assertCooldownRespected(List<Integer> hitTimes) {
        assertTrue("Unerwartet viele Treffer in " + DURATION_MS + "ms: " + hitTimes,
                hitTimes.size() <= DURATION_MS / 500);
        for (int i = 1; i < hitTimes.size(); i++) {
            int gap = hitTimes.get(i) - hitTimes.get(i - 1);
            assertTrue("Trefferabstand " + gap + "ms verletzt den Cooldown: " + hitTimes,
                    gap >= MIN_HIT_GAP_MS);
        }
    }

    @Test
    public void holdRepeatCyclesAttacksAtCooldownCadence() {
        Fixture f = new Fixture();
        List<Integer> hitTimes = simulate(f, POLL_MS);

        assertTrue("Gehaltene Angriffe muessen mehrfach treffen: " + hitTimes,
                hitTimes.size() >= 3);
        assertCooldownRespected(hitTimes);
    }

    @Test
    public void fasterPollingCannotBypassCooldown() {
        Fixture f = new Fixture();
        List<Integer> hitTimes = simulate(f, TICK_MS);

        assertTrue("Treffer auch bei schnellem Polling: " + hitTimes,
                hitTimes.size() >= 3);
        assertCooldownRespected(hitTimes);

        // Viele Aufrufe ohne Cooldown-Fortschritt duerfen keinen weiteren Treffer erzeugen.
        f.player.setDelay(0);
        int hpBefore = f.monster.getHp();
        for (int i = 0; i < 50; i++) {
            f.player.attackmonster();
        }
        assertEquals(hpBefore, f.monster.getHp());
    }
}
