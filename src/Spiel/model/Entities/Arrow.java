package Spiel.model.Entities;

import Spiel.model.MainModel;

/**
 * Fliegender Pfeil eines Bogenschützen (z. B. Skelett). Berührt niemals die
 * Kartenmatrix und blockiert weder Bewegung noch Zielauswahl.
 */
public class Arrow extends NPC {

   private static final long serialVersionUID = 1L;

   private static final double SPEED_PX_PER_MS = 0.24; // 240 px/s = 6 Kacheln/s
   private static final double MAX_STEP_PX = 4.0;
   private static final double MAX_LIFETIME_MS = 4000.0;

   private final int spawnTileX;
   private final int spawnTileY;
   private final int targetTileX;
   private final int targetTileY;
   private final int attackerLevel;
   private final double dirX;
   private final double dirY;
   private double posX;
   private double posY;
   private double remaining;
   private double ageMs;

   public Arrow(int fromTileX, int fromTileY, int toTileX, int toTileY,
                int damage, int attackerLevel, MainModel main) {
      super(fromTileX, fromTileY, ' ', main);
      this.spawnTileX = fromTileX;
      this.spawnTileY = fromTileY;
      this.targetTileX = toTileX;
      this.targetTileY = toTileY;
      this.attackerLevel = attackerLevel;
      int fs = getFIELDSIZE();
      double startX = fromTileX * fs + fs / 2.0;
      double startY = fromTileY * fs + fs / 2.0;
      double endX = toTileX * fs + fs / 2.0;
      double endY = toTileY * fs + fs / 2.0;
      double dx = endX - startX;
      double dy = endY - startY;
      double len = Math.sqrt(dx * dx + dy * dy);
      if (len < 0.0001) {
         this.dirX = 0.0;
         this.dirY = 0.0;
         this.remaining = 0.0;
      } else {
         this.dirX = dx / len;
         this.dirY = dy / len;
         this.remaining = len;
      }
      this.posX = startX;
      this.posY = startY;
      setX((int) Math.round(startX));
      setY((int) Math.round(startY));
      setDmg(damage);
   }

   /** Für {@link PlayerArrow}, das seine Flugbahn selbst verwaltet. */
   Arrow(MainModel main) {
      super(0, 0, ' ', main);
      spawnTileX = spawnTileY = targetTileX = targetTileY = attackerLevel = 0;
      dirX = dirY = 0;
   }

   public double getDirX() {
      return dirX;
   }

   public double getDirY() {
      return dirY;
   }

   @Override
   public void doLogic(long delta) {
      if (isRemovethis()) {
         return;
      }
      double dt = Math.max(0L, delta) / 1e6;
      ageMs += dt;
      if (ageMs > MAX_LIFETIME_MS) {
         setRemovethis(true);
         return;
      }
      if (remaining <= 0.000001) {
         resolveImpact();
         return;
      }
      double travel = SPEED_PX_PER_MS * dt;
      int fs = getFIELDSIZE();
      while (travel > 0.0 && !isRemovethis()) {
         double step = Math.min(travel, MAX_STEP_PX);
         double use = Math.min(step, remaining);
         posX += dirX * use;
         posY += dirY * use;
         remaining -= use;
         travel -= use;
         setX((int) Math.round(posX));
         setY((int) Math.round(posY));
         if (remaining <= 0.000001) {
            resolveImpact();
            return;
         }
         if (isBlockedAtTile(getX() / fs, getY() / fs)) {
            setRemovethis(true);
            return;
         }
         if (use <= 0.0) {
            break;
         }
      }
   }

   private boolean isBlockedAtTile(int tileX, int tileY) {
      char[][] map = getMain().map;
      if (map == null || tileY < 0 || tileY >= map.length
              || map[tileY] == null || tileX < 0 || tileX >= map[tileY].length) {
         return true;
      }
      if (tileX == spawnTileX && tileY == spawnTileY) {
         return false;
      }
      char tile = map[tileY][tileX];
      return tile != ' ' && tile != 'P';
   }

   private void resolveImpact() {
      Player player = getMain().getPlayer();
      if (player != null && player.getHp() > 0) {
         int px = player.getX() / getFIELDSIZE();
         int py = player.getY() / getFIELDSIZE();
         if (px == targetTileX && py == targetTileY) {
            attack(player);
         }
      }
      setRemovethis(true);
   }

   @Override
   public void move() {
      // Bewegung erfolgt in doLogic anhand des Delta; niemals auf die Karte schreiben.
   }

   @Override
   public int getLevel() {
      return attackerLevel;
   }
}
