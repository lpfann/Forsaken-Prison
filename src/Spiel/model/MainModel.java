package Spiel.model;

/*
 * To change this template, choose Tools | Templates and open the template in
 * the editor.
 */
import Spiel.View.Observer;
import Spiel.View.Observer.sounds;
import Spiel.View.Observer.transEnum;
import Spiel.model.Entities.Arrow;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Explosion;
import Spiel.model.Entities.Corpse;
import Spiel.model.Entities.Effect;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Die Haupt-Model Klasse. Hier wird alles zusammengehalten
 * @author Lukas
 */
public class MainModel implements Subject, Serializable, Cloneable {

    private static final long serialVersionUID = 5390610026263711710L;

    /** Kantenlänge neuer Ebenen; geladene Ebenen behalten ihre Größe. */
    public static final int LEVEL_SIZE = 35;
    int breite = LEVEL_SIZE;
    int hoehe = LEVEL_SIZE;
    long delta = 0;
    long last = 0;
    long fps = 0;
    private final int FIELDSIZE = 40;
    public char[][] map;
    // Bestehendes serialisiertes Feld als Erkundungsgedächtnis (true = nie gesehen).
    // Dadurch bleiben alte Spielstände und das Serialisierungsformat kompatibel.
    private boolean[][] fogofwar = new boolean[hoehe][breite];
    private transient boolean[][] currentFogofwar;
    private Player player;
    private DungeonGenerator dungeon;
    public LinkedList<NPC> entities = new LinkedList<>();
    private LinkedList<NPC> tempEntities = new LinkedList<>();
    public LinkedList<Effect> effects = new LinkedList<>();
    private Stack<Room> visitedRooms = new Stack<>();
    private transient ArrayList<Observer> observer = new ArrayList<>();
    private boolean gameover;
    public static boolean fogofwarrepaint = true;
    public static boolean dungeonrepaint = true;
    private int currentDungeonLevel = 1;
    /** Restliche Schonfrist nach der Ankunft; alte Spielstände: 0. */
    private double arrivalGrace;
    /** Mittlerer Wert einer Münze dieser Ebene; alte Spielstände: 0. */
    private double coinValue;
    private static final double ARRIVAL_GRACE_MS = 3000;
    /** Sieg über den dritten Boss, der Siegbildschirm ist noch nicht bestätigt. */
    private boolean victoryPending;
    // Ab hier neu; alte Spielstände bekommen 0.
    private long runId;
    private int miniBossesDefeated, bossesDefeated, startCoins;
    /** Entwickler-Modus benutzt: der Lauf zählt nicht. */
    private boolean cheated;
    private transient boolean godMode;

    public boolean isCheated() {
        return cheated;
    }

    public void markCheated() {
        cheated = true;
    }

    public boolean isGodMode() {
        return godMode;
    }

    public void setGodMode(boolean godMode) {
        this.godMode = godMode;
    }

    /** Deckt das Erkundungsgedächtnis des ganzen Levels auf. */
    public void revealMap() {
        for (boolean[] row : fogofwar) {
            java.util.Arrays.fill(row, false);
        }
        fogofwarrepaint = true;
    }
    private transient Thread thread;
    private transient int lastFogPlayerX;
    private transient int lastFogPlayerY;
    private transient boolean fogPositionKnown;
    private transient boolean[][] fogScratch;
    boolean wait = true;
    public final int MAXFPS = 60;
    public final int GAME_TICK = 1000 / MAXFPS;



        /**
         * Richtung in die ein NPC gerade schaut
         */
        public enum Richtung {
                LEFT,
                RIGHT,
                UP,
                DOWN;
        }



        /**
         * Konstruktor des MainModels
         */
        public MainModel() {

                runId = new java.util.Random().nextLong() | 1;
                init();


        }




        private void init(){
        //Dungeonerstellung
                dungeon = new DungeonGenerator(breite, hoehe, this);
                map = dungeon.getMap();
                dungeon.addEntities();

                entities.addAll(dungeon.getEntitiesinLevel());

                //Player Erstellung
                player = new Player(this);
                entities.add(player);

                //Fog of War
                initFogofwar();
                updateFogofWar();
                setLast(System.nanoTime());





        }





