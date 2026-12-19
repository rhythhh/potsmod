package org.pots.potsmod.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.gui.theme.FarmGui;

final class CharacterAtlasNoteScreen extends Screen {
   private final ClassSelectionScreen atlas;
   private final ClassAtlasMenu.Entry entry;
   private String draftName;
   private String draftDescription;
   private String draftColor;
   private String status = "";
   private int x, y, panelW, panelH;
   private int nameY, colorY, descriptionY;
   private EditBox name;
   private EditBox color;
   private MultiLineEditBox description;

   CharacterAtlasNoteScreen(ClassSelectionScreen atlas, ClassAtlasMenu.Entry entry, CharacterAtlasNotes.Details details) {
      super(Component.literal("Character appearance"));
      this.atlas = atlas;
      this.entry = entry;
      this.draftName = details.name();
      this.draftDescription = details.description();
      this.draftColor = CharacterAtlasNotes.colorHex(details.colorRgb());
   }

   @Override
   protected void init() {
      panelW = Math.min(322, width - 18);
      panelH = Math.min(223, height - 14);
      x = (width - panelW) / 2;
      y = (height - panelH) / 2;
      int w = panelW - 28;
      boolean compact = panelH < 174;
      nameY = y + (compact ? 30 : 40);
      colorY = nameY + (compact ? 27 : 36);
      descriptionY = colorY + (compact ? 27 : 35);
      name = new EditBox(font, x + 14, nameY, w, 16, Component.literal("Local nickname"));
      name.setMaxLength(CharacterAtlasNotes.MAX_NAME);
      name.setTextColor(0xfff6e5c7);
      name.setValue(draftName);
      name.setResponder(value -> draftName = value);
      name.setHint(Component.literal("Use Wynncraft / WynnExtras name"));
      addRenderableWidget(name);

      color = new EditBox(font, x + 14, colorY, Math.max(70, w - 136), 16, Component.literal("Local color, six hex digits"));
      color.setMaxLength(7);
      color.setTextColor(0xfff6e5c7);
      color.setValue(draftColor);
      color.setResponder(value -> draftColor = value);
      color.setHint(Component.literal("#RRGGBB"));
      addRenderableWidget(color);
      addRenderableWidget(Button.builder(Component.literal("Use Wynn color"), button -> {
         color.setValue("");
         status = "";
      }).bounds(x + panelW - 102, colorY - 1, 88, 18).build());

      description = MultiLineEditBox.builder().setX(x + 14).setY(descriptionY)
            .setPlaceholder(Component.literal("Add a short note for this character."))
            .setTextColor(0xfff6e5c7).setCursorColor(0xfff1bf75)
            .build(font, w, Math.max(15, y + panelH - 45 - descriptionY), Component.literal("Local description"));
      description.setCharacterLimit(CharacterAtlasNotes.MAX_DESCRIPTION);
      description.setValue(draftDescription);
      description.setValueListener(value -> draftDescription = value);
      addRenderableWidget(description);
      int buttons = y + panelH - 27;
      addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
            .bounds(x + 14, buttons, 77, 18).build());
      addRenderableWidget(Button.builder(Component.literal("Save"), button -> save())
            .bounds(x + panelW - 100, buttons, 86, 18).build());
      setInitialFocus(name);
   }

   private void save() {
      if (!atlas.canEditNotes(entry)) {
         status = "This server slot changed. Reopen its notes.";
         return;
      }
      if (!draftColor.isBlank() && CharacterAtlasNotes.parseColor(draftColor) == null) {
         status = "Enter a color like #75C78C, or leave it blank.";
         return;
      }
      if (!atlas.saveNotes(entry, draftName, draftDescription, draftColor)) {
         status = "Couldn't save the local appearance.";
         return;
      }
      onClose();
   }

   @Override
   public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(GuiGraphics g, int mx, int my, float delta) {
      atlas.renderMap(g, -1000, -1000, delta);
      g.fill(0, 0, width, height, 0x96152019);
      FarmGui.frame(g, x, y, panelW, panelH, 0xff29332a);
      g.drawString(font, "CHARACTER APPEARANCE", x + 14, y + 10, 0xffecc178);
      g.drawString(font, "Nickname", x + 14, nameY - 11, 0xffcbc7ae);
      g.drawString(font, "Accent color", x + 14, colorY - 10, 0xffcbc7ae);
      g.drawString(font, "Description", x + 14, descriptionY - 10, 0xffcbc7ae);
      Integer preview = CharacterAtlasNotes.parseColor(draftColor);
      if (preview == null && draftColor.isBlank()) preview = entry.wynnColorRgb();
      if (preview != null) {
         int swatchX = x + panelW - 119;
         g.fill(swatchX, colorY + 2, swatchX + 12, colorY + 14, 0xffb5c5a5);
         g.fill(swatchX + 1, colorY + 3, swatchX + 11, colorY + 13, 0xff000000 | preview);
      }
      FarmGui.text(g, font, status.isEmpty() ? "Local only. Blank uses the original appearance." : status, x + 14,
            y + panelH - 41, panelW - 28, status.isEmpty() ? 0xffbac6af : 0xfff2ae8b);
      super.render(g, mx, my, delta);
   }

   @Override
   public void tick() {
      if (!atlas.menuIsLive()) onClose();
   }

   @Override
   public void onClose() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen == this) mc.setScreen(atlas.menuIsLive() ? atlas : null);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
