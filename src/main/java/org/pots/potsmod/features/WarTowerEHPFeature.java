package org.pots.potsmod.features;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.models.events.BossBarNameEvent;

public class WarTowerEHPFeature extends Feature {
   private static final Pattern TOWER_PATTERN = Pattern.compile(
      "§3\\[([A-Za-z]{3,4})] §b([\\p{L}\\p{M}0-9 '’\\-]+)§7 - §4❤ ([0-9]+)§7 \\(§6([0-9]+(?:\\.[0-9]+)?)%§7\\) - §c☠ ([0-9]+)-([0-9]+)§7 \\(§b([0-9]\\.[0-9]*)x§7\\)"
   );

   private Component replaceEHP(Component text) {
      Matcher matcher = TOWER_PATTERN.matcher(text.getString());
      if (!matcher.matches()) {
         return text;
      }

      try {
         String tag = matcher.group(1);
         String name = matcher.group(2);
         int health = Integer.parseInt(matcher.group(3));
         double defencePercent = Double.parseDouble(matcher.group(4));
         int lowDamage = Integer.parseInt(matcher.group(5));
         int highDamage = Integer.parseInt(matcher.group(6));
         double attackSpeed = Double.parseDouble(matcher.group(7));
         if (defencePercent >= 100.0 || !Double.isFinite(attackSpeed)) {
            return text;
         }
         long effectiveHealth = (long)((double)health / (1.0 - defencePercent / 100.0));
         return Component.nullToEmpty(
            "§3["
               + tag
               + "] §b"
               + name
               + "§7 - §4❤ "
               + effectiveHealth
               + (PotsmodConfig.getData().isTowerShowBaseHp() ? " §7(" + health + " HP)" : "")
               + (PotsmodConfig.getData().isTowerShowDefensePercent() ? " §7(§6" + matcher.group(4) + "%§7)" : "")
               + "§7 - §c☠ "
               + lowDamage
               + "-"
               + highDamage
               + "§7 (§b"
               + attackSpeed
               + "x§7)"
         );
      } catch (NumberFormatException ignored) {
         return text;
      }
   }

   @Subscribe
   public void onBossBarName(BossBarNameEvent event) {
      event.setTitle(this.replaceEHP(event.getTitle()));
   }

   @Override
   public void init() {
      REventBus.subscribe(this);
   }
}
