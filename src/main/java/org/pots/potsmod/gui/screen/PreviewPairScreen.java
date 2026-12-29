package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.managers.RemoteGamePreview;

/** Local consent and pairing UI. Opening it or pasting never starts capture. */
public final class PreviewPairScreen extends Screen {
   private static final String DISCLOSURE = "Only this Minecraft view, including visible game chat, goes to your private viewer about every 5 seconds for up to an hour. Menus are not captured. Stop in General → Remote Control.";
   private final Screen parent;
   private FarmWidgets.Input code;
   private FarmWidgets.Action start, paste;
   private FarmLayout.Rect panel;
   private int fieldY, noteY;
   private String feedback = "";
   private boolean managing;

   public PreviewPairScreen(Screen parent) {
      super(Component.literal("Game preview"));
      this.parent = parent;
   }

   @Override protected void init() {
      String draft = code == null ? "" : code.getValue();
      clearWidgets();
      clearFocus();
      code=null; start=null; paste=null;
      managing=RemoteGamePreview.isEnabled() && !RemoteGamePreview.isStarting();
      int w=Math.max(100,Math.min(width-12,348)), inner=w-24;
      int lines=font.split(Component.literal(DISCLOSURE), inner).size();
      int h=managing ? 103 : 148+lines*(font.lineHeight+1);
      panel=new FarmLayout.Rect((width-w)/2,Math.max(1,(height-h)/2),w,h);
      int x=panel.x()+12;
      if(managing) {
         addRenderableWidget(FarmWidgets.chip(font,new FarmLayout.Rect(x,panel.bottom()-30,62,20),"Back",this::onClose));
         addRenderableWidget(FarmWidgets.chip(font,new FarmLayout.Rect(panel.right()-112,panel.bottom()-30,100,20),"Stop sharing",()->{
            RemoteGamePreview.stop(); onClose();
         }));
         return;
      }
      fieldY=panel.y()+52+lines*(font.lineHeight+1);
      noteY=fieldY+26;
      code=addRenderableWidget(new FarmWidgets.Input(font,new FarmLayout.Rect(x,fieldY,inner-56,22),"One-time pairing code","Pairing code",false));
      code.setMaxLength(128);
      code.setValue(draft);
      code.setResponder(s->feedback="");
      paste=addRenderableWidget(FarmWidgets.chip(font,new FarmLayout.Rect(panel.right()-62,fieldY,50,22),"Paste",this::pasteCode));
      start=addRenderableWidget(FarmWidgets.chip(font,new FarmLayout.Rect(panel.right()-113,panel.bottom()-31,101,21),"Start sharing",()->{
         String candidate=code.getValue().strip();
         if(candidate.matches("[A-Za-z0-9_-]{32}")) RemoteGamePreview.startFromScreen(this,candidate);
      }));
      addRenderableWidget(FarmWidgets.chip(font,new FarmLayout.Rect(x,panel.bottom()-31,62,21),"Cancel",this::onClose));
      setInitialFocus(code);
      updateButtons();
   }

   private void pasteCode() {
      if(minecraft==null || RemoteGamePreview.isStarting()) return;
      String clip=minecraft.keyboardHandler.getClipboard();
      String candidate=clip==null?"":clip.strip();
      if(!candidate.matches("[A-Za-z0-9_-]{32}")) {
         feedback("Clipboard has no valid 32-character code. Copy one on the website.");
         return;
      }
      code.setValue(candidate);
      setFocused(code);
      feedback("");
      updateButtons();
   }

   private void updateButtons() {
      if(code==null) return;
      boolean pending=RemoteGamePreview.isStarting();
      start.active=!pending && BackendManager.isRemoteControlAllowed() && code.getValue().strip().matches("[A-Za-z0-9_-]{32}");
      paste.active=!pending;
      code.setEditable(!pending);
   }

   public void feedback(String message) { feedback=message; }
   @Override public void tick() {
      if(managing && !RemoteGamePreview.isEnabled()) { managing=false; feedback=RemoteGamePreview.status(); init(); }
      updateButtons();
   }

   @Override public void render(GuiGraphics g,int mx,int my,float delta) {
      g.fill(0,0,width,height,0x99000000);
      FarmGui.frame(g,panel.x(),panel.y(),panel.w(),panel.h(),-14343127);
      int x=panel.x()+12, y=panel.y()+12, room=panel.w()-24;
      FarmGui.heading(g,font,managing ? "Game preview · Sharing" : "Share your Minecraft game?",x,y,room,1.08F,-4916);
      if(managing) {
         FarmGui.text(g,font,"Sharing is on. Menus pause screenshots.",x,y+27,room,-3095628);
         FarmGui.text(g,font,"You do not need another code.",x,y+39,room,-3095628);
      } else {
         int lineY=y+19;
         for(var line:font.split(Component.literal(DISCLOSURE),room)) {
            g.drawString(font,line,x,lineY,0xFFE6DFCA,false);
            lineY+=font.lineHeight+1;
         }
         FarmGui.text(g,font,"One-time code from your website",x,fieldY-12,room,-4916);
         String v=code.getValue().strip();
         String note=!feedback.isEmpty()?feedback:!BackendManager.isRemoteControlAllowed()?"Account access is unavailable.":
            v.isEmpty()?"Click Paste, or use Ctrl+V in the code field.":v.matches("[A-Za-z0-9_-]{32}")?"Code ready. Choose Start sharing when ready.":"Enter all 32 characters from the website.";
         int yy=noteY;
         for(var line:font.split(Component.literal(note),room)) { g.drawString(font,line,x,yy,0xFFF2D6A0,false); yy+=font.lineHeight+1; }
      }
      super.render(g,mx,my,delta);
   }

   @Override public void onClose() { if(minecraft!=null) minecraft.setScreen(parent); }
   @Override public void removed() {
      // Cancelling the consent screen during a pending start must not leave the feed on.
      if(RemoteGamePreview.isStarting()) RemoteGamePreview.stop();
      if(code!=null) code.setValue("");
      super.removed();
   }
   @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta) { }
   @Override public boolean isPauseScreen() { return false; }
}
