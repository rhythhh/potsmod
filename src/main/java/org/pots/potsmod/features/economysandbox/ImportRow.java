package org.pots.potsmod.features.economysandbox;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.gui.TerritoryItem;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.pots.potsmod.managers.TerritoryBaseManager;

record ImportRow(String name, boolean hq, float treasuryBonus, Map<TerritoryUpgrade, Integer> upgrades) {
   private static final Pattern UPGRADE = Pattern.compile("^[-•]\\s*(.+?)\\s*\\[Lv\\.?\\s*(\\d{1,2})]$", 2);
   private static final Pattern TREASURY = Pattern.compile(".*Treasury Bonus:\\s*([0-9]+(?:\\.[0-9]+)?)%$", 2);
   private static final Pattern DATA = Pattern.compile(".*(?:\\d+\\s+(?:Emeralds|Ore|Wood|Fish|Crops) per Hour|[0-9,]+/[0-9,]+ stored)$", 2);

   private static String text(Component c) {
      return Objects.toString(ChatFormatting.stripFormatting(c.getString()), "").strip();
   }

   static Optional<ImportRow> read(ItemStack stack) {
      ItemLore data = (ItemLore)stack.get(DataComponents.LORE);
      if (data != null && !data.lines().isEmpty()) {
         List<Component> lines = data.lines();
         if (!text(lines.getLast()).equalsIgnoreCase("Left-Click to view territory")) {
            return Optional.empty();
         } else {
            String name = text(stack.getHoverName()).replaceFirst("^\\[!\\]\\s*", "");
            boolean hq = name.endsWith(" (HQ)");
            if (hq) {
               name = name.substring(0, name.length() - 5).strip();
            }

            String canonical = TerritoryBaseManager.canonicalName(name);
            if (!name.isBlank() && name.length() <= 96 && !name.chars().anyMatch(Character::isISOControl)) {
               float bonus = -1.0F;
               boolean resourceLine = false;
               EnumMap<TerritoryUpgrade, Integer> levels = new EnumMap<>(TerritoryUpgrade.class);

               for (Component component : lines) {
                  String s = text(component);
                  Matcher treasury = TREASURY.matcher(s);
                  if (treasury.matches()) {
                     bonus = Float.parseFloat(treasury.group(1));
                     resourceLine = true;
                  }

                  if (DATA.matcher(s).matches()) {
                     resourceLine = true;
                  }

                  if (s.toLowerCase(Locale.ROOT).contains("[lv")) {
                     Matcher up = UPGRADE.matcher(s);
                     if (!up.matches()) {
                        return Optional.empty();
                     }

                     TerritoryUpgrade key = TerritoryUpgrade.fromName(up.group(1).strip());
                     int level = Integer.parseInt(up.group(2));
                     if (key == null || level >= key.getLevels().length || levels.put(key, level) != null) {
                        return Optional.empty();
                     }
                  }
               }

               Optional<TerritoryItem> typed = Models.Item.asWynnItem(stack, TerritoryItem.class);
               if (typed.isPresent()) {
                  TerritoryItem known = typed.get();
                  String typedName = TerritoryBaseManager.canonicalName(known.getName());
                  boolean sameName = canonical != null ? canonical.equals(typedName) : known.getName().strip().equals(name);
                  if (!sameName || known.isHeadquarters() != hq || !known.getUpgrades().equals(levels)) {
                     return Optional.empty();
                  }

                  if (known.getTreasuryBonus() >= 0.0F) {
                     bonus = known.getTreasuryBonus();
                  }

                  resourceLine |= !known.getProduction().isEmpty() || !known.getStorage().isEmpty();
               }

               return resourceLine ? Optional.of(new ImportRow(canonical == null ? name : canonical, hq, bonus, Map.copyOf(levels))) : Optional.empty();
            } else {
               return Optional.empty();
            }
         }
      } else {
         return Optional.empty();
      }
   }
}
