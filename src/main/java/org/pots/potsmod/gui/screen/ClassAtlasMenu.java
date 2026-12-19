package org.pots.potsmod.gui.screen;

import com.wynntils.core.components.Models;
import com.wynntils.models.character.type.CharacterGamemode;
import com.wynntils.models.character.type.ClassType;
import com.wynntils.models.items.items.gui.CharacterItem;
import net.minecraft.client.Minecraft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemLore;

/** A view of Wynncraft's current character-pick inventory, not an account or class list. */
public final class ClassAtlasMenu {
   private static final int[] CHARACTER_SLOTS = {9, 10, 11, 18, 19, 20, 27, 28, 29, 36, 37, 38, 45, 46, 47};
   private static final int TRASH_CONTROL_SLOT = 7;
   private static final Pattern CLASS = Pattern.compile("^\\s*[-–•]?\\s*Class:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
   private static final Pattern LEVEL = Pattern.compile("^\\s*[-–•]?\\s*(?:Combat )?Level:\\s*(\\d{1,4})(?:\\s*\\(.*\\))?\\s*$", Pattern.CASE_INSENSITIVE);
   private static final Pattern FORMAT = Pattern.compile("§[0-9A-FK-ORX]", Pattern.CASE_INSENSITIVE);
   private static final Set<String> CREATE = Set.of("create a character", "create character", "new character");
   private static final Pattern LOCK = Pattern.compile(
         "^(?:locked(?: (?:character )?slot)?|(?:character )?slot (?:is )?locked|(?:unlock|purchase)(?: (?:a|another|this))? (?:character )?slot)(?:[.!])?$");
   private static final Pattern LORE_LOCK = Pattern.compile(
         "^(?:this (?:character )?slot is locked|(?:you (?:must|need to) )?(?:unlock|purchase) this (?:character )?slot)(?:[.!])?$");

   private static final Pattern CONFIRM_DELETE = Pattern.compile(
         "^(?:confirm|finish|accept)\\s+(?:(?:and|character)\\s+)?(?:delet|remov).*$", Pattern.CASE_INSENSITIVE);
   private static final Pattern CREATE_ACTION = Pattern.compile(
         "^(?:left[ -]?click|click(?: here)?|select)\\s*(?:to|:)\\s*(?:create|start)\\s+(?:a |another |your )?(?:new )?character\\b.*$",
         Pattern.CASE_INSENSITIVE);
   private static final Pattern CLASS_WORD = Pattern.compile(
         "(?<![\\p{L}\\p{N}])(?:" + String.join("|", Arrays.stream(ClassType.values())
               .filter(type -> type != ClassType.NONE)
               .flatMap(type -> java.util.stream.Stream.of(type.getName(), type.getActualName(true)))
               .sorted(java.util.Comparator.comparingInt(String::length).reversed()).map(Pattern::quote).toList())
               + ")(?![\\p{L}\\p{N}])", Pattern.CASE_INSENSITIVE);
   private static final Pattern DELETE_MODE = Pattern.compile(
         "^(?:you are (?:(?:now|currently) )?(?:in delet|deleting)|(?:character )?deletion mode (?:is )?(?:active|enabled)).*$",
         Pattern.CASE_INSENSITIVE);
   private static final Pattern SLOT_CONTROL = Pattern.compile(
         "^(?:cancel|confirm) (?:character )?(?:delet|remov).*$", Pattern.CASE_INSENSITIVE);
   private static final Pattern DIRECT_DELETE = Pattern.compile(
         "^(?:left[ -]?click|click(?: here)?)\\s*(?:to|:)\\s*(?:permanently )?(?:delete|remove)\\b.*$",
         Pattern.CASE_INSENSITIVE);

   private ClassAtlasMenu() {
   }

   public static boolean isManagementView(ChestMenu menu) {
      if (menu.getRowCount() != 6) return true;
      // Slot 7 is the ordinary trash button in the normal book. Presence alone does not
      // imply deletion mode: reject a real confirmation or destructive slot actions.
      ItemStack control = menu.getSlot(TRASH_CONTROL_SLOT).getItem();
      if (!control.isEmpty() && (CONFIRM_DELETE.matcher(readable(control.getHoverName().getString())).matches()
            || loreMatches(control, DELETE_MODE))) return true;
      for (int id : CHARACTER_SLOTS) {
         ItemStack item = menu.getSlot(id).getItem();
         if (!item.isEmpty() && (SLOT_CONTROL.matcher(readable(item.getHoverName().getString())).matches()
               || loreMatches(item, DIRECT_DELETE))) return true;
      }
      return false;
   }

   private static boolean loreMatches(ItemStack stack, Pattern pattern) {
      ItemLore lore = stack.get(DataComponents.LORE);
      return lore != null && lore.lines().stream()
            .map(line -> readable(line.getString()).replaceFirst("^[-–•]\\s*", ""))
            .anyMatch(line -> pattern.matcher(line).matches());
   }

   public static List<Entry> read(ChestMenu menu) {
      if (isManagementView(menu)) return List.of();
      var entries = new ArrayList<Entry>(CHARACTER_SLOTS.length);
      for (int i = 0; i < CHARACTER_SLOTS.length; i++) {
         int slot = CHARACTER_SLOTS[i];
         Entry entry = readEntry(slot, i + 1, menu.getSlot(slot).getItem());
         if (entry != null) entries.add(entry);
      }
      return CharacterAtlasAppearance.withWynnExtrasNicknames(entries);
   }

   /** Visual rank is independent from the actual Wynncraft container slot. */
   public static List<Entry> visualOrder(List<Entry> entries, boolean playtimeFirst) {
      Comparator<Entry> order = Comparator.comparingInt(Entry::number);
      if (playtimeFirst) {
         order = Comparator.comparing(Entry::kind)
               .thenComparing(Comparator.comparingDouble(Entry::playtimeHours).reversed())
               .thenComparing(order);
      }
      return entries.stream().sorted(order).toList();
   }

   private static Entry readEntry(int slot, int number, ItemStack stack) {
      // Air and filler do not grant slots. Only show creation if the server provided an affordance.
      if (stack.isEmpty()) return null;

      String rawTitle = stack.getHoverName().getString();
      String title = readable(rawTitle);
      String key = title.toLowerCase(Locale.ROOT).replaceFirst("^\\[|\\]$", "");
      ItemLore lore = stack.get(DataComponents.LORE);
      List<Component> lines = lore == null ? List.of() : lore.lines();
      boolean locked = LOCK.matcher(key).matches() || lines.stream()
            .map(line -> readable(line.getString()).toLowerCase(Locale.ROOT))
            .anyMatch(line -> LORE_LOCK.matcher(line.replaceFirst("^[-–•]\\s*", "")).matches());
      if (locked) {
         return new Entry(slot, number, Kind.LOCKED, ClassType.NONE, "", "Locked slot", 0, "", CharacterAtlasPlaytime.UNKNOWN, stack.copy());
      }

      // Prefer the same parser Wynntils uses for real slot names, levels and challenge icons.
      CharacterItem detected = Models.Item.asWynnItem(stack, CharacterItem.class).orElse(null);
      if (detected != null && !detected.isFromCreation() && detected.getClassType() != ClassType.NONE) {
         ClassType type = detected.getClassType();
         double hours = CharacterAtlasPlaytime.read(lines.stream().map(line -> readable(line.getString())).toList());
         if (hours == CharacterAtlasPlaytime.UNKNOWN) hours = CharacterAtlasPlaytime.read(visibleTooltip(stack));
         String classLabel = type.getActualName(detected.isReskinned());
         return savedEntry(slot, number, type, classLabel, fallbackName(readable(detected.getClassName()), classLabel),
               detected.getLevel() > 0 ? detected.getLevel() : readLevel(lines), formatModes(detected.getGamemodes()), hours, stack, lines);
      }

      if (CREATE.contains(key) || loreMatches(stack, CREATE_ACTION)) {
         return new Entry(slot, number, Kind.EMPTY, ClassType.NONE, "", "Empty slot", 0, "", CharacterAtlasPlaytime.UNKNOWN, stack.copy());
      }

      // Tooltip text may be delivered without the strict lore field or an XP suffix.
      // This only runs for the live six-row character book and its published slot indices.
      List<String> visible = visibleTooltip(stack);
      if (visible.stream().anyMatch(line -> LOCK.matcher(line.toLowerCase(Locale.ROOT)).matches())) {
         return new Entry(slot, number, Kind.LOCKED, ClassType.NONE, "", "Locked slot", 0, "", CharacterAtlasPlaytime.UNKNOWN, stack.copy());
      }
      if (visible.stream().anyMatch(line -> CREATE.contains(line.toLowerCase(Locale.ROOT).replaceFirst("^\\[|\\]$", ""))
            || CREATE_ACTION.matcher(line.replaceFirst("^[-–•]\\s*", "")).matches())) {
         return new Entry(slot, number, Kind.EMPTY, ClassType.NONE, "", "Empty slot", 0, "", CharacterAtlasPlaytime.UNKNOWN, stack.copy());
      }

      String variant = "";
      boolean hasClassField = false;
      for (String line : visible) {
         Matcher clazz = CLASS.matcher(line);
         if (!clazz.matches()) continue;
         hasClassField = true;
         Matcher word = CLASS_WORD.matcher(clazz.group(1).strip());
         if (word.find()) { variant = word.group(); break; }
      }
      if (variant.isEmpty()) {
         for (String line : visible) {
            Matcher word = CLASS_WORD.matcher(line);
            if (word.find()) { variant = word.group(); break; }
         }
      }
      boolean nativeNickname = CharacterAtlasAppearance.hasCharacterIcon(rawTitle);
      if ((!variant.isEmpty() || hasClassField || nativeNickname) && !title.isBlank()) {
         ClassType type = ClassType.fromName(variant);
         String shown = type == ClassType.NONE ? "Character" : type.getActualName(ClassType.isReskinned(variant));
         return savedEntry(slot, number, type, shown, title, readLevel(lines), "", CharacterAtlasPlaytime.read(visible), stack, lines);
      }
      return null;
   }

   private static Entry savedEntry(int slot, int number, ClassType type, String classLabel, String stableName,
         int level, String modes, double hours, ItemStack stack, List<Component> lore) {
      var look = CharacterAtlasAppearance.fromNative(stack, classLabel, stableName, lore);
      return new Entry(slot, number, Kind.SAVED, type, classLabel, stableName, level, modes, hours,
            stack.copy(), look.nickname(), look.colorRgb());
   }

   private static List<String> visibleTooltip(ItemStack stack) {
      return stack.getTooltipLines(Item.TooltipContext.EMPTY, Minecraft.getInstance().player, TooltipFlag.NORMAL)
            .stream().map(line -> readable(line.getString())).toList();
   }

   private static int readLevel(List<Component> lines) {
      for (Component line : lines) {
         Matcher level = LEVEL.matcher(readable(line.getString()));
         if (level.matches()) return Integer.parseInt(level.group(1));
      }
      return 0;
   }

   static String readable(String text) {
      String plain = FORMAT.matcher(text).replaceAll("");
      var result = new StringBuilder(plain.length());
      plain.codePoints().forEach(cp -> {
         int type = Character.getType(cp);
         if ((cp < 0xD0000 || cp > 0xD01FF) && type != Character.PRIVATE_USE && type != Character.FORMAT && !Character.isISOControl(cp)) {
            result.appendCodePoint(cp);
         }
      });
      return result.toString().strip().replaceAll("\\s+", " ");
   }

   private static String fallbackName(String name, String variant) {
      return name.isBlank() ? variant : name;
   }

   private static String formatModes(Set<CharacterGamemode> modes) {
      if (modes.isEmpty()) return "Normal mode";
      return String.join(" / ", Arrays.stream(CharacterGamemode.values())
            .filter(modes::contains)
            .map(mode -> switch (mode) {
               case HUNTED -> "Hunted";
               case IRONMAN -> "Ironman";
               case ULTIMATE_IRONMAN -> "Ultimate Ironman";
               case CRAFTSMAN -> "Craftsman";
               case HARDCORE -> "Hardcore";
            }).toList());
   }

   public enum Control {
      DELETIONS(TRASH_CONTROL_SLOT, "(?:delet|trash|remov)"),
      BACKUPS(25, "(?:backup|restor)");

      private final int slot;
      private final Pattern hint;

      Control(int slot, String hint) {
         this.slot = slot;
         this.hint = Pattern.compile(hint, Pattern.CASE_INSENSITIVE);
      }

      public int slot() {
         return slot;
      }

      public ItemStack item(ChestMenu menu) {
         if (menu.getRowCount() != 6) return ItemStack.EMPTY;
         ItemStack item = menu.getSlot(slot).getItem();
         if (item.isEmpty()) return item;
         if (hint.matcher(readable(item.getHoverName().getString())).find()) return item;
         ItemLore lore = item.get(DataComponents.LORE);
         return lore != null && lore.lines().stream()
               .anyMatch(line -> hint.matcher(readable(line.getString())).find()) ? item : ItemStack.EMPTY;
      }
   }

   public enum Kind { SAVED, EMPTY, LOCKED }

   public record Entry(int slot, int number, Kind kind, ClassType type, String classLabel,
         String name, int level, String modes, double playtimeHours, ItemStack snapshot,
         String nickname, Integer wynnColorRgb) {
      public Entry(int slot, int number, Kind kind, ClassType type, String classLabel,
            String name, int level, String modes, double playtimeHours, ItemStack snapshot) {
         this(slot, number, kind, type, classLabel, name, level, modes, playtimeHours, snapshot, "", null);
      }

      Entry withNickname(String nickname) {
         return new Entry(slot, number, kind, type, classLabel, name, level, modes, playtimeHours, snapshot, nickname, wynnColorRgb);
      }

      public boolean actionable() {
         return kind != Kind.LOCKED;
      }

      public boolean stillMatches(ChestMenu menu) {
         return ItemStack.matches(snapshot, menu.getSlot(slot).getItem());
      }
   }
}
