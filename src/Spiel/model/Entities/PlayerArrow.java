package Spiel.model.Entities;

import java.util.ArrayList;
import java.util.List;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.SkillTuning;

/**
 * Pfeil des Helden. Fliegt in beliebigem Winkel; x/y bezeichnen wie bei allen
 * Figuren die linke obere Ecke der (gedachten) Kachel um den Pfeil.
 */
public class PlayerArrow extends Arrow {

   private static final long serialVersionUID = 1L;

   private static final double SPEED_PX_PER_MS = 0.48;
   private static final double MAX_STEP_PX = 4.0;
   private static final double HIT_RADIUS_PX = 18.0;
   private static final double PIERCE_FALLOFF =
           SkillTuning.PIERCE_KEEP_PERCENT / 100.0;

   private double px, py, vx, vy;
   private double left;
   private double damage;
   private boolean bounce;
   private final boolean pierce;
   /** Eigene Treffer; kein Gegner wird zweimal getroffen. */
   private final ArrayList<Monster> hit = new ArrayList<>();
   /** Treffer der ganzen Salve, von allen ihren Pfeilen geteilt. */
   private final ArrayList<Monster> salvo;

   PlayerArrow(MainModel main, double centerX, double centerY, double dirX, double dirY,
               double range, double damage, boolean bounce, boolean pierce,
               ArrayList<Monster> salvo) {
      super(main);
      this.px = centerX;
      this.py = centerY;
      double len = Math.sqrt(dirX * dirX + dirY * dirY);
      this.vx = dirX / len;
      this.vy = dirY / len;
      this.left = range;
      this.damage = damage;
      this.bounce = bounce;
      this.pierce = pierce;
      this.salvo = salvo;
      place();
   }

   @Override
   public double getDirX() {
      return vx;
   }

   @Override
   public double getDirY() {
      return vy;
   }

   private void place() {
      int half = getFIELDSIZE() / 2;
      setX((int) Math.round(px) - half);
      setY((int) Math.round(py) - half);
   }

   @Override
   public void doLogic(long delta) {
      double travel = SPEED_PX_PER_MS * (Math.max(0L, delta) / 1e6);
      while (travel > 0 && !isRemovethis()) {
         double step = Math.min(Math.min(travel, MAX_STEP_PX), left);
         travel -= step;
         left -= step;
         advance(step);
         place();
         if (!isRemovethis()) {
            hitMonsters();
         }
         if (left <= 1e-6) {
            setRemovethis(true);
         }
      }
   }

   private void advance(double step) {
      double nx = px + vx * step;
      double ny = py + vy * step;
      int fs = getFIELDSIZE();
      int ox = (int) Math.floor(px / fs);
      int oy = (int) Math.floor(py / fs);
      int tx = (int) Math.floor(nx / fs);
      int ty = (int) Math.floor(ny / fs);
      boolean sideX = tx != ox && solid(tx, oy);
      boolean sideY = ty != oy && solid(ox, ty);
      // Auch nicht diagonal zwischen zwei Wänden hindurchschlüpfen.
      boolean squeeze = tx != ox && ty != oy && sideX && sideY;
      if (!squeeze && ((tx == ox && ty == oy) || !solid(tx, ty))) {
         px = nx;
         py = ny;
         return;
      }
      if (!bounce) {
         setRemovethis(true);
         return;
      }
      bounce = false;
      getMain().notifyObserver(Observer.sounds.bounce);
      if (!sideX && !sideY) {
         // Genau auf die Ecke: zurück.
         sideX = true;
         sideY = true;
      }
      if (sideX) {
         vx = -vx;
      }
      if (sideY) {
         vy = -vy;
      }
      getMain().effects.add(new Effect(ox, oy, getMain(), "\u2726", RGB.YELLOW, 300));
   }

   private boolean solid(int tileX, int tileY) {
      if (!inMap(tileX, tileY)) {
         return true;
      }
      char tile = getMain().map[tileY][tileX];
      if (tile == ' ' || tile == 'P' || isCollectibleAt(tileX, tileY)) {
         return false;
      }
      // Gegner stehen in der Karte, halten den Pfeil aber nicht wie eine Wand auf.
      for (NPC e : getMain().getEntities()) {
         if (e instanceof Monster && e.getIcon() == tile && occupies((Monster) e, tileX, tileY)) {
            return false;
         }
      }
      return true;
   }

   private boolean occupies(Monster m, int tileX, int tileY) {
      int fs = getFIELDSIZE();
      if (m.getX() / fs == tileX && m.getY() / fs == tileY) {
         return true;
      }
      return (m.getMovex() != 0 || m.getMovey() != 0)
              && m.getTargetx() / fs == tileX && m.getTargety() / fs == tileY;
   }

   private void hitMonsters() {
      int half = getFIELDSIZE() / 2;
      // Kopie: ein Treffer kann die Liste verändern.
      List<NPC> entities = new ArrayList<NPC>(getMain().getEntities());
      for (NPC e : entities) {
         if (!(e instanceof Monster) || e.getHp() <= 0 || e.isRemovethis() || hit.contains(e)) {
            continue;
         }
         double dx = e.getX() + half - px;
         double dy = e.getY() + half - py;
         if (dx * dx + dy * dy > HIT_RADIUS_PX * HIT_RADIUS_PX) {
            continue;
         }
         Monster m = (Monster) e;
         hit.add(m);
         boolean blocked = false;
         if (!salvo.contains(m)) {
            salvo.add(m);
            Player player = getMain().getPlayer();
            blocked = !player.strikeBow(m, damage, vx, vy, false);
            getMain().notifyObserver(blocked ? Observer.sounds.bounce
                    : Observer.sounds.arrowhit);
            getMain().notifyObserver(Observer.transEnum.playerstats);
            if (pierce) {
               damage *= PIERCE_FALLOFF;
            }
         }
         if (blocked || !pierce) {
            setRemovethis(true);
            return;
         }
      }
   }
}
