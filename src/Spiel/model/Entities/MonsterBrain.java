package Spiel.model.Entities;

import java.util.Random;

/**
 * Laufzeitzustand eines Monsters (Angriffstakt, Ausholen, Verfolgung). Wird
 * bewusst nicht gespeichert: nach dem Laden beginnt er neu.
 */
final class MonsterBrain {

   static final double WINDUP_MS = 400;
   static final double SWING_MS = 200;
   /** Ritter: so lange bleibt der Schild nach einem Hieb unten. */
   static final double GUARD_DOWN_MS = 1000;
   /** So viele geblockte Treffer in Folge brechen die Deckung. */
   static final int GUARD_BREAK_HITS = 3;
   /** Ohne neuen Treffer beginnt die Folge nach dieser Zeit von vorn. */
   static final double BLOCK_CHAIN_MS = 3000;
   static final double GUARD_BROKEN_MS = 1500;

   /** Restzeit ohne Deckung nach dem Hieb. */
   double guardDown;
   int blockedHits;
   double blockChain;

   static final int MELEE = 0, SHOT = 1, CHARGE = 2, SLAM = 3, CAST = 4;

   /** Art des laufenden Ausholens und seine Gesamtdauer. */
   int kind;
   double windupTotal = WINDUP_MS;
   double stagger, staggerImmune, turnLock;
   /** Rutschen (Rückstoß/Sturmangriff): Millisekunden je Kachel, 0 = normal. */
   int dashMillis;
   boolean charging;

   private Random random;
   /** Restzeit bis zum nächsten Angriff. */
   double cooldown;
   /** Restliches Ausholen; 0 = holt nicht aus. */
   double windup;
   double swing;
   /** Kachel, auf die der laufende Schlag zielt. */
   int strikeX, strikeY;
   /** Zuletzt gesehene Heldenkachel, -1 = keine. */
   int seenX = -1, seenY = -1;
   /** Verzögerung beim ersten Bemerken des Helden. */
   double reaction;
   /** Angesteuerter Platz neben dem Helden, -1 = keiner. */
   int claimX = -1, claimY = -1;
   /** Angefangene Schrittstrecke in Pixeln. */
   double stepPixels;

   MonsterBrain() {
      seed(new Random());
   }

   /** Der zufällige Anfangstakt entzerrt gleichzeitig startende Monster. */
   void seed(Random random) {
      this.random = random;
      cooldown = between(0, 350);
   }

   double between(double min, double max) {
      return min + random.nextDouble() * (max - min);
   }
}
