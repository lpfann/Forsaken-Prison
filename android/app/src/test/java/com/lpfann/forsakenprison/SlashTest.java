package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.SlashTargeting;
import Spiel.model.Room;
import Spiel.model.Entities.Corpse;
import Spiel.model.Entities.Effect;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SlashTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 100, 0, "Testmonster", 'T', main);
            setXp(15);
        }
    }

    private static final class SoundRecorder implements Observer {
        final List<sounds> recorded = new ArrayList<>();

        @Override
        public void update(transEnum enu, MainModel mm) {
        }

        @Override
        public void update(char[][] map) {
        }

        @Override
        public void update(sounds s, long delta) {
            recorded.add(s);
        }

        int count(sounds sound) {
            int count = 0;
            for (sounds recordedSound : recorded) {
                if (recordedSound == sound) {
                    count++;
                }
            }
            return count;
        }
    }

    private static final class Fixture {
        final MainModel model = new MainModel();
        final Player player;
        final Room room;

        Fixture(MainModel.Richtung direction) {
            model.getEntities().clear();
            model.getEffects().clear();
            for (int y = 0; y < model.map.length; y++) {
                for (int x = 0; x < model.map[y].length; x++) {
                    model.map[y][x] = ' ';
                }
            }
            model.getDungeon().getRooms().clear();
            room = new Room(0, 0, 12, 12, model.getDungeon());

            player = model.getPlayer();
            player.setX(5 * 40);
            player.setY(5 * 40);
            player.setOrientierung(direction);
            player.setDelay(1000);
            player.setXp(0);
            player.setRoom(room);
            model.map[5][5] = 'P';
            model.getEntities().add(player);
            room.getEntities().add(player);
        }

        TestMonster monster(int tileX, int tileY) {
            TestMonster monster = new TestMonster(tileX, tileY, model);
            monster.setHp(100);
            monster.setDefence(0);
            monster.setRoom(room);
            model.map[tileY][tileX] = 'T';
            model.getEntities().add(monster);
            room.getEntities().add(monster);
            return monster;
        }
    }

    private static boolean hasEffect(MainModel model, String content, RGB color) {
        for (Effect effect : model.getEffects()) {
            if (content.equals(effect.getContent()) && color.equals(effect.getColor())) {
                return true;
            }
        }
        return false;
    }

    private static int corpseCount(MainModel model) {
        int count = 0;
        for (NPC entity : model.getEntities()) {
            if (entity instanceof Corpse) {
                count++;
            }
        }
        return count;
    }

    @Test
    public void slashHitsCenterAndBothAdjacentTilesInFirstFrontRow() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster left = f.monster(4, 6);
        TestMonster center = f.monster(5, 6);
        TestMonster right = f.monster(6, 6);

        f.player.slash();

        assertEquals(97, left.getHp());
        assertEquals(97, center.getHp());
        assertEquals(97, right.getHp());
    }

    @Test
    public void slashReachesSecondFrontRowButNotThirdRow() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster left = f.monster(4, 7);
        TestMonster center = f.monster(5, 7);
        TestMonster right = f.monster(6, 7);
        TestMonster tooFar = f.monster(5, 8);

        f.player.slash();

        assertEquals(97, left.getHp());
        assertEquals(97, center.getHp());
        assertEquals(97, right.getHp());
        assertEquals(100, tooFar.getHp());
    }

    @Test
    public void slashHitsAtMostFirstThreeTargetsInFrontRowOrder() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster first = f.monster(4, 6);
        TestMonster second = f.monster(5, 6);
        TestMonster third = f.monster(6, 6);
        TestMonster fourth = f.monster(5, 7);

        f.player.slash();

        assertEquals(97, first.getHp());
        assertEquals(97, second.getHp());
        assertEquals(97, third.getHp());
        assertEquals(100, fourth.getHp());
    }

    @Test
    public void slashDoesNotHitMonsterBehindWall() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        f.model.map[6][4] = '*';
        TestMonster behindWall = f.monster(4, 7);
        TestMonster visibleCenter = f.monster(5, 6);

        f.player.slash();

        assertEquals(100, behindWall.getHp());
        assertEquals(97, visibleCenter.getHp());
    }

    @Test
    public void slashUsesBasicAttackCooldownAndCannotBeSpammedForDamage() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster target = f.monster(5, 6);
        f.player.setDelay(500);

        f.player.slash();
        assertEquals(100, target.getHp());
        assertEquals(500, f.player.getDelay());

        f.player.setDelay(501);
        f.player.slash();
        assertEquals(97, target.getHp());
        assertEquals(0, f.player.getDelay());

        f.player.slash();
        assertEquals(97, target.getHp());
        assertEquals(0, f.player.getDelay());
    }

    @Test
    public void slashEmitsDistinctVisualEventButNotWhileCoolingDown() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        f.monster(5, 6);
        SoundRecorder recorder = new SoundRecorder();
        f.model.addObserver(recorder);

        f.player.slash();
        f.player.slash();

        assertEquals(1, recorder.count(Observer.sounds.slash));
    }

    /** Der normale Angriff darf den Feger-Effekt (sounds.slash) nicht auslösen. */
    @Test
    public void basicAttackSwingsWithoutSlashEvent() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        f.monster(5, 6);
        SoundRecorder recorder = new SoundRecorder();
        f.model.addObserver(recorder);

        f.player.setDelay(1000);
        f.player.attackmonster();

        assertEquals(1, recorder.count(Observer.sounds.swing));
        assertEquals(0, recorder.count(Observer.sounds.slash));
    }

    @Test
    public void slashUsesFacingAndExcludesBehindAndPureSideTiles() {
        Fixture f = new Fixture(MainModel.Richtung.RIGHT);
        TestMonster upper = f.monster(6, 4);
        TestMonster center = f.monster(6, 5);
        TestMonster lower = f.monster(6, 6);
        TestMonster behind = f.monster(4, 5);
        TestMonster pureSide = f.monster(5, 6);

        f.player.slash();

        assertEquals(97, upper.getHp());
        assertEquals(97, center.getHp());
        assertEquals(97, lower.getHp());
        assertEquals(100, behind.getHp());
        assertEquals(100, pureSide.getHp());
    }

    @Test
    public void slashDoesNotHitMonsterBehindClosedDoor() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        f.model.map[6][5] = 'D';
        TestMonster behindDoor = f.monster(5, 7);

        f.player.slash();

        assertEquals(100, behindDoor.getHp());
    }

    @Test
    public void slashDoesNotHitMonsterSharingClosedDoorTile() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster onDoor = f.monster(5, 6);
        f.model.map[6][5] = 'D';

        f.player.slash();

        assertEquals(100, onDoor.getHp());
    }

    @Test
    public void slashUsesPlayerDamageAndNormalDefenceMitigation() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster target = f.monster(5, 6);
        f.player.setDmg(9);
        target.setDefence(6); // DR = 6 / (3 * Level 1 + 6) = 2/3, also 3 Schaden.

        f.player.slash();

        assertEquals(97, target.getHp());
        assertTrue(target.isHit());
    }

    @Test
    public void slashKillsFewerThanThreeTargetsAndAwardsXpPerKill() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster first = f.monster(4, 6);
        TestMonster second = f.monster(5, 6);
        first.setHp(3);
        second.setHp(3);

        f.player.slash();

        assertTrue(first.getHp() <= 0);
        assertTrue(second.getHp() <= 0);
        assertTrue(first.isRemovethis());
        assertTrue(second.isRemovethis());
        assertEquals(30, f.player.getXp());
        assertTrue(hasEffect(f.model, "+15 XP", RGB.YELLOW));

        f.model.doSpiellogik();
        assertFalse(f.model.getEntities().contains(first));
        assertFalse(f.model.getEntities().contains(second));
        assertEquals(2, corpseCount(f.model));
    }

    @Test
    public void deadEnemiesDoNotConsumeTargetSlotsOrAwardXpAgain() {
        Fixture f = new Fixture(MainModel.Richtung.DOWN);
        TestMonster dead = f.monster(4, 6);
        dead.setHp(0);
        TestMonster second = f.monster(5, 6);
        TestMonster third = f.monster(6, 6);
        TestMonster fourth = f.monster(5, 7);

        f.player.slash();

        assertEquals(0, dead.getHp());
        assertEquals(97, second.getHp());
        assertEquals(97, third.getHp());
        assertEquals(97, fourth.getHp());
        assertEquals(0, f.player.getXp());
    }

    @Test
    public void slashAtMapEdgeFacingOutwardNeverThrowsAndSkipsOutOfBoundsTiles() {
        for (MainModel.Richtung dir : MainModel.Richtung.values()) {
            for (int corner = 0; corner < 4; corner++) {
                Fixture f = new Fixture(dir);
                int maxY = f.model.map.length - 1;
                int maxX = f.model.map[0].length - 1;
                int tx = (corner & 1) == 0 ? 0 : maxX;
                int ty = (corner & 2) == 0 ? 0 : maxY;
                f.model.map[5][5] = ' ';
                f.player.setX(tx * 40);
                f.player.setY(ty * 40);
                f.model.map[ty][tx] = 'P';

                List<Monster> targets = SlashTargeting.selectTargets(f.model, f.player);
                for (Monster m : targets) {
                    int mx = m.getX() / m.getFIELDSIZE();
                    int my = m.getY() / m.getFIELDSIZE();
                    assertTrue(mx >= 0 && mx <= maxX && my >= 0 && my <= maxY);
                }
                f.player.slash();
            }
        }
    }

    @Test
    public void slashFacingOutwardAtEdgeHitsNothingEvenWithInBoundsMonsterBehind() {
        Fixture f = new Fixture(MainModel.Richtung.UP);
        f.model.map[5][5] = ' ';
        f.player.setX(0);
        f.player.setY(0);
        f.model.map[0][0] = 'P';
        TestMonster behind = f.monster(0, 1);

        assertTrue(SlashTargeting.selectTargets(f.model, f.player).isEmpty());
        f.player.slash();
        assertEquals(100, behind.getHp());
    }
}
