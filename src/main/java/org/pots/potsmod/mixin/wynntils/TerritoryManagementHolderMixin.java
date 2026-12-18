package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.items.items.gui.TerritoryItem;
import com.wynntils.screens.territorymanagement.TerritoryManagementHolder;
import com.wynntils.utils.type.Pair;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.pots.potsmod.features.economysandbox.LiveTerritoryDataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {TerritoryManagementHolder.class},
   remap = false
)
public class TerritoryManagementHolderMixin {
   @Shadow
   private Int2ObjectSortedMap<Pair<ItemStack, TerritoryItem>> territories;

   @Inject(
      method = {"updateRenderedItems"},
      at = {@At("TAIL")}
   )
   private void onUpdateRenderedItems(CallbackInfo ci) {
      if (this.territories != null && !this.territories.isEmpty()) {
         List<TerritoryItem> list = new ArrayList<>();
         ObjectIterator var3 = this.territories.values().iterator();

         while (var3.hasNext()) {
            Pair<ItemStack, TerritoryItem> pair = (Pair<ItemStack, TerritoryItem>)var3.next();
            if (pair != null && pair.b() != null) {
               list.add((TerritoryItem)pair.b());
            }
         }

         LiveTerritoryDataManager.updateFromWynntils(list);
      }
   }
}
