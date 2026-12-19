package org.pots.potsmod;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public class PotsmodMixinPlugin implements IMixinConfigPlugin {
   public void onLoad(String mixinPackage) {
   }

   public String getRefMapperConfig() {
      return null;
   }

   public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
      if (!mixinClassName.endsWith(".wynnextras.BankOverlayMixin")) return true;
      if (!FabricLoader.getInstance().isModLoaded("wynnextras")) return false;
      try {
         // Inspect bytecode without loading the target, so unsupported optional versions
         // lose only the bank labels and never fail Potsmod's required mixin config.
         ClassNode target = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName, false);
         MappingResolver mappings = FabricLoader.getInstance().getMappingResolver();
         String graphics = mappings.mapClassName("intermediary", "net.minecraft.class_332").replace('.', '/');
         String stack = mappings.mapClassName("intermediary", "net.minecraft.class_1799").replace('.', '/');
         String args = "(L" + graphics + ";L" + stack + ";II";
         var overloads = target.methods.stream().filter(method -> method.name.equals("renderItemOverlays")).toList();
         return overloads.size() == 1 && overloads.stream().anyMatch(method ->
               (method.access & Opcodes.ACC_STATIC) != 0
                     && (method.desc.equals(args + ")V") || method.desc.equals(args + "Ljava/util/Optional;)V")));
      } catch (ClassNotFoundException | IOException | LinkageError | RuntimeException error) {
         return false;
      }
   }

   public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
   }

   public List<String> getMixins() {
      return null;
   }

   public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }

   public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }
}
