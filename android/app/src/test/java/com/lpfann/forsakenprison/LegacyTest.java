package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class LegacyTest {

    private static final class MemoryStore implements LegacyBank.Store {
        String data;
        int writes;

        @Override
        public String read() {
            return data;
        }

        @Override
        public void write(String value) {
            data = value;
            writes++;
        }
    }

    private static LegacyBank.RunResult run(long id, int depth, int mini, int boss,
                                            int coins, int level) {
        return new LegacyBank.RunResult(id, depth, mini, boss, coins, level);
    }

    @Test
    public void stonesFromDepthBossesAndCoins() {
        assertEquals(0, LegacyBank.stonesFor(1, 0, 0, 0));
        assertEquals(3 * 4 + 2 * 3 + 12 + 4, LegacyBank.stonesFor(5, 2, 1, 100));
        assertEquals("Münzen sind gedeckelt", 10, LegacyBank.stonesFor(1, 0, 0, 100000));
    }

    @Test
    public void typicalRunBuysFirstUpgrade() {
        LegacyBank bank = new LegacyBank(new MemoryStore());
        bank.settle(run(1, 3, 0, 0, 30, 3));
        assertTrue(bank.buy(LegacyBank.Upgrade.MAX_HP));
    }

    @Test
    public void runIsAwardedOnceEvenAfterRelaunch() {
        MemoryStore store = new MemoryStore();
        LegacyBank.Award first = new LegacyBank(store).settle(run(7, 4, 1, 0, 0, 4));
        assertTrue(first.fresh);
        assertEquals(12, first.stones);
        LegacyBank relaunched = new LegacyBank(store);
        LegacyBank.Award again = relaunched.settle(run(7, 9, 3, 1, 500, 8));
        assertFalse(again.fresh);
        assertEquals(12, again.stones);
        assertEquals(12, relaunched.profile().stones);
        // Rekorde zählen trotzdem (Endlosmodus nach dem Sieg).
        assertEquals(9, relaunched.profile().bestDepth);
        assertEquals(1, relaunched.profile().bestBosses);
        assertEquals(8, relaunched.profile().bestLevel);
    }

    @Test
    public void unchangedSettleDoesNotWrite() {
        MemoryStore store = new MemoryStore();
        LegacyBank bank = new LegacyBank(store);
        bank.settle(run(3, 2, 0, 0, 0, 2));
        bank.settle(run(3, 2, 0, 0, 0, 2));
        assertEquals(1, store.writes);
    }

    @Test
    public void pricesRiseAndLevelsAreCapped() {
        for (LegacyBank.Upgrade u : LegacyBank.Upgrade.values()) {
            for (int i = 1; i < u.maxLevel(); i++) {
                assertTrue(u.price(i) > u.price(i - 1));
            }
        }
        LegacyBank bank = new LegacyBank(new MemoryStore());
        assertFalse(bank.buy(LegacyBank.Upgrade.SKILL_POINT));
        bank.settle(run(1, 100, 0, 0, 0, 20));
        assertTrue(bank.buy(LegacyBank.Upgrade.SKILL_POINT));
        assertFalse(bank.buy(LegacyBank.Upgrade.SKILL_POINT));
        assertEquals(297 - 60, bank.profile().stones);
        assertEquals(1, bank.profile().level(LegacyBank.Upgrade.SKILL_POINT));
    }

    @Test
    public void damagedDataFallsBackToEmpty() {
        MemoryStore store = new MemoryStore();
        store.data = "kaputt;;x=y";
        assertEquals(0, new LegacyBank(store).profile().stones);
    }

    @Test
    public void upgradesApplyToNewRunAndSurviveSaving() throws Exception {
        LegacyBank bank = new LegacyBank(new MemoryStore());
        bank.settle(run(1, 100, 0, 0, 0, 20));
        for (LegacyBank.Upgrade u : LegacyBank.Upgrade.values()) {
            assertTrue(bank.buy(u));
        }
        MainModel model = new MainModel();
        Player p = model.getPlayer();
        int dodge = p.getDodgeCooldown();
        bank.applyTo(model);
        assertEquals(110, p.getMaxhp());
        assertEquals(110, p.getHp());
        assertEquals(1, p.getSmallpotions());
        assertEquals(25, p.getCoins());
        assertEquals(1, p.getSkillPoints());
        assertEquals(dodge - 150, p.getDodgeCooldown());
        assertEquals("Startmünzen geben keine Steine", 0, LegacyBank.resultOf(model).coins);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(model);
        }
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            MainModel loaded = (MainModel) in.readObject();
            assertEquals(model.getRunId(), loaded.getRunId());
            assertEquals(1, loaded.getPlayer().getSkillPoints());
            assertEquals(dodge - 150, loaded.getPlayer().getDodgeCooldown());
        }
    }

    @Test
    public void everyNewRunHasItsOwnId() {
        assertNotEquals(new MainModel().getRunId(), new MainModel().getRunId());
    }
}
