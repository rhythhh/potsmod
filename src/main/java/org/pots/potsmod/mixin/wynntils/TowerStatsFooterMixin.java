package org.pots.potsmod.mixin.wynntils;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.wynntils.features.overlays.TowerStatsFeature;
import com.wynntils.models.war.event.GuildWarEvent.Ended;
import com.wynntils.models.war.type.WarBattleInfo;
import com.wynntils.models.war.type.WarTowerState;
import com.wynntils.utils.StringUtils;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.ClickEvent.CopyToClipboard;
import org.pots.potsmod.util.WarTowerLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(
   value = {TowerStatsFeature.class},
   remap = false
)
public abstract class TowerStatsFooterMixin {
   @Unique
   private static final int potsmod$POTATO_GOLD = 13145426;

   @WrapOperation(
      method = {"onWarEnd"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/wynntils/utils/mc/McUtils;sendWynntilsPrefixMessage",
         remap = false
      )},
      require = 0
   )
   private void potsmod$formatWarReport(Component original, Operation<Void> send, Ended event) {
      WarBattleInfo war = event.getWarBattleInfo();
      WarTowerState initial = war.getInitialState();
      String levels = WarTowerLevels.infer(initial.damage().low(), initial.damage().high(), initial.health(), initial.attackSpeed(), initial.defense());
      String clipboard = potsmod$clipboard(war, levels);
      MutableComponent report = original.plainCopy().withStyle(original.getStyle().withClickEvent(new CopyToClipboard(clipboard)));
      List<Component> parts = original.getSiblings();
      Component upgrades = Component.literal("Upgrades: ")
         .withStyle(ChatFormatting.WHITE)
         .append(Component.literal(levels).withStyle(ChatFormatting.RED))
         .append(Component.literal("\n"));
      boolean inserted = false;

      for (int i = 0; i < parts.size(); i++) {
         Component part = parts.get(i);
         if (i == parts.size() - 1 && potsmod$isDivider(part)) {
            report.append(upgrades);
            inserted = true;
         }

         report.append(potsmod$tintDividers(part));
      }

      if (!inserted) {
         report.append(Component.literal("\n")).append(upgrades);
      }

      send.call(new Object[]{report});
   }

   @Unique
   private static boolean potsmod$isDivider(Component c) {
      String s = c.plainCopy().getString().strip();
      return s.length() >= 8 && s.chars().allMatch(ch -> ch == 61);
   }

   @Unique
   private static Component potsmod$tintDividers(Component c) {
      MutableComponent copy = c.plainCopy().withStyle(c.getStyle());
      if (potsmod$isDivider(c)) {
         copy.withStyle(style -> style.withColor(13145426).withUnderlined(true));
      }

      for (Component child : c.getSiblings()) {
         copy.append(potsmod$tintDividers(child));
      }

      return copy;
   }

   @Unique
   private static String potsmod$clipboard(WarBattleInfo war, String levels) {
      WarTowerState end = war.getCurrentState();
      String result = end.health() == 0L ? "Captured " : "War ended at ";
      String opponent = end.health() == 0L ? " from [" : " against [";
      return result
         + war.getTerritory()
         + opponent
         + war.getOwnerGuild()
         + "] Initial Stats: "
         + potsmod$stats(war.getInitialState())
         + " | End Stats: "
         + potsmod$stats(end)
         + " Upgrades: "
         + levels
         + " Time in war: "
         + StringUtils.formatDuration(war.getTotalLengthSeconds(), true)
         + " DPS: "
         + StringUtils.integerToShortString(war.getDps(Long.MAX_VALUE));
   }

   @Unique
   private static String potsmod$stats(WarTowerState stats) {
      String defense = String.format(Locale.ROOT, "%.2f", stats.defense()).replaceFirst("\\.?0+$", "");
      return String.format(
         Locale.ROOT,
         "Damage: %d-%d, Attack Speed: %.2fx, HP: %s, Defense: %s%%",
         stats.damage().low(),
         stats.damage().high(),
         stats.attackSpeed(),
         StringUtils.integerToShortString(stats.health()),
         defense
      );
   }
}
