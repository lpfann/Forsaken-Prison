package com.lpfann.forsakenprison;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import Spiel.model.Entities.Key;
import Spiel.model.Entities.NPC;
import Spiel.model.MainModel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WaypointReloadTest {
    private static final long SECOND = 1_000_000_000L;

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void reloadKeepsActiveTimeAndDerivesDiscoveryFromExploredFog() throws Exception {
        MainModel model = new MainModel();
        explore(model, model.getDungeon().getStairs());
        WaypointGuide guide = new WaypointGuide();
        WaypointTracker.update(guide, model, 0L);
        WaypointTracker.update(guide, model, 100 * SECOND);

        File save = folder.newFile();
        File sidecar = folder.newFile();
        AtomicSaveFile.writeObject(save, model);
        WaypointTracker.save(sidecar, guide, model);
        MainModel loaded = (MainModel) AtomicSaveFile.readObject(save);
        ModelLifecycle.prepareForDisplay(loaded);
        // Der Schlüssel kann zufällig in Sichtweite liegen; er gilt hier als unentdeckt.
        for (NPC e : loaded.getEntities()) {
            if (e instanceof Key) {
                loaded.getUnseenFogofwar()[e.getY() / 40][e.getX() / 40] = true;
            }
        }
        WaypointGuide restored = new WaypointGuide();
        WaypointTracker.restore(sidecar, restored, loaded);
        WaypointTracker.update(restored, loaded, 0L);

        assertEquals(100_000L, restored.getActiveElapsedMillis());
        assertTrue(restored.isStairsDiscovered());
        assertEquals(WaypointGuide.Icon.STAIRS, restored.getIcon());
        WaypointTracker.update(restored, loaded, 80 * SECOND);
        assertEquals(WaypointGuide.Icon.KEY, restored.getIcon());
    }

    @Test
    public void anotherGameDoesNotInheritTheStoredTime() throws Exception {
        MainModel model = new MainModel();
        WaypointGuide guide = new WaypointGuide();
        WaypointTracker.update(guide, model, 100 * SECOND);
        File sidecar = folder.newFile();
        WaypointTracker.save(sidecar, guide, model);

        MainModel other = new MainModel();
        WaypointGuide restored = new WaypointGuide();
        WaypointTracker.restore(sidecar, restored, other);
        WaypointTracker.update(restored, other, 0L);

        assertEquals(0L, restored.getActiveElapsedMillis());
    }

    @Test
    public void newLevelResetsTheTime() {
        MainModel model = new MainModel();
        WaypointGuide guide = new WaypointGuide();
        WaypointTracker.update(guide, model, 100 * SECOND);
        model.changeLevel();
        WaypointTracker.update(guide, model, 0L);

        assertEquals(0L, guide.getActiveElapsedMillis());
    }

    @Test
    public void exploredKeyIsShownAfterThirtySeconds() {
        MainModel model = new MainModel();
        for (NPC e : model.getEntities()) {
            if (e instanceof Key) {
                explore(model, e);
            }
        }
        WaypointGuide guide = new WaypointGuide();
        WaypointTracker.update(guide, model, 29 * SECOND);
        assertTrue(guide.getIcon() != WaypointGuide.Icon.KEY);
        WaypointTracker.update(guide, model, SECOND);
        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());
    }

    private static void explore(MainModel model, NPC e) {
        model.getUnseenFogofwar()[e.getY() / 40][e.getX() / 40] = false;
    }
}
