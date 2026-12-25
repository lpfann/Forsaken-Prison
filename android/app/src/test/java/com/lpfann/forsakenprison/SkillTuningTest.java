package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.SkillTuning;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SkillTuningTest {

    /** Sekunden zwischen zwei Einsätzen, wenn nur Regeneration Mana nachliefert. */
    private static double interval(Skill s, double cost, double regen) {
        return Math.max(s.cooldownMs / 1000.0, cost / regen);
    }

    private static double plain(Skill s) {
        return interval(s, s.mana, SkillTuning.MANA_REGEN);
    }

    @Test
    public void sustainedUseHitsTheTargets() {
        for (Skill s : new Skill[]{Skill.WIRBELSCHLAG, Skill.FAECHERSCHUSS}) {
            assertTrue(s + " " + plain(s), plain(s) >= 4 && plain(s) <= 5);
        }
        assertTrue(plain(Skill.PFEILHAGEL) >= 6 && plain(Skill.PFEILHAGEL) <= 7);
        assertTrue(plain(Skill.BARRIERE) >= 14 && plain(Skill.BARRIERE) <= 15);
    }

    /** Sparsamkeit, Meditation und alle dauerhaften Aufwertungen zusammen. */
    @Test
    public void barrierNeverComesCloseToPermanent() {
        int upgrades = LegacyBank.Upgrade.MANA_REGEN.maxLevel();
        double seconds = interval(Skill.BARRIERE,
                Skill.BARRIERE.mana * SkillTuning.SPARSAM_PERCENT / 100,
                SkillTuning.MEDITATION_REGEN + 0.4 * upgrades);
        assertTrue(SkillTuning.BARRIERE_MS / 1000.0 / seconds <= 0.25);
    }

    @Test
    public void advancedSkillsOutdamageABasicHit() {
        assertTrue(SkillTuning.WIRBEL_PERCENT >= 150);
        assertTrue(SkillTuning.FAECHER_PERCENT >= 150);
        assertTrue(SkillTuning.HAGEL_PERCENT >= 200);
    }

    @Test
    public void descriptionsNameTheRealValues() {
        has(Skill.KRAFT, "+" + SkillTuning.KRAFT_PERCENT + "%");
        has(Skill.SCHWERE_HIEBE, SkillTuning.HIEBE_PIERCE_PERCENT + "%", "0,6 s");
        has(Skill.PRAEZISION, "+" + SkillTuning.CRIT_CHANCE_PERCENT + "%");
        has(Skill.WIRBELSCHLAG, SkillTuning.WIRBEL_PERCENT + "%");
        has(Skill.BLUTRAUSCH, SkillTuning.BLUT_LEECH_PERCENT + "%",
                SkillTuning.BLUT_KILL_HEAL + " LP");
        has(Skill.HINRICHTEN, SkillTuning.HINRICHTEN_PERCENT + "%",
                SkillTuning.HINRICHTEN_BELOW_PERCENT + "%");
        has(Skill.BERSERKER, SkillTuning.BERSERKER_PERCENT + "%",
                SkillTuning.BERSERKER_BELOW_PERCENT + "%");
        has(Skill.SCHARFSCHUETZE, SkillTuning.BOW_PERCENT + "%");
        has(Skill.DURCHSCHLAG, SkillTuning.PIERCE_KEEP_PERCENT + "%");
        has(Skill.ABPRALLER, SkillTuning.SPLINTER_PERCENT + "%");
        has(Skill.FAECHERSCHUSS, SkillTuning.FAECHER_PERCENT + "%", "5 Pfeile", "7");
        has(Skill.FLINKE_FUESSE, "1,8 s", "2,5 s");
        has(Skill.JAEGERAUGE, SkillTuning.JAEGERAUGE_PERCENT + "%");
        has(Skill.PFEILHAGEL, SkillTuning.HAGEL_PERCENT + "%");
        has(Skill.SPARSAM, "25%");
        has(Skill.ZAEHIGKEIT, "+" + SkillTuning.ZAEHIGKEIT_HP);
        has(Skill.DICKE_HAUT, "+" + SkillTuning.HAUT_DEFENCE);
        has(Skill.MEDITATION, "6 statt 4");
        has(Skill.BARRIERE, "3 s", SkillTuning.BARRIERE_HEAL_PERCENT + "%",
                SkillTuning.BARRIERE_WAVE_PERCENT + "%");
        has(Skill.ALCHEMIE, SkillTuning.ALCHEMIE_PERCENT + "%", "0,5%");
        has(Skill.DORNEN, SkillTuning.DORNEN_PERCENT + "%");
        has(Skill.VERGELTUNG, "x" + SkillTuning.VERGELTUNG_FACTOR,
                SkillTuning.VERGELTUNG_DAMAGE_PERCENT + "%");
    }

    private static void has(Skill s, String... parts) {
        for (String part : parts) {
            assertTrue(s + ": " + s.description, s.description.contains(part));
        }
    }

    @Test
    public void oldOrdinalsAreUnchangedAndPrerequisitesShareTheBranch() {
        String[] old = {"KRAFT", "SCHWERE_HIEBE", "PRAEZISION", "WIRBELSCHLAG", "BLUTRAUSCH",
                "SCHARFSCHUETZE", "DURCHSCHLAG", "ABPRALLER", "FAECHERSCHUSS", "FLINKE_FUESSE",
                "JAEGERAUGE", "PFEILHAGEL", "SPARSAM", "ZAEHIGKEIT", "DICKE_HAUT", "MEDITATION",
                "BARRIERE", "ALCHEMIE"};
        for (int i = 0; i < old.length; i++) {
            assertEquals(old[i], Skill.values()[i].name());
        }
        for (Skill s : Skill.values()) {
            if (s.prerequisite() != null) {
                assertEquals(s.branch, s.prerequisite().branch);
                assertTrue(s.name(), s.prerequisite().heroLevel <= s.heroLevel);
            }
        }
    }

    /** Ein Pfad passt in 13 Punkte mit Rest für einen zweiten, aber nie alles. */
    @Test
    public void aFullPathLeavesPointsToDip() {
        for (Skill.Branch b : Skill.Branch.values()) {
            int size = 0;
            for (Skill s : Skill.values()) {
                size += s.branch == b ? 1 : 0;
            }
            assertTrue(b.name(), size >= 7 && size <= 9);
        }
        assertTrue(Skill.values().length > 13 + LegacyBank.Upgrade.SKILL_POINT.maxLevel());
    }

    @Test
    public void shorterCooldownArrayIsGrownAndSkillsSurviveSaving() throws Exception {
        MainModel model = new MainModel();
        Player p = model.getPlayer();
        while (p.getLvl() < 14) {
            p.increaseLevel();
        }
        assertTrue(p.learn(Skill.ZAEHIGKEIT));
        assertTrue(p.learn(Skill.DICKE_HAUT));
        assertTrue(p.learn(Skill.DORNEN));
        Field field = Player.class.getDeclaredField("skillCooldowns");
        field.setAccessible(true);
        field.set(p, new double[18]);
        assertEquals(0, p.getCooldownLeft(Skill.BERSERKER), 0);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream o = new ObjectOutputStream(out)) {
            o.writeObject(model);
        }
        MainModel loaded = (MainModel) new ObjectInputStream(
                new ByteArrayInputStream(out.toByteArray())).readObject();
        assertTrue(loaded.getPlayer().hasSkill(Skill.DORNEN));
        assertEquals(0, loaded.getPlayer().getCooldownLeft(Skill.VERGELTUNG), 0);
    }
}
