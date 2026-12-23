package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StoryLayoutTest {

    private static final String ORIGINAL_STORY =
            "Du bist ein erfolgloser Abenteurer auf der Suche nach Reichtum. "
                    + "Eines Tages hörst du in einer Taverne von einem verfluchten Gefängnis in den Bergen. "
                    + "Dort soll es viele Schätze zu finden geben, aber auch Gefahren! "
                    + "Schnell besorgst du dir Proviant und machst dich auf den Weg in die Gegend, wo das Gefängnis sein soll. "
                    + "Nach einigen Tagen kommst du an. "
                    + "Du siehst einen großen kahlen Berg. "
                    + "In einem Tal davor rotten einige Steinbauten vor sich hin. "
                    + "Du machst dich dort auf die Suche nach einem Eingang. "
                    + "Schließlich findest du eine zugewachsene und halb verfallene Tür in den Berg. "
                    + "Du überlegst nicht lange und stemmst die Tür auf und machst dich auf den Weg in die Dunkelheit...";

    @Test
    public void storyWordingMatchesOriginalWithoutInventedCopy() {
        String joined = String.join(" ", StoryContent.PARAGRAPHS);
        assertEquals(ORIGINAL_STORY, joined);
        assertFalse(joined.contains("Willkommen in Forsaken Prison"));
        assertFalse(joined.contains("abgebrannter Abenteurer"));
        assertFalse(joined.contains("Wer hinabsteigt"));
        assertEquals("Forsaken Prison", StoryContent.TITLE);
    }

    @Test
    public void wideViewportsUseTwoColumns() {
        assertTrue(StoryLayout.forContent(914f, 355f).twoColumn); // 2400x1080@420
        assertTrue(StoryLayout.forContent(865f, 355f).twoColumn); // 2400x1080@420 inkl. Insets
        assertTrue(StoryLayout.forContent(731f, 411f).twoColumn); // 1920x1080@420
        StoryLayout insetReduced = StoryLayout.forContent(682f, 355f); // 1920x1080@420 inkl. Insets
        assertTrue(insetReduced.twoColumn);
        assertTrue(insetReduced.dense);
    }

    @Test
    public void smallViewportFallsBackToScrollableSingleColumn() {
        StoryLayout compact = StoryLayout.forContent(640f, 360f); // 1280x720@320
        assertFalse(compact.twoColumn);
        assertTrue(compact.hintHeight > 0);
        assertFalse(compact.dense);
    }

    @Test
    public void originalStoryFitsWideLayoutsWithoutScrolling() {
        float[][] viewports = {
                {914f, 355f}, // 2400x1080@420
                {865f, 355f}, // 2400x1080@420 inkl. Insets
                {731f, 411f}, // 1920x1080@420
                {682f, 355f}, // 1920x1080@420 inkl. Cutout-/Gesten-Insets
                {800f, 360f}
        };
        String[] paragraphs = StoryContent.PARAGRAPHS;
        String[] left = {paragraphs[0]};
        String[] right = new String[paragraphs.length - 1];
        System.arraycopy(paragraphs, 1, right, 0, right.length);
        for (float[] vp : viewports) {
            float w = vp[0];
            float h = vp[1];
            StoryLayout m = StoryLayout.forContent(w, h);
            assertTrue("Viewport " + w + "x" + h + " muss zweispaltig sein", m.twoColumn);
            float budget = m.columnsBudgetDp(w, h);
            assertTrue("Spaltenbudget positiv", budget > 100f);
            assertTrue("Linke Spalte zu hoch: " + m.estimatedColumnHeightDp(w, left) + " > " + budget,
                    m.estimatedColumnHeightDp(w, left) <= budget);
            assertTrue("Rechte Spalte zu hoch: " + m.estimatedColumnHeightDp(w, right) + " > " + budget,
                    m.estimatedColumnHeightDp(w, right) <= budget);
            assertEquals(0, m.hintHeight);
            assertTrue(m.panelWidthDp(w) <= w - 2f * m.panelMarginH);
        }
    }

    @Test
    public void compact1280x720KeepsScrollableLayoutInsideScreen() {
        StoryLayout compact = StoryLayout.forContent(640f, 360f);
        assertFalse(compact.twoColumn);
        assertTrue(compact.hintHeight > 0);
        assertTrue(compact.panelWidthDp(640f) <= 640f - 2f * compact.panelMarginH);
        assertTrue(compact.panelWidthDp(640f) > 500f);
        assertTrue(compact.panelHeightDp(360f) <= 360f - 2f * compact.panelMarginV);
    }

    @Test
    public void panelStaysWithinScreenAndMaxWidth() {
        StoryLayout wide = StoryLayout.forContent(914f, 355f);
        assertTrue(wide.panelWidthDp(914f) <= 914f - 2f * wide.panelMarginH);
        assertTrue(wide.panelWidthDp(914f) <= wide.panelMaxWidth);
        StoryLayout compact = StoryLayout.forContent(640f, 360f);
        assertTrue(compact.panelWidthDp(640f) <= 640f - 2f * compact.panelMarginH);
        assertTrue(compact.panelWidthDp(640f) > 500f);
        assertTrue(wide.innerWidthDp(914f) > 2f * wide.columnWidthDp(914f));
        assertTrue(wide.columnsBudgetDp(914f, 355f) > 0f);
    }
}
