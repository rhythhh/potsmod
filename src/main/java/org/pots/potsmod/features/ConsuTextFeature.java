package org.pots.potsmod.features;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.wynntils.core.components.Models;
import com.wynntils.core.text.StyledText;
import com.wynntils.models.gear.type.ConsumableType;
import com.wynntils.models.items.WynnItem;
import com.wynntils.models.items.items.game.CraftedConsumableItem;
import com.wynntils.models.stats.type.StatActualValue;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.TextRenderSetting;
import com.wynntils.utils.render.TextRenderTask;
import com.wynntils.utils.render.type.TextShadow;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.models.events.SlotRenderEvent;
import org.pots.potsmod.models.records.StatLabel;
import org.pots.potsmod.util.FileUtils;

public class ConsuTextFeature extends Feature {
   public static final String NO_TEXTURE_CATEGORY = "no_change";
   private static final String LABEL_DATA_KEY = "LABELTXT";
   private static final String MODEL_FLAG = "CUSTOM_MODEL";
   private static final String NAMESPACE = "potsmod";
   private static final Identifier LABELS = Identifier.fromNamespaceAndPath("potsmod", "consumable_labels.json");
   private static final Identifier RELOADER_ID = Identifier.fromNamespaceAndPath("potsmod", "consumable_textures");
   private static final Type LABEL_LIST_TYPE = (new TypeToken<List<StatLabel>>() {
   }).getType();
   private static final Gson GSON = new Gson();
   private static boolean reloadersRegistered;
   private static List<StatLabel> statLabels = List.of();
   private static List<String> textureCategories = List.of("no_change");
   private static Set<Identifier> textureModels = Set.of();