 public void changeLevel(){
           currentDungeonLevel++;
           // Alte Spielstände bringen noch die alte Größe mit.
           breite = LEVEL_SIZE;
           hoehe = LEVEL_SIZE;
           dungeon = new DungeonGenerator(breite, hoehe, this);
           map = dungeon.getMap();
           entities.clear();
           visitedRooms.clear();
           dungeon.addEntities();
           entities.addAll(dungeon.getEntitiesinLevel());
           dungeon.placePlayer(player);
           startArrivalGrace();
           entities.add(player);
           visitedRooms.add(player.findRoomLocation());
           ensureKeyAndStairs();
           initFogofwar();
           updateFogofWar();
           this.setFogofwarrepaint(true);
           dungeonrepaint=true;
           notifyAllObservers();



        }



        /**
         * Sicherheitsnetz: stellt fehlende Treppe und fehlenden oder
         * unerreichbaren Schlüssel wieder her.
         *
         * @return true wenn etwas neu angelegt wurde
         */
        public boolean ensureKeyAndStairs() {
                if (dungeon == null || player == null || map == null) {
                        return false;
                }
                boolean repaired = new LevelRepair(this, dungeon).run();
                if (repaired) {
                        dungeonrepaint = true;
                        fogofwarrepaint = true;
                }
                return repaired;
        }

        /** Lebt auf diesem Level noch ein Boss? Dann bleibt die Treppe zu. */
        public boolean isBossAlive() {
                for (NPC e : entities) {
                        if (e instanceof Boss && e.getHp() > 0 && !e.isRemovethis()) {
                                return true;
                        }
                }
                return false;
        }

	public double getCoinValue() {
		return coinValue;
	}

	public void setCoinValue(double value) {
		coinValue = value;
	}

	/** Beim Betreten einer Ebene: Monster bemerken den Helden noch nicht. */
	public void startArrivalGrace() {
		arrivalGrace = ARRIVAL_GRACE_MS;
	}

	public boolean isArrivalGrace() {
		return arrivalGrace > 0;
	}

	public Biome getBiome() {
		return dungeon == null ? Biome.KERKER : dungeon.getBiome();
	}

	/** Bodengefahr auf der Kachel, siehe {@link Terrain}. */
	public char terrainAt(int x, int y) {
		return dungeon == null ? Terrain.NONE : dungeon.terrainAt(x, y);
	}

        /** Kennung des Laufs; 0 bei Spielständen ohne Kennung. */
        public long getRunId() {
                return runId;
        }

        public int getMiniBossesDefeated() {
                return miniBossesDefeated;
        }

        public int getBossesDefeated() {
                return bossesDefeated;
        }

        public void countMiniBossDefeated() {
                miniBossesDefeated++;
        }

        public void countBossDefeated() {
                bossesDefeated++;
        }

        public int getStartCoins() {
                return startCoins;
        }

        /** Dauerhafte Verbesserungen für einen neuen Lauf. */
        public void applyStartBonus(int hp, int potions, int coins, double manaRegen,
                        int dodgeMs, int skillPoints) {
                startCoins = coins;
                player.applyStartBonus(hp, potions, coins, manaRegen, dodgeMs, skillPoints);
        }

        public boolean isVictoryPending() {
                return victoryPending;
        }

        public void setVictoryPending(boolean victoryPending) {
                this.victoryPending = victoryPending;
        }

