package com.lpfann.forsakenprison;

import java.util.LinkedHashMap;
import java.util.Map;

import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

/**
 * Vermächtnis: Seelensteine, dauerhafte Verbesserungen und Rekorde über Läufe hinweg.
 * Der ganze Stand ist ein einziger String, damit Gutschrift und Laufmarke
 * gemeinsam (atomar) gespeichert werden.
 */
final class LegacyBank {

    interface Store {
        String read();

        /** Muss beim Rücksprung dauerhaft gespeichert sein. */
        void write(String value);
    }

    enum Upgrade {
        MAX_HP("Lebenskraft", "+10 maximale HP", 6, 12, 20, 30, 45),
        POTION("Feldflasche", "+1 kleiner Heiltrank zu Beginn", 8, 18, 35),
        COINS("Notgroschen", "+25 Münzen zu Beginn", 8, 16, 28, 45),
        MANA_REGEN("Seelenquell", "+0,4 Mana pro Sekunde", 10, 22, 40),
        DODGE("Geschmeidigkeit", "Ausweichrolle lädt 0,15 s schneller", 12, 25, 45),
        SKILL_POINT("Erinnerung", "+1 Fertigkeitspunkt zu Beginn", 60);

        final String title;
        final String description;
        private final int[] prices;

        Upgrade(String title, String description, int... prices) {
            this.title = title;
            this.description = description;
            this.prices = prices;
        }

        int maxLevel() {
            return prices.length;
        }

        /** Preis der Stufe {@code owned + 1}. */
        int price(int owned) {
            return prices[owned];
        }
    }

    /** Stand eines beendeten Laufs. */
    static final class RunResult {
        final long runId;
        final int depth, miniBosses, bosses, coins, level;

        /** Entwickler-Lauf: zählt weder für Steine noch für Rekorde. */
        boolean cheated;

        RunResult(long runId, int depth, int miniBosses, int bosses, int coins, int level) {
            this.runId = runId;
            this.depth = depth;
            this.miniBosses = miniBosses;
            this.bosses = bosses;
            this.coins = coins;
            this.level = level;
        }
    }

    static final class Award {
        /** Für diesen Lauf gutgeschriebene Steine. */
        final int stones;
        /** false: schon früher gutgeschrieben (Sieg oder neu geladener Stand). */
        final boolean fresh;

        boolean cheated;

        Award(int stones, boolean fresh) {
            this.stones = stones;
            this.fresh = fresh;
        }
    }

    static final class Profile {
        int stones, bestDepth, bestBosses, bestLevel;
        private final int[] levels = new int[Upgrade.values().length];
        /** Abgerechnete Läufe mit ihrer Gutschrift, ältester zuerst. */
        private final LinkedHashMap<Long, Integer> awarded = new LinkedHashMap<>();

        int level(Upgrade u) {
            return levels[u.ordinal()];
        }
    }

    private static final int REMEMBERED_RUNS = 50;
    private static final int COINS_PER_STONE = 25;
    private static final int MAX_COIN_STONES = 10;
    /** Gemeinsam für alle Instanzen: Spiel-Thread und UI ändern denselben Stand. */
    private static final Object LOCK = new Object();

    private final Store store;

    LegacyBank(Store store) {
        this.store = store;
    }

    static int stonesFor(int depth, int miniBosses, int bosses, int coins) {
        return 3 * Math.max(0, depth - 1) + 3 * miniBosses + 12 * bosses
                + Math.min(MAX_COIN_STONES, Math.max(0, coins) / COINS_PER_STONE);
    }

    static RunResult resultOf(MainModel model) {
        Player p = model.getPlayer();
        RunResult run = new RunResult(model.getRunId(), model.getCurrentDungeonLevel(),
                model.getMiniBossesDefeated(), model.getBossesDefeated(),
                Math.max(0, p.getCoins() - model.getStartCoins()), p.getLvl());
        run.cheated = model.isCheated();
        return run;
    }

