package org.pots.potsmod.features.economysandbox;

import com.wynntils.models.territories.type.GuildResource;
import java.util.List;
import java.util.Locale;
import lombok.Generated;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class EconomySandboxData {
   public static final double MISSING_DATA_DISCONNECTED_TREASURY_BONUS = 0.0;
   public static final boolean ROUTE_TRANSFER_BOTTLENECK_SIMULATED = false;
   public static final int CURRENT_STORAGE_DEFAULT = 0;
   public static final List<Double> RATE_MODIFIERS = List.of(1.0, 1.3333333333333333, 2.0, 4.0);
   public static final List<Double> RESOURCE_MODIFIERS = List.of(1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0);
   public static final List<Double> EMERALD_MODIFIERS = List.of(1.0, 1.35, 2.0, 4.0);
   public static final int[] RESOURCE_STORAGE_CAPS = new int[]{300, 600, 1200, 2400, 4500, 10200, 24000};
   public static final int[] HQ_RESOURCE_STORAGE_CAPS = new int[]{1500, 3000, 6000, 12000, 22500, 51000, 120000};
   public static final int[] EMERALD_STORAGE_CAPS = new int[]{3000, 6000, 12000, 24000, 45000, 102000, 240000};
   public static final int[] HQ_EMERALD_STORAGE_CAPS = new int[]{5000, 10000, 20000, 40000, 75000, 170000, 400000};

   private EconomySandboxData() {
   }

   public static double getTreasuryDistanceModifier(int hopsFromHq) {
      if (hopsFromHq < 0) {
         return 1.0;
      } else {
         return hopsFromHq == Integer.MAX_VALUE ? 1.0 : Math.min(1.0, Math.max(0.4, 1.3 - 0.15 * (double)hopsFromHq));
      }
   }

   public static int getResourceStorageCap(int level, boolean isHq) {
      int clamped = Math.clamp((long)level, 0, RESOURCE_STORAGE_CAPS.length - 1);
      return isHq ? HQ_RESOURCE_STORAGE_CAPS[clamped] : RESOURCE_STORAGE_CAPS[clamped];
   }

   public static int getEmeraldStorageCap(int level, boolean isHq) {
      int clamped = Math.clamp((long)level, 0, EMERALD_STORAGE_CAPS.length - 1);
      return isHq ? HQ_EMERALD_STORAGE_CAPS[clamped] : EMERALD_STORAGE_CAPS[clamped];
   }

   public static enum SandboxUpgrade {
      DAMAGE(
         "Damage",
         EconomySandboxData.UpgradeCategory.TOWER,
         GuildResource.ORE,
         Items.IRON_SWORD,
         "Increases the damage the tower does",
         "Damage: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(100L, 40.0),
            new EconomySandboxData.UpgradeLevel(300L, 80.0),
            new EconomySandboxData.UpgradeLevel(600L, 120.0),
            new EconomySandboxData.UpgradeLevel(1200L, 160.0),
            new EconomySandboxData.UpgradeLevel(2400L, 200.0),
            new EconomySandboxData.UpgradeLevel(4800L, 240.0),
            new EconomySandboxData.UpgradeLevel(8400L, 280.0),
            new EconomySandboxData.UpgradeLevel(12000L, 320.0),
            new EconomySandboxData.UpgradeLevel(15600L, 360.0),
            new EconomySandboxData.UpgradeLevel(19200L, 400.0),
            new EconomySandboxData.UpgradeLevel(22800L, 440.0)
         }
      ),
      ATTACK(
         "Attack",
         EconomySandboxData.UpgradeCategory.TOWER,
         GuildResource.CROP,
         Items.RABBIT_HIDE,
         "Increases the rate the tower does an attack",
         "Attacks/s: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(100L, 50.0),
            new EconomySandboxData.UpgradeLevel(300L, 100.0),
            new EconomySandboxData.UpgradeLevel(600L, 150.0),
            new EconomySandboxData.UpgradeLevel(1200L, 220.0),
            new EconomySandboxData.UpgradeLevel(2400L, 300.0),
            new EconomySandboxData.UpgradeLevel(4800L, 400.0),
            new EconomySandboxData.UpgradeLevel(8400L, 500.0),
            new EconomySandboxData.UpgradeLevel(12000L, 620.0),
            new EconomySandboxData.UpgradeLevel(15600L, 660.0),
            new EconomySandboxData.UpgradeLevel(19200L, 740.0),
            new EconomySandboxData.UpgradeLevel(22800L, 840.0)
         }
      ),
      HEALTH(
         "Health",
         EconomySandboxData.UpgradeCategory.TOWER,
         GuildResource.WOOD,
         Items.FERMENTED_SPIDER_EYE,
         "Increases the health the tower has",
         "Health: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(100L, 50.0),
            new EconomySandboxData.UpgradeLevel(300L, 100.0),
            new EconomySandboxData.UpgradeLevel(600L, 150.0),
            new EconomySandboxData.UpgradeLevel(1200L, 220.0),
            new EconomySandboxData.UpgradeLevel(2400L, 300.0),
            new EconomySandboxData.UpgradeLevel(4800L, 400.0),
            new EconomySandboxData.UpgradeLevel(8400L, 520.0),
            new EconomySandboxData.UpgradeLevel(12000L, 640.0),
            new EconomySandboxData.UpgradeLevel(15600L, 760.0),
            new EconomySandboxData.UpgradeLevel(19200L, 880.0),
            new EconomySandboxData.UpgradeLevel(22800L, 1000.0)
         }
      ),
      DEFENCE(
         "Defence",
         EconomySandboxData.UpgradeCategory.TOWER,
         GuildResource.FISH,
         Items.SHIELD,
         "Increases the defense the tower has",
         "Defence: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(100L, 300.0),
            new EconomySandboxData.UpgradeLevel(300L, 450.0),
            new EconomySandboxData.UpgradeLevel(600L, 525.0),
            new EconomySandboxData.UpgradeLevel(1200L, 600.0),
            new EconomySandboxData.UpgradeLevel(2400L, 650.0),
            new EconomySandboxData.UpgradeLevel(4800L, 690.0),
            new EconomySandboxData.UpgradeLevel(8400L, 720.0),
            new EconomySandboxData.UpgradeLevel(12000L, 740.0),
            new EconomySandboxData.UpgradeLevel(15600L, 760.0),
            new EconomySandboxData.UpgradeLevel(19200L, 780.0),
            new EconomySandboxData.UpgradeLevel(22800L, 800.0)
         }
      ),
      STRONGER_MINIONS(
         "Stronger Minions",
         EconomySandboxData.UpgradeCategory.BONUS,
         GuildResource.WOOD,
         Items.SKELETON_SKULL,
         "Buffs the minions that spawn when your territory is attacked",
         "Minion Dmg: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(200L, 150.0),
            new EconomySandboxData.UpgradeLevel(400L, 200.0),
            new EconomySandboxData.UpgradeLevel(800L, 250.0),
            new EconomySandboxData.UpgradeLevel(1600L, 300.0)
         }
      ),
      TOWER_MULTI_ATTACKS(
         "Tower Multi-Attacks",
         EconomySandboxData.UpgradeCategory.BONUS,
         GuildResource.FISH,
         Items.ARROW,
         "Increases the number of players your Guild Tower can attack at once",
         "Targets: %s",
         new EconomySandboxData.UpgradeLevel[]{new EconomySandboxData.UpgradeLevel(0L, 1.0), new EconomySandboxData.UpgradeLevel(4800L, 2.0)}
      ),
      TOWER_AURA(
         "Aura",
         EconomySandboxData.UpgradeCategory.BONUS,
         GuildResource.CROP,
         Items.ENDER_PEARL,
         "Cast an outward-moving Aura from the Tower damaging players",
         "Cooldown: %ss",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(800L, 24.0),
            new EconomySandboxData.UpgradeLevel(1600L, 18.0),
            new EconomySandboxData.UpgradeLevel(3200L, 12.0)
         }
      ),
      TOWER_VOLLEY(
         "Volley",
         EconomySandboxData.UpgradeCategory.BONUS,
         GuildResource.ORE,
         Items.FIRE_CHARGE,
         "Cast a volley of fireballs from the Tower damaging players",
         "Cooldown: %ss",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(200L, 20.0),
            new EconomySandboxData.UpgradeLevel(400L, 15.0),
            new EconomySandboxData.UpgradeLevel(800L, 10.0)
         }
      ),
      GATHERING_EXPERIENCE(
         "Gathering XP",
         EconomySandboxData.UpgradeCategory.GUILD,
         GuildResource.WOOD,
         Items.WOODEN_PICKAXE,
         "Your guild will gain more gathering xp in this territory",
         "Gather XP: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(600L, 10.0),
            new EconomySandboxData.UpgradeLevel(1300L, 20.0),
            new EconomySandboxData.UpgradeLevel(2000L, 30.0),
            new EconomySandboxData.UpgradeLevel(2700L, 40.0),
            new EconomySandboxData.UpgradeLevel(3400L, 50.0),
            new EconomySandboxData.UpgradeLevel(5500L, 60.0),
            new EconomySandboxData.UpgradeLevel(10000L, 80.0),
            new EconomySandboxData.UpgradeLevel(20000L, 100.0)
         }
      ),
      MOB_EXPERIENCE(
         "Mob XP",
         EconomySandboxData.UpgradeCategory.GUILD,
         GuildResource.FISH,
         Items.ROTTEN_FLESH,
         "Your guild will gain more combat xp in this territory",
         "Mob XP: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(600L, 10.0),
            new EconomySandboxData.UpgradeLevel(1200L, 20.0),
            new EconomySandboxData.UpgradeLevel(1800L, 30.0),
            new EconomySandboxData.UpgradeLevel(2400L, 40.0),
            new EconomySandboxData.UpgradeLevel(3000L, 50.0),
            new EconomySandboxData.UpgradeLevel(5000L, 60.0),
            new EconomySandboxData.UpgradeLevel(10000L, 80.0),
            new EconomySandboxData.UpgradeLevel(20000L, 100.0)
         }
      ),
      MOB_DAMAGE(
         "Mob Damage",
         EconomySandboxData.UpgradeCategory.GUILD,
         GuildResource.CROP,
         Items.BLAZE_POWDER,
         "Your guild will deal more damage to mobs in this territory",
         "Mob Dmg: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(600L, 10.0),
            new EconomySandboxData.UpgradeLevel(1200L, 20.0),
            new EconomySandboxData.UpgradeLevel(1800L, 40.0),
            new EconomySandboxData.UpgradeLevel(2400L, 60.0),
            new EconomySandboxData.UpgradeLevel(3000L, 80.0),
            new EconomySandboxData.UpgradeLevel(5000L, 120.0),
            new EconomySandboxData.UpgradeLevel(10000L, 160.0),
            new EconomySandboxData.UpgradeLevel(20000L, 200.0)
         }
      ),
      PVP_DAMAGE(
         "PvP Damage",
         EconomySandboxData.UpgradeCategory.GUILD,
         GuildResource.ORE,
         Items.BOW,
         "Your guild will deal more damage to players in this territory",
         "PvP Dmg: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(600L, 5.0),
            new EconomySandboxData.UpgradeLevel(1200L, 10.0),
            new EconomySandboxData.UpgradeLevel(1800L, 15.0),
            new EconomySandboxData.UpgradeLevel(2400L, 20.0),
            new EconomySandboxData.UpgradeLevel(3000L, 25.0),
            new EconomySandboxData.UpgradeLevel(5000L, 40.0),
            new EconomySandboxData.UpgradeLevel(10000L, 65.0),
            new EconomySandboxData.UpgradeLevel(20000L, 80.0)
         }
      ),
      XP_SEEKING(
         "XP Seeking",
         EconomySandboxData.UpgradeCategory.SEEKING,
         GuildResource.EMERALD,
         Items.BOOK,
         "Your guild will have a chance to find XP while holding this territory",
         "Guild XP: +%s/h",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(100L, 36000.0),
            new EconomySandboxData.UpgradeLevel(200L, 66000.0),
            new EconomySandboxData.UpgradeLevel(400L, 120000.0),
            new EconomySandboxData.UpgradeLevel(800L, 228000.0),
            new EconomySandboxData.UpgradeLevel(1600L, 456000.0),
            new EconomySandboxData.UpgradeLevel(3200L, 900000.0),
            new EconomySandboxData.UpgradeLevel(6400L, 1740000.0),
            new EconomySandboxData.UpgradeLevel(9600L, 2580000.0),
            new EconomySandboxData.UpgradeLevel(12800L, 3360000.0)
         }
      ),
      TOME_SEEKING(
         "Tome Seeking",
         EconomySandboxData.UpgradeCategory.SEEKING,
         GuildResource.FISH,
         Items.ENCHANTED_BOOK,
         "Your guild will have a chance to find tomes while holding this territory",
         "Chance: %s%%/h",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(400L, 0.15),
            new EconomySandboxData.UpgradeLevel(3200L, 1.2),
            new EconomySandboxData.UpgradeLevel(6400L, 2.4)
         }
      ),
      EMERALD_SEEKING(
         "Emerald Seeking",
         EconomySandboxData.UpgradeCategory.SEEKING,
         GuildResource.WOOD,
         Items.EMERALD_ORE,
         "Your guild will have a chance to find emeralds while holding this territory",
         "Chance: %s%%/h",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(200L, 0.3),
            new EconomySandboxData.UpgradeLevel(800L, 3.0),
            new EconomySandboxData.UpgradeLevel(1600L, 6.0),
            new EconomySandboxData.UpgradeLevel(3200L, 12.0),
            new EconomySandboxData.UpgradeLevel(6400L, 24.0)
         }
      ),
      RESOURCE_STORAGE(
         "Larger Resource Storage",
         EconomySandboxData.UpgradeCategory.STORAGE,
         GuildResource.EMERALD,
         Items.BREAD,
         "Increases the storage limit for resources in this territory",
         "Cap: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(400L, 100.0),
            new EconomySandboxData.UpgradeLevel(800L, 300.0),
            new EconomySandboxData.UpgradeLevel(2000L, 700.0),
            new EconomySandboxData.UpgradeLevel(5000L, 1400.0),
            new EconomySandboxData.UpgradeLevel(16000L, 3300.0),
            new EconomySandboxData.UpgradeLevel(48000L, 7900.0)
         }
      ),
      EMERALD_STORAGE(
         "Larger Emerald Storage",
         EconomySandboxData.UpgradeCategory.STORAGE,
         GuildResource.WOOD,
         Items.EMERALD_BLOCK,
         "Increases the storage limit for emeralds in this territory",
         "Cap: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(200L, 100.0),
            new EconomySandboxData.UpgradeLevel(400L, 300.0),
            new EconomySandboxData.UpgradeLevel(1000L, 700.0),
            new EconomySandboxData.UpgradeLevel(2500L, 1400.0),
            new EconomySandboxData.UpgradeLevel(8000L, 3300.0),
            new EconomySandboxData.UpgradeLevel(24000L, 7900.0)
         }
      ),
      EFFICIENT_RESOURCES(
         "Efficient Resources",
         EconomySandboxData.UpgradeCategory.PRODUCTION,
         GuildResource.EMERALD,
         Items.GOLDEN_PICKAXE,
         "Increases the amount of resources this territory will produce",
         "Res Bonus: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(6000L, 50.0),
            new EconomySandboxData.UpgradeLevel(12000L, 100.0),
            new EconomySandboxData.UpgradeLevel(24000L, 150.0),
            new EconomySandboxData.UpgradeLevel(48000L, 200.0),
            new EconomySandboxData.UpgradeLevel(96000L, 250.0),
            new EconomySandboxData.UpgradeLevel(192000L, 300.0)
         }
      ),
      RESOURCE_RATE(
         "Resource Rate",
         EconomySandboxData.UpgradeCategory.PRODUCTION,
         GuildResource.EMERALD,
         Items.MUSHROOM_STEM,
         "Decreases the time needed to produce resources on this territory",
         "Interval: %ss",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 4.0),
            new EconomySandboxData.UpgradeLevel(6000L, 3.0),
            new EconomySandboxData.UpgradeLevel(18000L, 2.0),
            new EconomySandboxData.UpgradeLevel(32000L, 1.0)
         }
      ),
      EFFICIENT_EMERALDS(
         "Efficient Emeralds",
         EconomySandboxData.UpgradeCategory.PRODUCTION,
         GuildResource.ORE,
         Items.EMERALD,
         "Increases the amount of emeralds this territory will produce",
         "Em Bonus: +%s%%",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 0.0),
            new EconomySandboxData.UpgradeLevel(2000L, 35.0),
            new EconomySandboxData.UpgradeLevel(8000L, 100.0),
            new EconomySandboxData.UpgradeLevel(32000L, 300.0)
         }
      ),
      EMERALD_RATE(
         "Emerald Rate",
         EconomySandboxData.UpgradeCategory.PRODUCTION,
         GuildResource.CROP,
         Items.EXPERIENCE_BOTTLE,
         "Decreases the time needed to produce emeralds on this territory",
         "Interval: %ss",
         new EconomySandboxData.UpgradeLevel[]{
            new EconomySandboxData.UpgradeLevel(0L, 4.0),
            new EconomySandboxData.UpgradeLevel(2000L, 3.0),
            new EconomySandboxData.UpgradeLevel(8000L, 2.0),
            new EconomySandboxData.UpgradeLevel(32000L, 1.0)
         }
      );

      private final String displayName;
      private final EconomySandboxData.UpgradeCategory category;
      private final GuildResource costResource;
      private final Item icon;
      private final String description;
      private final String bonusFormat;
      private final EconomySandboxData.UpgradeLevel[] levels;

      public int getMaxLevel() {
         return this.levels.length - 1;
      }

      public long getCost(int level) {
         int clamped = Math.clamp((long)level, 0, this.getMaxLevel());
         return this.levels[clamped].cost();
      }

      public double getBonus(int level) {
         int clamped = Math.clamp((long)level, 0, this.getMaxLevel());
         return this.levels[clamped].bonus();
      }

      public String formatBonus(int level) {
         double bonus = this.getBonus(level);
         return bonus == (double)((long)bonus)
            ? this.bonusFormat.formatted(String.valueOf((long)bonus))
            : this.bonusFormat.formatted(String.format(Locale.ROOT, "%.2f", bonus));
      }

      @Generated
      public String getDisplayName() {
         return this.displayName;
      }

      @Generated
      public EconomySandboxData.UpgradeCategory getCategory() {
         return this.category;
      }

      @Generated
      public GuildResource getCostResource() {
         return this.costResource;
      }

      @Generated
      public Item getIcon() {
         return this.icon;
      }

      @Generated
      public String getDescription() {
         return this.description;
      }

      @Generated
      public String getBonusFormat() {
         return this.bonusFormat;
      }

      @Generated
      public EconomySandboxData.UpgradeLevel[] getLevels() {
         return this.levels;
      }

      @Generated
      private SandboxUpgrade(
         final String displayName,
         final EconomySandboxData.UpgradeCategory category,
         final GuildResource costResource,
         final Item icon,
         final String description,
         final String bonusFormat,
         final EconomySandboxData.UpgradeLevel[] levels
      ) {
         this.displayName = displayName;
         this.category = category;
         this.costResource = costResource;
         this.icon = icon;
         this.description = description;
         this.bonusFormat = bonusFormat;
         this.levels = levels;
      }
   }

   public static enum TreasuryTier {
      VERY_LOW("Very Low", 0.0),
      LOW("Low", 0.1),
      MEDIUM("Medium", 0.2),
      HIGH("High", 0.25),
      VERY_HIGH("Very High", 0.3);

      private final String displayName;
      private final double rate;

      public EconomySandboxData.TreasuryTier next() {
         EconomySandboxData.TreasuryTier[] vals = values();
         return vals[(this.ordinal() + 1) % vals.length];
      }

      public EconomySandboxData.TreasuryTier prev() {
         EconomySandboxData.TreasuryTier[] vals = values();
         return vals[(this.ordinal() + vals.length - 1) % vals.length];
      }

      @Generated
      public String getDisplayName() {
         return this.displayName;
      }

      @Generated
      public double getRate() {
         return this.rate;
      }

      @Generated
      private TreasuryTier(final String displayName, final double rate) {
         this.displayName = displayName;
         this.rate = rate;
      }
   }

   public static enum UpgradeCategory {
      TOWER,
      BONUS,
      GUILD,
      SEEKING,
      STORAGE,
      PRODUCTION;
   }

   public static record UpgradeLevel(long cost, double bonus) {
   }
}
