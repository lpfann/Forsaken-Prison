package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SkillTreeLayoutTest {

    /** {Breite, Höhe} in dp: beide Zielgeräte, je mit und ohne Kameraloch-Rand. */
    private static final int[][] SCREENS = {
            {994, 452}, {944, 452}, {914, 411}, {862, 411}};

    @Test
    public void everythingFitsBothTargetScreensWithoutScrolling() {
        for (int[] screen : SCREENS) {
            SkillTreeLayout l = SkillTreeLayout.forContent(screen[0], screen[1]);
            String id = screen[0] + "x" + screen[1];
            assertFalse(id, l.scrolls());
            assertEquals(id, screen[0], 2 * SkillTreeLayout.PADDING + l.treeWidth
                    + SkillTreeLayout.GAP + l.detailWidth);
            assertTrue(id, l.detailWidth >= 216);
            for (Skill s : Skill.values()) {
                SkillTreeLayout.Box box = l.nodes.get(s);
                SkillTreeLayout.Box column = l.columns[s.branch.ordinal()];
                assertTrue(id + " " + s, box.width >= 48 && box.height >= 48);
                assertTrue(id + " " + s, box.x >= column.x
                        && box.x + box.width <= column.x + column.width);
                assertTrue(id + " " + s, box.y >= SkillTreeLayout.COLUMN_HEADER_HEIGHT
                        && box.bottom() <= l.viewportHeight);
            }
        }
    }

    @Test
    public void nodesNeverOverlapAndSitBelowTheirPrerequisite() {
        for (int[] screen : SCREENS) {
            SkillTreeLayout l = SkillTreeLayout.forContent(screen[0], screen[1]);
            for (Skill a : Skill.values()) {
                SkillTreeLayout.Box box = l.nodes.get(a);
                for (Skill b : Skill.values()) {
                    SkillTreeLayout.Box other = l.nodes.get(b);
                    assertTrue(a + "/" + b, a == b || box.x + box.width <= other.x
                            || other.x + other.width <= box.x || box.bottom() <= other.y
                            || other.bottom() <= box.y);
                }
                if (a.prerequisite() != null) {
                    assertTrue(a.name(), l.nodes.get(a.prerequisite()).bottom() < box.y);
                }
                assertTrue(SkillTreeLayout.tier(a) < SkillTreeLayout.TIERS);
            }
        }
    }

    @Test
    public void verySmallScreensScrollInsteadOfShrinkingTargets() {
        SkillTreeLayout l = SkillTreeLayout.forContent(800, 320);
        assertTrue(l.scrolls());
        assertTrue(l.nodes.get(Skill.KRAFT).height >= 48);
    }

    @Test
    public void statesAreNamedInWords() {
        MainModel model = new MainModel();
        Player p = model.getPlayer();
        assertEquals("kein Punkt", SkillTreeText.status(p, Skill.KRAFT)[0]);
        while (p.getLvl() < 4) {
            p.increaseLevel();
        }
        assertEquals("+ lernbar", SkillTreeText.status(p, Skill.KRAFT)[0]);
        assertEquals("ab Stufe 6", SkillTreeText.status(p, Skill.HINRICHTEN)[0]);
        assertEquals("benötigt", SkillTreeText.status(p, Skill.SCHWERE_HIEBE)[0]);
        assertEquals("Rohe Kraft", SkillTreeText.status(p, Skill.SCHWERE_HIEBE)[1]);
        p.learn(Skill.KRAFT);
        assertEquals("✓ gelernt", SkillTreeText.status(p, Skill.KRAFT)[0]);
        assertEquals("Rohe Kraft, passiv, Kämpfer, gelernt",
                SkillTreeText.contentDescription(p, Skill.KRAFT));
        assertEquals(1, SkillTreeText.spent(p, Skill.Branch.KAEMPFER));
        assertEquals("Mana: 18\nAbklingzeit: 4,5 s",
                SkillTreeText.cost(p, Skill.WIRBELSCHLAG));
        assertEquals("✓ Stufe 3\n✓ Rohe Kraft",
                SkillTreeText.requirements(p, Skill.WIRBELSCHLAG));
    }

    @Test
    public void everySkillHasAnIcon() {
        for (Skill s : Skill.values()) {
            assertTrue(s.name(), SkillIcons.path(s).startsWith("M")
                    || SkillIcons.path(s).startsWith("O"));
        }
    }
}