        private void initFogofwar() {
                currentFogofwar = null;
                for (int i = 0; i < fogofwar.length; i++) {
                        for (int j = 0; j < fogofwar[i].length; j++) {
                                fogofwar[i][j]=true;
                        }
                }


        }
    public void updateFogofWar() {
        if (visitedRooms != null) {
            visitedRooms.clear();
        }
        if (player == null || map == null || map.length == 0) {
            return;
        }
        int height = map.length;
        boolean[][] scratch = fogScratch;
        if (scratch == null || scratch.length != height) {
            scratch = new boolean[height][];
            fogScratch = scratch;
        }
        for (int y = 0; y < height; y++) {
            int rowWidth = map[y] == null ? 0 : map[y].length;
            if (scratch[y] == null || scratch[y].length != rowWidth) {
                scratch[y] = new boolean[rowWidth];
            }
        }
        int px = player.getX() / FIELDSIZE;
        int py = player.getY() / FIELDSIZE;
        Vision.computeFog(map, px, py, scratch, getBiome().sightRadius());

        boolean currentSameShape = currentFogofwar != null && currentFogofwar.length == height;
        if (currentSameShape) {
            for (int y = 0; y < height; y++) {
                if (currentFogofwar[y] == null || currentFogofwar[y].length != scratch[y].length) {
                    currentSameShape = false;
                    break;
                }
            }
        }
        boolean memorySameShape = fogofwar != null && fogofwar.length == height;
        if (memorySameShape) {
            for (int y = 0; y < height; y++) {
                if (fogofwar[y] == null || fogofwar[y].length != scratch[y].length) {
                    memorySameShape = false;
                    break;
                }
            }
        }
        boolean changed = !currentSameShape || !memorySameShape;
        if (!currentSameShape) {
            currentFogofwar = new boolean[height][];
        }
        if (!memorySameShape) {
            fogofwar = new boolean[height][];
        }
        for (int y = 0; y < height; y++) {
            if (!currentSameShape) {
                currentFogofwar[y] = new boolean[scratch[y].length];
            }
            if (!memorySameShape) {
                fogofwar[y] = new boolean[scratch[y].length];
                for (int x = 0; x < scratch[y].length; x++) {
                    fogofwar[y][x] = true;
                }
            }
            for (int x = 0; x < scratch[y].length; x++) {
                if (currentSameShape && currentFogofwar[y][x] != scratch[y][x]) {
                    changed = true;
                }
                currentFogofwar[y][x] = scratch[y][x];
                if (!scratch[y][x] && fogofwar[y][x]) {
                    fogofwar[y][x] = false;
                    changed = true;
                }
            }
        }
        if (changed) {
            fogofwarrepaint = true;
        }
        lastFogPlayerX = px;
        lastFogPlayerY = py;
        fogPositionKnown = true;
    }

        /**
         * Ausführung der Spiellogik für alle Objekte und Funktionen. Bei jedem Durchlauf eines Threads
         */
   public void doSpiellogik() {
      doSpiellogik(true);
   }

   private void doSpiellogik(boolean publish) {
      if (!gameover) {
         arrivalGrace = Math.max(0, arrivalGrace - Math.max(0L, delta) / 1e6);
         LinkedList<NPC> toberemoved = new LinkedList<>(); //Liste der Objekte die gelöscht werden
         LinkedList<NPC> pendingEntities = new LinkedList<>(entities);
         drainTempEntities(pendingEntities);
         while (!pendingEntities.isEmpty()) {
            NPC e = pendingEntities.removeFirst();
            e.doLogic(delta);
            //Markieren zum Löschen
            if (e.isRemovethis()) {
               toberemoved.add(e);
            }
            //Neue Objekte (insbesondere Pfeile) noch in diesem Tick verarbeiten.
            drainTempEntities(pendingEntities);
         }

         for (Effect e : effects) {
            e.doLogic(delta);
            //Markieren zum Löschen
            if (e.isRemovethis()) {
               toberemoved.add(e);
            }
         }
         LinkedList<Corpse> spawnedCorpses = new LinkedList<>();
         for (NPC e : toberemoved) {  //Löschen der "toten" Objekte
            //GAME OVER
            if (e instanceof Player) {
               this.gameover = true;
               notifyObserver(transEnum.gameover);
            }

            if (e instanceof Effect) {
               effects.remove(e);
            } else {
               entities.remove(e);
               if (!(e instanceof Arrow) && !(e instanceof Corpse)
                       && !(e instanceof Explosion)) {
                  int tx = e.getX() / FIELDSIZE;
                  int ty = e.getY() / FIELDSIZE;
                  if (ty >= 0 && ty < map.length && map[ty] != null
                          && tx >= 0 && tx < map[ty].length
                          && map[ty][tx] == e.getIcon()) {
                     map[ty][tx] = ' ';
                  }
                  // Mitten im Schritt gestorben: auch die Zielkachel räumen.
                  if (e instanceof Monster
                          && (e.getMovex() != 0 || e.getMovey() != 0)) {
                     int gx = e.getTargetx() / FIELDSIZE;
                     int gy = e.getTargety() / FIELDSIZE;
                     if (map[gy][gx] == e.getIcon()) {
                        map[gy][gx] = ' ';
                     }
                  }
               }
               if (e instanceof Monster) {
                  spawnedCorpses.add(new Corpse(e.getX() / FIELDSIZE,
                          e.getY() / FIELDSIZE, e.getClass().getName(), this));
               }
            }
         }
         entities.addAll(spawnedCorpses);
         if (publish) {
            updateFogForCurrentPlayerPosition();
            publishWorld();
         }
      }
   }

