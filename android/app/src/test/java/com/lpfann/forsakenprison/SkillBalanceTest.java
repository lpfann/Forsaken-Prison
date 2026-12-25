package com.lpfann.forsakenprison;

import org.junit.BeforeClass;
import org.junit.Test;

import Spiel.model.Skill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Vergleich der drei Zweige im geskripteten Kampf. */
public class SkillBalanceTest {

    private static final int SEEDS = 24;
    private static final int G = BalanceSim.GROUP;
    private static final int B = BalanceSim.BOSS;
    private static final int C = BalanceSim.CRAMPED;

    /** {Heldenstufe, Ebene, Kampfplatz, weicht aus}. */
    private static final int[][] FIGHTS = {
            {6, 3, G, 1}, {6, 5, B, 1}, {10, 6, G, 1}, {10, 5, B, 1}, {10, 10, B, 1},
            {14, 9, G, 1}, {14, 10, B, 1},
            // Enge Kammer ohne Ausweichen: die Nische der Zähigkeit.
            {6, 3, C, 0}, {10, 6, C, 0}, {14, 9, C, 0}};

    /** Schnellster Zweig gegen den Boss der Ebene 5 vor dem Umbau: Stufe 6 und 10. */
    private static final double[] OLD_FLOOR5_SECONDS = {15.8, 11.4};

    private static final int KAE = 0;
    private static final int JAE = 1;
    private static final int UEB = 2;

    private static BalanceSim.Result[][] results;

    @BeforeClass
    public static void fight() throws Exception {
        results = new BalanceSim.Result[FIGHTS.length][3];
        String[] arenas = {"group  ", "boss   ", "cramped"};
        for (int i = 0; i < FIGHTS.length; i++) {
            int[] f = FIGHTS[i];
            StringBuilder line = new StringBuilder("BAL L" + f[0] + " floor" + f[1] + " "
                    + arenas[f[2]]);
            for (Skill.Branch b : Skill.Branch.values()) {
                BalanceSim.Result r =
                        BalanceSim.average(b, f[0], f[1], f[2], f[3] == 1, SEEDS);
                results[i][b.ordinal()] = r;
                line.append(String.format("  %s %.1fs %.0f%%hp d%d", b.name().substring(0, 3),
                        r.seconds, 100 * r.share, r.deaths));
            }
            System.out.println(line);
        }
    }

    /** Zeit mal (1 + verlorener LP-Anteil), je Kampf zum besten Zweig. */
    @Test
    public void noPathIsMoreThanAQuarterWorseOverall() {
        double[] overall = new double[3];
        for (BalanceSim.Result[] fight : results) {
            double best = Double.MAX_VALUE;
            for (BalanceSim.Result r : fight) {
                best = Math.min(best, r.seconds * (1 + r.share));
            }
            for (int b = 0; b < 3; b++) {
                overall[b] += fight[b].seconds * (1 + fight[b].share) / best / results.length;
            }
        }
        double best = Math.min(overall[0], Math.min(overall[1], overall[2]));
        for (int b = 0; b < 3; b++) {
            System.out.println("BAL overall " + Skill.Branch.values()[b] + " " + overall[b] / best);
            assertTrue(Skill.Branch.values()[b] + " " + overall[b] / best, overall[b] <= 1.25 * best);
        }
    }

    @Test
    public void everyPathWinsItsNiche() {
        // Kämpfer: Nahkampf-Burst gegen die späten Bosse.
        assertTrue(results[6][KAE].seconds < results[6][JAE].seconds);
        assertTrue(results[6][KAE].seconds < results[6][UEB].seconds);
        // Jäger: räumt Gruppen am schnellsten und wird gegen Bosse kaum getroffen.
        assertTrue(results[2][JAE].seconds < results[2][KAE].seconds);
        assertTrue(results[2][JAE].seconds < results[2][UEB].seconds);
        assertTrue(results[4][JAE].share < results[4][UEB].share);
        // Überlebender: in der engen Kammer (Dornen, Welle) am schnellsten fertig.
        for (int i = 7; i < FIGHTS.length; i++) {
            assertTrue("fight " + i, results[i][UEB].seconds < results[i][KAE].seconds);
            assertTrue("fight " + i, results[i][UEB].seconds < results[i][JAE].seconds);
        }
    }

    @Test
    public void nobodyDies() {
        for (BalanceSim.Result[] fight : results) {
            for (BalanceSim.Result r : fight) {
                assertEquals(0, r.deaths);
            }
        }
    }

    @Test
    public void floor5BossKeepsItsLength() {
        int[] fights = {1, 3};
        for (int i = 0; i < fights.length; i++) {
            for (BalanceSim.Result r : results[fights[i]]) {
                assertTrue(r.seconds + " vs " + OLD_FLOOR5_SECONDS[i],
                        r.seconds >= 0.85 * OLD_FLOOR5_SECONDS[i]);
            }
        }
    }
}
