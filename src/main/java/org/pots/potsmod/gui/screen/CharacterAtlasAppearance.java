package org.pots.potsmod.gui.screen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

final class CharacterAtlasAppearance {
   private static final Pattern NICKNAME = Pattern.compile("^(?:[-–•]\\s*)?(?:Nickname|Character Name):\\s*(.+)$", Pattern.CASE_INSENSITIVE);
   private static final Pattern CLASS = Pattern.compile("^(?:[-–•]\\s*)?Class:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
   private static final Pattern LEGACY = Pattern.compile("§[0-9a-fk-orx]", Pattern.CASE_INSENSITIVE);
   private static final Pattern ID = Pattern.compile("[A-Za-z0-9_:-]{8,80}");
   private static final List<String> ROOT_ID = List.of("character_id", "characterId", "character_uuid", "characterUuid",
         "class_id", "classId", "class_uuid", "classUuid");
   private static final List<String> SCOPED_ID = List.of("id", "uuid", "character_id", "character_uuid", "class_id", "class_uuid");
   private static final Set<String> STOCK_NAMES = Set.of("archer", "hunter", "mage", "dark wizard", "warrior", "knight",
         "assassin", "ninja", "shaman", "skyseer", "character", "not defined", "none");

   private CharacterAtlasAppearance() {}

   record NativeLook(String nickname, Integer colorRgb) {}

   static NativeLook fromNative(ItemStack item, String classLabel, String recognizedName, List<Component> lore) {
      Component nativeName = item.getHoverName();
      String nickname = "";
      for (Component entry : lore) {
         var labeled = NICKNAME.matcher(ClassAtlasMenu.readable(entry.getString()));
         if (labeled.matches()) {
            nickname = customName(labeled.group(1), classLabel, true);
            if (!nickname.isEmpty()) break;
         }
      }
      if (nickname.isEmpty() && hasCharacterIcon(nativeName.getString())) {
         nickname = customName(recognizedName, classLabel, false);
      }

      // Wynncraft's configurable character icon hue is sent as a custom potion RGB.
      var potion = item.get(DataComponents.POTION_CONTENTS);
      Integer nativeColor = potion == null ? null : potion.customColor().orElse(null);
      if (nativeColor != null && (nativeColor < 0 || nativeColor > 0xffffff)) nativeColor = null;
      if (nativeColor == null && !nickname.isEmpty()) {
         nativeColor = labeledValueColor(lore, NICKNAME, nickname);
      }
      if (nativeColor == null) {
         nativeColor = exactTitleColor(nativeName, nickname.isEmpty() ? classLabel : nickname);
      }
      if (nativeColor == null) nativeColor = labeledValueColor(lore, CLASS, classLabel);
      return new NativeLook(nickname, nativeColor);
   }

   static boolean hasCharacterIcon(String title) {
      return LEGACY.matcher(title).replaceAll("").strip().codePoints().findFirst()
            .stream().anyMatch(cp -> cp >= 0xD000B && cp <= 0xD00C8);
   }

   private static String customName(String text, String classLabel, boolean explicit) {
      String label = ClassAtlasMenu.readable(text);
      if (label.isBlank() || label.equalsIgnoreCase("None") || label.equalsIgnoreCase("Not Defined")) return "";
      if (!explicit && (label.equalsIgnoreCase(classLabel)
            || STOCK_NAMES.stream().anyMatch(label::equalsIgnoreCase))) return "";
      return crop(label);
   }

   private static String crop(String label) {
      return label.codePointCount(0, label.length()) <= CharacterAtlasNotes.MAX_NAME ? label
            : label.substring(0, label.offsetByCodePoints(0, CharacterAtlasNotes.MAX_NAME)).stripTrailing();
   }

   private static Integer exactTitleColor(Component title, String value) {
      if (value.isBlank()) return null;
      var line = StyledLine.read(title);
      if (!line.text().equalsIgnoreCase(value)) return null;
      Integer color = line.accent(0, line.text().length());
      // The character annotator's generic gold title is decoration, not a per-character hue.
      return color == null || color == 0xffaa00 ? null : color;
   }

   private static Integer labeledValueColor(List<Component> lore, Pattern label, String value) {
      if (value.isBlank()) return null;
      for (Component entry : lore) {
         StyledLine line = StyledLine.read(entry);
         var match = label.matcher(line.text());
         if (!match.matches() || !match.group(1).equalsIgnoreCase(value)) continue;
         Integer color = line.accent(match.start(1), match.end(1));
         if (color != null && !color.equals(line.accent(0, match.start(1)))) return color;
      }
      return null;
   }

   private record StyledLine(String text, List<Integer> colors) {
      static StyledLine read(Component component) {
         var text = new StringBuilder();
         var colors = new ArrayList<Integer>();
         component.visit((style, part) -> {
            Integer withColor = style.getColor() == null ? null : style.getColor().getValue();
            for (int i = 0; i < part.length();) {
               int cp = part.codePointAt(i);
               int width = Character.charCount(cp);
               if (cp == '§' && i + 1 < part.length()) {
                  ChatFormatting legacy = ChatFormatting.getByCode(part.charAt(i + 1));
                  if (legacy != null) {
                     if (legacy == ChatFormatting.RESET) withColor = null;
                     else if (legacy.isColor()) withColor = legacy.getColor();
                     i += 2;
                     continue;
                  }
               }
               i += width;
               int type = Character.getType(cp);
               if ((cp >= 0xD0000 && cp <= 0xD01FF) || type == Character.PRIVATE_USE
                     || type == Character.FORMAT || Character.isISOControl(cp)) continue;
               if (Character.isWhitespace(cp)) {
                  if (!text.isEmpty() && text.charAt(text.length() - 1) != ' ') {
                     text.append(' ');
                     colors.add(null);
                  }
               } else {
                  text.appendCodePoint(cp);
                  for (int n = 0; n < width; n++) colors.add(withColor);
               }
            }
            return Optional.empty();
         }, Style.EMPTY);
         return new StyledLine(text.toString().stripTrailing(), colors);
      }

      Integer accent(int start, int end) {
         Map<Integer, Integer> counts = new HashMap<>();
         int letters = 0;
         for (int i = start; i < end; i++) {
            if (!Character.isLetterOrDigit(text.charAt(i))) continue;
            letters++;
            Integer rgb = colors.get(i);
            if (rgb == null || generic(rgb)) continue;
            counts.merge(rgb, 1, Integer::sum);
         }
         int min = Math.max(1, (letters * 2 + 2) / 3);
         return counts.entrySet().stream().filter(entry -> entry.getValue() >= min)
               .map(Map.Entry::getKey).findFirst().orElse(null);
      }

      private static boolean generic(int rgb) {
         return rgb == 0x000000 || rgb == 0xffffff || rgb == 0xaaaaaa || rgb == 0x555555;
      }
   }

   /** Optional local lookup. Do not copy WynnExtras' fuzzy matching or create missing records. */
   static List<ClassAtlasMenu.Entry> withWynnExtrasNicknames(List<ClassAtlasMenu.Entry> entries) {
      if (!FabricLoader.getInstance().isModLoaded("wynnextras")) return List.copyOf(entries);
      Map<String, Integer> counts = new HashMap<>();
      Map<Integer, String> idBySlot = new HashMap<>();
      for (ClassAtlasMenu.Entry entry : entries) {
         if (entry.kind() != ClassAtlasMenu.Kind.SAVED) continue;
         String id = stableId(entry.snapshot());
         if (!id.isEmpty()) {
            idBySlot.put(entry.slot(), id);
            counts.merge(id, 1, Integer::sum);
         }
      }
      if (counts.isEmpty()) return List.copyOf(entries);
      Map<String, String> aliases = ExtrasAccess.read();
      if (aliases.isEmpty()) return List.copyOf(entries);
      return entries.stream().map(entry -> {
         String id = idBySlot.get(entry.slot());
         String alias = id == null || counts.get(id) != 1 ? null : aliases.get(id);
         return alias == null ? entry : entry.withNickname(alias);
      }).toList();
   }

   static String stableId(ItemStack stack) {
      var data = stack.get(DataComponents.CUSTOM_DATA);
      if (data == null) return "";
      CompoundTag root = data.copyTag();
      Set<String> ids = new HashSet<>();
      collectIds(root, ROOT_ID, ids);
      root.getCompound("character").ifPresent(tag -> collectIds(tag, SCOPED_ID, ids));
      root.getCompound("class").ifPresent(tag -> collectIds(tag, SCOPED_ID, ids));
      return ids.size() == 1 ? ids.iterator().next() : "";
   }

   private static void collectIds(CompoundTag tag, List<String> keys, Set<String> ids) {
      for (String key : keys) {
         String id = tag.getStringOr(key, "").strip();
         if (ID.matcher(id).matches()) ids.add(id);
      }
   }

   private record ExtrasAccess(Field instance, Field aliases, Method identities, Field stableId) {
      private static ExtrasAccess access = find();

      static Map<String, String> read() {
         ExtrasAccess available = access;
         if (available == null) return Map.of();
         try {
            Object config = available.instance().get(null);
            if (config == null || !(available.aliases().get(config) instanceof Map<?, ?> names) || names.isEmpty()
                  || !(available.identities().invoke(null) instanceof Map<?, ?> records)) return Map.of();
            Map<String, String> stableByLocalId = new HashMap<>();
            for (var entry : records.entrySet()) {
               if (!(entry.getKey() instanceof String key) || entry.getValue() == null
                     || !available.stableId().getDeclaringClass().isInstance(entry.getValue())) continue;
               if (available.stableId().get(entry.getValue()) instanceof String value) stableByLocalId.put(key, value);
            }
            return uniqueExternalNicknames(stableByLocalId, names);
         } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            access = null;
            return Map.of();
         }
      }

      private static ExtrasAccess find() {
         try {
            ClassLoader loader = CharacterAtlasAppearance.class.getClassLoader();
            Class<?> config = Class.forName("julianh06.wynnextras.config.WynnExtrasConfig", false, loader);
            Class<?> data = Class.forName("julianh06.wynnextras.features.misc.ClassSelectionData", false, loader);
            Class<?> identity = Class.forName("julianh06.wynnextras.features.misc.ClassSelectionData$CharIdentity", false, loader);
            return new ExtrasAccess(config.getField("INSTANCE"), config.getField("clientNicknames"),
                  data.getMethod("getCharIdentities"), identity.getField("stableId"));
         } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            return null;
         }
      }
   }

   static Map<String, String> uniqueExternalNicknames(Map<String, String> stableByLocalId, Map<?, ?> nicknames) {
      Map<String, Integer> counts = new HashMap<>();
      stableByLocalId.values().forEach(id -> counts.merge(id, 1, Integer::sum));
      Map<String, String> aliases = new HashMap<>();
      stableByLocalId.forEach((key, id) -> {
         if (!ID.matcher(id).matches() || counts.get(id) != 1 || !(nicknames.get(key) instanceof String name)) return;
         String clean = customName(name, "", true);
         if (!clean.isEmpty()) aliases.put(id, clean);
      });
      return Map.copyOf(aliases);
   }
}