   /** Führt einen vollständigen Simulationstick aus und publiziert ihn erst
    * nach Logik, neu gespannten Entities und Bewegung als konsistenten Stand. */
   public void runTick() {
      if (gameover) {
         return;
      }
      doSpiellogik(false);
      moveNPCs();
      updateFogForCurrentPlayerPosition();
      publishWorld();
   }

   private void updateFogForCurrentPlayerPosition() {
      if (player != null) {
         int px = player.getX() / FIELDSIZE;
         int py = player.getY() / FIELDSIZE;
         if (!fogPositionKnown || px != lastFogPlayerX || py != lastFogPlayerY
                 || fogofwarrepaint) {
            updateFogofWar();
         }
      }
   }

   private void publishWorld() {
      if (!observer.isEmpty()) {
         notifyAllObservers();
      }
   }

   private void drainTempEntities(LinkedList<NPC> pendingEntities) {
      if (tempEntities.isEmpty()) {
         return;
      }
      entities.addAll(tempEntities);
      pendingEntities.addAll(tempEntities);
      tempEntities.clear();
   }

        /**
         *       Bewegen der Objekte auf der Karte
         *
         */
        public void moveNPCs() {
                for (NPC e : entities) {

                        e.move();

                }
                for (Effect ef : effects) {
                   ef.move();
           }

        }

        /**
         * Benachrichtigen aller Observer für alle möglichen Daten
         */
        public void notifyAllObservers() {
                notifyObserver(map);
                notifyObserver(transEnum.entities);
                notifyObserver(transEnum.playerstats);
                notifyObserver(transEnum.fogofwar);

        }

        /**
         * Verteilen der erstellten NPCs auf der Map
         */
        public void placeAllNPConMap() {
                for (NPC e : entities) {
                        if (e instanceof Arrow || e instanceof Corpse
                                || e instanceof Explosion) {
                                continue;
                        }
                        map[e.getY()/FIELDSIZE][e.getX()/FIELDSIZE] = e.getIcon();
                }
                notifyObserver(map);
        }

        /**
         *
         * @param o Observer
         */
        @Override
        public void addObserver(Observer o) {
                observer.add(o);
        }

        /**
         *
         * @param o Observer
         */
        @Override
        public void removeObserver(Observer o) {
                observer.remove(o);
        }

        /**
         *  Benachrichtigen der Observer über Änderung eines Bestimmten Objekts
         * @param enu Art des zu übergebenden Objekts
         */
        @Override
        public void notifyObserver(transEnum enu) {

                //Kopie von main erstellen
                MainModel maincopy = null;
                try {
                        maincopy = (MainModel) this.clone();
                } catch (CloneNotSupportedException ex) {
                        Logger.getLogger(MainModel.class.getName()).log(Level.SEVERE, null, ex);
                }



                for (Observer ob : observer) {
                        ob.update(enu, maincopy);
                }
        }
        @Override
        public void notifyObserver(sounds s) {


                // Frisch geladene Spielstände haben noch keine Observer.
                if (observer == null) {
                        return;
                }
                for (Observer ob : observer) {
                        ob.update(s, delta);
                }
        }

        /**
         * Benachrichtigung der Observer über Änderung der Map
         * @param map Die Spielkarte
         */
        @Override
        public void notifyObserver(char[][] map) {
                //Kopie der Map erstellen zur Weitergabe an Observer
                char[][] mapcopy = new char[map.length][map[0].length];
                for (int x = 0; x < map.length; x++) {
                        System.arraycopy(map[x], 0, mapcopy[x], 0, map[0].length);
                }
                for (Observer ob : observer) {
                        ob.update(mapcopy);

                }

        }



        /**
         *
         * @return Liste aller NPCs im Spiel
         */
        public LinkedList<NPC> getEntities() {
                return entities;
        }


        /**
         *
         * @return Ausgabe des Spielers
         */
        public Player getPlayer() {
                return player;
        }

