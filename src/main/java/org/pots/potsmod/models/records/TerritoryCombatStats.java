package org.pots.potsmod.models.records;

public record TerritoryCombatStats(double minDamage, double maxDamage, double attackSpeed, double health, double defence, double averageDps, double ehp) {
   public TerritoryCombatStats(double minDamage, double maxDamage, double attackSpeed, double health, double defence, double ehp) {
      this(minDamage, maxDamage, attackSpeed, health, defence,
         (dps(minDamage, attackSpeed) + dps(maxDamage, attackSpeed)) / 2.0, ehp);
   }

   public double minDps() {
      return dps(this.minDamage, this.attackSpeed);
   }

   public double maxDps() {
      return dps(this.maxDamage, this.attackSpeed);
   }

   private static double dps(double damagePerHit, double attackSpeed) {
      // The reference tower calculator counts two hits per attack. Damage remains per-hit.
      return damagePerHit * attackSpeed * 2.0;
   }
}
