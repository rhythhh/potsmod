package org.pots.potsmod.mixin;

import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({ChatComponent.class})
public interface ChatComponentAccessor {
   @Accessor("allMessages")
   List<GuiMessage> rmod$allMessages();

   @Invoker("refreshTrimmedMessages")
   void rmod$refreshTrimmedMessages();
}