   public static void registerResourceReloaders() {
      if (!reloadersRegistered) {
         reloadersRegistered = true;
         ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(RELOADER_ID, (net.minecraft.server.packs.resources.ResourceManagerReloadListener) ConsuTextFeature::reloadResources);
         ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)client -> reloadResources(client.getResourceManager()));
      }
   }

   private static void reloadResources(ResourceManager resources) {
      statLabels = loadLabels(resources);
      textureModels = scanTextureModels(resources);
      textureCategories = buildTextureCategories();
      refreshLoadedItemModels();
   }

   public static List<String> textureCategoryOptions() {
      return textureCategories;
   }

   public static String resolveTextureCategory(String category) {
      String normalised = normalise(category);

      for (String option : textureCategories) {
         if (normalise(option).equals(normalised) || normalise(textureCategoryLabel(option)).equals(normalised)) {
            return option;
         }
      }

      return !normalised.isBlank() && !normalise("no_change").equals(normalised) && textureModels.isEmpty() ? category.trim() : "no_change";
   }

   public static String textureCategoryLabel(String category) {
      if (category != null && !category.isBlank() && !"no_change".equals(category)) {
         String text = category.trim().replace('-', '_');
         int namespace = text.indexOf(58);
         if (namespace >= 0 && namespace < text.length() - 1) {
            text = text.substring(namespace + 1);
         }

         StringBuilder label = new StringBuilder();

         for (String word : text.split("_+")) {
            if (!word.isBlank()) {
               if (!label.isEmpty()) {
                  label.append(' ');
               }

               label.append(Character.toUpperCase(word.charAt(0)));
               if (word.length() > 1) {
                  label.append(word.substring(1).toLowerCase(Locale.ROOT));
               }
            }
         }

         return label.isEmpty() ? "No Change" : label.toString();
      } else {
         return "No Change";
      }
   }

   public static void updateConsumableMetadata(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         if (!PotsmodConfig.getData().isConsuTextFeatureEnabled()) {
            clearMetadata(stack);
         } else if (!statLabels().isEmpty()) {
            ConsuTextFeature.StoredMetadata previous = storedMetadata(stack);
            Optional<ConsuTextFeature.DetectedConsumable> detected = detect(stack, previous);
            if (detected.isEmpty()) {
               preserveStoredModel(stack, previous);
            } else {
               ConsuTextFeature.DetectedConsumable consumable = detected.get();
               Identifier model = customModel(consumable.label(), consumable.type());
               updateDetectedMetadata(stack, previous, consumable.text(), model);
            }
         }
      }
   }

   public static void refreshLoadedItemModels() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null) {
         Set<ItemStack> refreshed = Collections.newSetFromMap(new IdentityHashMap<>());

         for (int i = 0; i < minecraft.player.getInventory().getContainerSize(); i++) {
            refreshStack(minecraft.player.getInventory().getItem(i), refreshed);
         }

         refreshMenu(minecraft.player.inventoryMenu, refreshed);
         refreshMenu(minecraft.player.containerMenu, refreshed);
      }
   }

   public static void renderFloatingLabel(GuiGraphics context, ItemStack stack, int itemX, int itemY) {
      if (PotsmodConfig.getData().isConsuTextFeatureEnabled()) {
         renderLabel(context, stack, itemX, itemY);
      }
   }

   private static List<StatLabel> statLabels() {
      if (statLabels.isEmpty()) {
         Minecraft minecraft = Minecraft.getInstance();
         statLabels = loadLabels(minecraft.getResourceManager());
      }

      return statLabels;
   }

   private static List<StatLabel> loadLabels(ResourceManager resources) {
      List<StatLabel> labels = new ArrayList<>();
      if (resources != null) {
         for (Resource resource : resources.getResourceStack(LABELS)) {
            labels.addAll(readLabels(resource));
         }
      }

      if (labels.isEmpty()) {
         try {
            labels.addAll(parseLabels(FileUtils.readFile("assets/potsmod/consumable_labels.json")));
         } catch (RuntimeException error) {
            PotsmodClient.LOGGER.warn("Could not read bundled consumable labels; keeping the last usable labels", error);
            return statLabels;
         }
      }

      return labels.isEmpty() ? statLabels : List.copyOf(labels);
   }

   private static List<StatLabel> readLabels(Resource resource) {
      try (InputStream stream = resource.open()) {
         return parseLabels(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
      } catch (IOException | JsonParseException error) {
         PotsmodClient.LOGGER.warn("Skipping unreadable consumable labels in resource pack {}", resource.sourcePackId(), error);
         return List.of();
      }
   }

   private static List<StatLabel> parseLabels(String json) {
      List<StatLabel> labels = GSON.fromJson(json, LABEL_LIST_TYPE);
      return labels == null ? List.of() : labels.stream()
         .filter(label -> label != null && label.ids() != null && !label.ids().isEmpty() && label.alias() != null && !label.alias().isBlank())
         .toList();
   }

   private static Set<Identifier> scanTextureModels(ResourceManager resources) {
      if (resources == null) {
         return Set.of();
      } else {
         LinkedHashSet<Identifier> models = new LinkedHashSet<>();
         resources.listResources("items", id -> modelFromItemDefinition(id) != null)
            .keySet()
            .stream()
            .map(ConsuTextFeature::modelFromItemDefinition)
            .forEach(models::add);
         return Collections.unmodifiableSet(models);
      }
   }

   private static Identifier modelFromItemDefinition(Identifier resource) {
      String path = resource.getPath();
      if (!path.endsWith(".json")) {
         return null;
      } else {
         String[] parts = path.substring(0, path.length() - ".json".length()).split("/");
         return parts.length >= 4 && "items".equals(parts[0]) && isTypedConsumable(ConsumableType.fromString(parts[parts.length - 1]))
            ? Identifier.fromNamespaceAndPath(resource.getNamespace(), String.join("/", Arrays.copyOfRange(parts, 1, parts.length)))
            : null;
      }
   }

   private static List<String> buildTextureCategories() {
      LinkedHashSet<String> categories = new LinkedHashSet<>();
      categories.add("no_change");
      textureModels.stream().map(ConsuTextFeature::categoryFromModel).filter(Objects::nonNull).forEach(categories::add);
      return List.copyOf(categories);
   }

   private static void refreshMenu(AbstractContainerMenu menu, Set<ItemStack> refreshed) {
      if (menu != null) {
         for (Slot slot : menu.slots) {
            refreshStack(slot.getItem(), refreshed);
         }

         refreshStack(menu.getCarried(), refreshed);
      }
   }

   private static void refreshStack(ItemStack stack, Set<ItemStack> refreshed) {
      if (stack != null && !stack.isEmpty() && refreshed.add(stack)) {
         updateConsumableMetadata(stack);
      }
   }

   private static Optional<ConsuTextFeature.DetectedConsumable> detect(ItemStack stack, ConsuTextFeature.StoredMetadata stored) {
      Optional<CraftedConsumableItem> wynnItem = craftedConsumable(stack, stored);
      if (!wynnItem.isEmpty() && isTypedConsumable(wynnItem.get().getConsumableType())) {
         CraftedConsumableItem consumable = wynnItem.get();
         List<StatActualValue> identifications = consumable.getIdentifications();
         StatLabel label = matchingLabel(identifications);
         return label == null
            ? Optional.empty()
            : Optional.of(new ConsuTextFeature.DetectedConsumable(consumable.getConsumableType(), label, labelText(label, identifications)));
      } else {
         return Optional.empty();
      }
   }

   private static Optional<CraftedConsumableItem> craftedConsumable(ItemStack stack, ConsuTextFeature.StoredMetadata stored) {
      Optional<CraftedConsumableItem> consumable = parseConsu(stack);
      if (consumable.isPresent()) {
         return consumable;
      } else {
         Identifier currentModel = (Identifier)stack.get(DataComponents.ITEM_MODEL);
         if (stored.model() != null && stored.model().equals(currentModel)) {
            stack.remove(DataComponents.ITEM_MODEL);

            Optional var4;
            try {
               var4 = parseConsu(stack);
            } finally {
               stack.set(DataComponents.ITEM_MODEL, currentModel);
            }

            return var4;
         } else {
            return Optional.empty();
         }
      }
   }

   private static Optional<CraftedConsumableItem> parseConsu(ItemStack stack) {
      Optional<WynnItem> item = Models.Item.getWynnItem(stack);
      return item.isPresent() && item.get() instanceof CraftedConsumableItem consumable
         ? Optional.of(consumable)
         : Models.Item.asWynnItem(stack, CraftedConsumableItem.class);
   }

   private static StatLabel matchingLabel(List<StatActualValue> identifications) {
      Set<String> ids = new LinkedHashSet<>();

      for (StatActualValue identification : identifications) {
         String id = identification.statType().getApiName();
         if (id != null && !id.isBlank()) {
            ids.add(id);
         }
      }

      for (StatLabel label : statLabels()) {
         int required = label.minCount() == null ? 1 : label.minCount();
         if (label.ids().stream().filter(ids::contains).count() >= (long)required) {
            return label;
         }
      }

      return null;
   }

   private static String labelText(StatLabel label, List<StatActualValue> identifications) {
      return !"{sign}ATK".equals(label.alias())
         ? label.alias()
         : identifications.stream()
            .filter(identification -> "rawAttackSpeed".equals(identification.statType().getApiName()))
            .findFirst()
            .map(identification -> (identification.value() < 0 ? "-" : "+") + "ATK")
            .orElse("ATK");
   }

   private static Identifier customModel(StatLabel label, ConsumableType type) {
      String category = resolveTextureCategory(PotsmodConfig.getData().getConsumableTextureCategory());
      if (!"no_change".equals(category) && label.texture() != null && !label.texture().isBlank()) {
         Identifier model = categoryTexture(category, label.texture(), type);
         return model != null && textureModels.contains(model) ? model : null;
      } else {
         return null;
      }
   }

   private static Identifier categoryTexture(String category, String texture, ConsumableType type) {
      String namespace = "potsmod";
      String path = category.trim();
      int separator = path.indexOf(58);
      if (separator >= 0) {
         namespace = path.substring(0, separator);
         path = path.substring(separator + 1);
      }

      while (path.endsWith("/")) {
         path = path.substring(0, path.length() - 1);
      }

      return Identifier.tryBuild(namespace, path + "/" + texture.trim() + "/" + type.name().toLowerCase(Locale.ROOT));
   }

   private static void clearMetadata(ItemStack stack) {
      CustomData data = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
      if (data != null) {
         CompoundTag tag = data.copyTag();
         Identifier currentModel = (Identifier)stack.get(DataComponents.ITEM_MODEL);
         Identifier storedModel = identifier(tag.getStringOr("CUSTOM_MODEL", ""));
         if (storedModel != null && storedModel.equals(currentModel)) {
            stack.remove(DataComponents.ITEM_MODEL);
         }

         if (tag.contains("LABELTXT") || tag.contains("CUSTOM_MODEL")) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, editable -> {
               editable.remove("LABELTXT");
               editable.remove("CUSTOM_MODEL");
            });
         }
      }
   }

   private static void preserveStoredModel(ItemStack stack, ConsuTextFeature.StoredMetadata metadata) {
      if (metadata.model() != null && !metadata.model().equals(stack.get(DataComponents.ITEM_MODEL))) {
         stack.set(DataComponents.ITEM_MODEL, metadata.model());
      }
   }

   private static void writeMetadata(ItemStack stack, String label, Identifier model) {
      CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
         tag.putString("LABELTXT", label);
         if (model != null) {
            tag.putString("CUSTOM_MODEL", model.toString());
         } else {
            tag.remove("CUSTOM_MODEL");
         }
      });
   }

   private static void updateDetectedMetadata(ItemStack stack, StoredMetadata previous, String label, Identifier model) {
      // Several render hooks can visit the same item every frame. Leave its
      // components untouched once the label and model are already current.
      if (!previous.matches(label, model)) {
         writeMetadata(stack, label, model);
      }

      Identifier current = stack.get(DataComponents.ITEM_MODEL);
      if (model != null && !model.equals(current)) {
         stack.set(DataComponents.ITEM_MODEL, model);
      } else if (model == null && previous.model() != null && previous.model().equals(current)) {
         stack.remove(DataComponents.ITEM_MODEL);
      }
   }

   private static ConsuTextFeature.StoredMetadata storedMetadata(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         CustomData data = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
         if (data == null) {
            return ConsuTextFeature.StoredMetadata.EMPTY;
         } else {
            CompoundTag tag = data.copyTag();
            String modelTag = tag.getStringOr("CUSTOM_MODEL", null);
            // Distinguish an absent override from a malformed older override
            // so the latter gets removed on the next successful detection.
            if (modelTag == null && tag.contains("CUSTOM_MODEL")) modelTag = "";
            return new ConsuTextFeature.StoredMetadata(tag.getStringOr("LABELTXT", ""), identifier(modelTag), modelTag);
         }
      } else {
         return ConsuTextFeature.StoredMetadata.EMPTY;
      }
   }

   private static void renderLabel(GuiGraphics context, ItemStack stack, int itemX, int itemY) {
      ConsuTextFeature.StoredMetadata stored = storedMetadata(stack);
      String label = stored.label();
      if (label.isBlank() && stack != null && !stack.isEmpty() && !statLabels().isEmpty()) {
         label = detect(stack, stored).map(ConsuTextFeature.DetectedConsumable::text).orElse("");
      }

      if (!label.isBlank()) {
         float scale = PotsmodConfig.getData().getIdScale();
         context.pose().pushMatrix();
         context.pose().scale(scale, scale);
         FontRenderer.getInstance()
            .renderText(
               context,
               (float)(itemX + PotsmodConfig.getData().getIdXOffset()) / scale,
               (float)(itemY + PotsmodConfig.getData().getIdYOffset()) / scale,
               new TextRenderTask(StyledText.fromUnformattedString(label), TextRenderSetting.DEFAULT.withTextShadow(TextShadow.OUTLINE))
            );
         context.pose().popMatrix();
      }
   }

   private static Identifier identifier(String value) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         int separator = trimmed.indexOf(58);
         return separator > 0 && separator < trimmed.length() - 1
            ? Identifier.tryBuild(trimmed.substring(0, separator), trimmed.substring(separator + 1))
            : null;
      } else {
         return null;
      }
   }

   private static String categoryFromModel(Identifier model) {
      String path = model.getPath();
      int separator = path.indexOf(47);
      if (separator <= 0) {
         return null;
      } else {
         String category = path.substring(0, separator);
         return "potsmod".equals(model.getNamespace()) ? category : model.getNamespace() + ":" + category;
      }
   }

   private static String normalise(String value) {
      return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
   }

   private static boolean isTypedConsumable(ConsumableType type) {
      return type == ConsumableType.FOOD || type == ConsumableType.POTION || type == ConsumableType.SCROLL;
   }

   @Override
   public void init() {
      REventBus.subscribe(this);
      registerResourceReloaders();
   }

   @Subscribe
   public void renderText(SlotRenderEvent event) {
      if (PotsmodConfig.getData().isConsuTextFeatureEnabled()) {
         updateConsumableMetadata(event.stack());
         renderLabel(event.context(), event.stack(), event.slotX(), event.slotY());
      }
   }

   private static record DetectedConsumable(ConsumableType type, StatLabel label, String text) {
   }

   private static record StoredMetadata(String label, Identifier model, String modelTag) {
      private static final ConsuTextFeature.StoredMetadata EMPTY = new ConsuTextFeature.StoredMetadata("", null, null);

      boolean matches(String wantedLabel, Identifier wantedModel) {
         return label.equals(wantedLabel) && Objects.equals(modelTag, wantedModel == null ? null : wantedModel.toString());
      }
   }
}