    /** Nur für den Entwickler-Modus. */
    void addStones(int amount) {
        synchronized (LOCK) {
            Profile p = decode(store.read());
            p.stones = Math.max(0, p.stones + amount);
            store.write(encode(p));
        }
    }

    Profile profile() {
        synchronized (LOCK) {
            return decode(store.read());
        }
    }

    /** Schreibt die Steine eines Laufs höchstens einmal gut; Rekorde immer. */
    Award settle(RunResult run) {
        if (run.cheated) {
            Award none = new Award(0, false);
            none.cheated = true;
            return none;
        }
        synchronized (LOCK) {
            Profile p = decode(store.read());
            String before = encode(p);
            Integer earlier = p.awarded.get(run.runId);
            int stones = earlier != null ? earlier
                    : stonesFor(run.depth, run.miniBosses, run.bosses, run.coins);
            if (earlier == null) {
                p.stones += stones;
                p.awarded.put(run.runId, stones);
                while (p.awarded.size() > REMEMBERED_RUNS) {
                    p.awarded.remove(p.awarded.keySet().iterator().next());
                }
            }
            p.bestDepth = Math.max(p.bestDepth, run.depth);
            p.bestBosses = Math.max(p.bestBosses, run.bosses);
            p.bestLevel = Math.max(p.bestLevel, run.level);
            String after = encode(p);
            if (!after.equals(before)) {
                store.write(after);
            }
            return new Award(stones, earlier == null);
        }
    }

    boolean buy(Upgrade u) {
        synchronized (LOCK) {
            Profile p = decode(store.read());
            int owned = p.level(u);
            if (owned >= u.maxLevel() || p.stones < u.price(owned)) {
                return false;
            }
            p.stones -= u.price(owned);
            p.levels[u.ordinal()]++;
            store.write(encode(p));
            return true;
        }
    }

    /** Nur auf ein frisches Modell anwenden. */
    void applyTo(MainModel model) {
        Profile p = profile();
        model.applyStartBonus(10 * p.level(Upgrade.MAX_HP), p.level(Upgrade.POTION),
                25 * p.level(Upgrade.COINS), 0.4 * p.level(Upgrade.MANA_REGEN),
                150 * p.level(Upgrade.DODGE), p.level(Upgrade.SKILL_POINT));
    }

    private static String encode(Profile p) {
        StringBuilder s = new StringBuilder();
        s.append("stones=").append(p.stones)
                .append(";depth=").append(p.bestDepth)
                .append(";bosses=").append(p.bestBosses)
                .append(";level=").append(p.bestLevel);
        for (Upgrade u : Upgrade.values()) {
            s.append(';').append(u.name()).append('=').append(p.level(u));
        }
        for (Map.Entry<Long, Integer> e : p.awarded.entrySet()) {
            s.append(";run:").append(e.getKey()).append('=').append(e.getValue());
        }
        return s.toString();
    }

    /** Unbekannte oder kaputte Einträge werden übersprungen. */
    private static Profile decode(String data) {
        Profile p = new Profile();
        if (data == null) {
            return p;
        }
        for (String entry : data.split(";")) {
            int eq = entry.indexOf('=');
            if (eq < 0) {
                continue;
            }
            String key = entry.substring(0, eq);
            try {
                int value = Math.max(0, Integer.parseInt(entry.substring(eq + 1)));
                if (key.startsWith("run:")) {
                    p.awarded.put(Long.parseLong(key.substring(4)), value);
                } else if (key.equals("stones")) {
                    p.stones = value;
                } else if (key.equals("depth")) {
                    p.bestDepth = value;
                } else if (key.equals("bosses")) {
                    p.bestBosses = value;
                } else if (key.equals("level")) {
                    p.bestLevel = value;
                } else {
                    Upgrade u = Upgrade.valueOf(key);
                    p.levels[u.ordinal()] = Math.min(u.maxLevel(), value);
                }
            } catch (IllegalArgumentException ignored) {
                // Eintrag verwerfen
            }
        }
        return p;
    }
}
