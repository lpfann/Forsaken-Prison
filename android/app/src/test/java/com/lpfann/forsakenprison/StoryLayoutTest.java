package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StoryLayoutTest {

    private static final String[] PARAGRAPHS = {
            "Du bist ein abgebrannter Abenteurer — pleite, ohne Ruhm und mit einer letzten Münze in der Tasche. In einer verrauchten Taverne am Fuße der Berge hörst du das Geflüster der Fuhrleute: Tief in den Klippen liege ein verfluchtes Gefängnis, erbaut von einem längst vergessenen Orden. Wer seine Kammern betritt, soll auf Gold, alte Waffen und vergessene Schätze stoßen. Doch niemand, der hinabstieg, kehrte je zurück.",
            "Du zögerst nicht lange. Du kaufst Proviant, schärfst deine Klinge und brichst noch in derselben Nacht auf.",
            "Nach Tagen des Marsches ragt ein kahler Berg vor dir auf. In einem Tal zu seinen Füßen rotten verfallene Steinbauten vor sich hin, vom Wind zerfressen. Zwischen Wurzeln und Geröll findest du schließlich eine halb verfallene Tür, die in den Fels geschlagen wurde.",
            "Du stemmst dich gegen das morsche Holz. Ein kalter Luftzug streift dein Gesicht — und aus der Dunkelheit dahinter flackert ein schwaches Licht."
    };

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
        assertEquals(1, 1);
    }

    @Test
    public void wideStoryFitsWithoutScrollingAt2400x1080And1920x1080() {
        float[][] viewports = {
                {914f, 355f},
                {865f, 355f},
                {731f, 411f},
                {682f, 355f}, // 1920x1080@420 inkl. Cutout-/Gesten-Insets
                {800f, 360f}
        };
        String[] left = {PARAGRAPHS[0]};
        String[] right = {PARAGRAPHS[1], PARAGRAPHS[2], PARAGRAPHS[3]};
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