        /**
         *     Berechnung von Werten für die Spiellogik und Animation
         */
        public void computeDelta() {
                delta = (System.nanoTime() - last);
                last = System.nanoTime();
                fps = ((long) 1e9 / delta);
                this.notifyObserver(transEnum.fps);
        }

        /**
         *
         * @return Ausgabe des generierten Dungeons
         */
        public DungeonGenerator getDungeon() {
                return dungeon;
        }

        /**
         * Löschen der Observer
         */
        public void clearObservers() {
                observer.clear();
        }

        /**
         *
         * @return Ausgabe der Breite des momentanen Spielfelds
         */
        public int getBreite() {
                return breite;
        }

        /**
         *
         * @param breite Bestimmen der Breite des Spielfelds
         */
        public void setBreite(int breite) {
                this.breite = breite;
        }

        /**
         *
         * @return Ausgabe der Höhe des Spielfelds
         */
        public int getHoehe() {
                return hoehe;
        }

        /**
         *
         * @param hoehe Ausgabe der Höhe des Spielfelds
         */
        public void setHoehe(int hoehe) {
                this.hoehe = hoehe;
        }

        /**
         *
         * @return Ausgabe der Zeit zwischen dem letzten Thread-Durchlauf und dem jetzigen in nanosekunden
         */
        public long getDelta() {
                return delta;
        }

        /**
         *
         * @return
         */
        public long getFps() {
                return fps;
        }
        /**
         *
         * @return Zeitpunkt des letzten Thread-Durchlaufs in Nanosekunden
         */
        public long getLast() {
                return last;
        }
        /**
         *
         * @return Ein Array, das den aktuellen Fog-of-War markiert:
         *         {@code true} = für den Spieler nicht sichtbar,
         *         {@code false} = aktuell in Sichtlinie/Sichtradius.
         */
        public boolean[][] getFogofwar() {
                // Vor dem ersten Update nach einem Deserialisieren das alte
                // Save-Feld als kompatiblen aktuellen Fog liefern.
                return currentFogofwar != null ? currentFogofwar : fogofwar;
        }

        /**
         * @return {@code true} = noch nie gesehen; {@code false} = mindestens
         *         einmal sichtbar gewesen und damit als Architektur erinnerbar.
         *         Das Array wird im vorhandenen serialisierten fogofwar-Feld
         *         gespeichert; die aktuelle Sicht ist dagegen transient.
         */
        public boolean[][] getUnseenFogofwar() {
                return fogofwar;
        }



        /**
         *
         * @return Gibt aus ob der Fog-of-War sich geändert hat
         */
        public boolean isFogofwarrepaint() {
                return fogofwarrepaint;
        }

        /**
         *
         * @param fogofwarrepaint Legt fest ob Fog-of-War neugezeichnet werden muss
         */
        public void setFogofwarrepaint(boolean fogofwarrepaint) {
                this.fogofwarrepaint = fogofwarrepaint;
        }

        /**
         *
         * @return Gibt den Stack der besuchten Räume aus.
         */
        public Stack<Room> getVisitedRooms() {
                return visitedRooms;
        }

        public void setLast(long last) {
                this.last = last;
        }

     public boolean isGameover() {
          return gameover;
     }

     public void setGameover(boolean gameover) {
          this.gameover = gameover;
     }

     public int getFIELDSIZE() {
          return FIELDSIZE;
     }

    public int getCurrentDungeonLevel() {
        return currentDungeonLevel;
    }

    public void setCurrentDungeonLevel(int currentDungeonLevel) {
        this.currentDungeonLevel = currentDungeonLevel;
    }


    public boolean isDungeonrepaint() {
        return dungeonrepaint;
    }


    public void setDungeonrepaint(boolean dungeonrepaint) {
        this.dungeonrepaint = dungeonrepaint;
    }

    public boolean isWait() {
        return wait;
    }


    public Thread getThread() {
        return thread;
    }


    public ArrayList<Observer> getObserver() {
        return observer;
    }

    public void setObserver(ArrayList<Observer> observer) {
        this.observer = observer;
    }

    public void setWait(boolean wait) {
        this.wait = wait;
    }

   public LinkedList<Effect> getEffects() {
      return effects;
   }

   public LinkedList<NPC> getTempEntities() {
      return tempEntities;
   }

}
