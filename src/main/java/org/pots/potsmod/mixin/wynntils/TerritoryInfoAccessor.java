package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.TerritoryInfo.GuildInfo;
import com.wynntils.models.territories.type.GuildResourceValues;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({TerritoryInfo.class})
public interface TerritoryInfoAccessor {
   @Accessor("guildInfo")
   void setGuildInfo(GuildInfo var1);

   @Accessor("treasury")
   void setTreasury(GuildResourceValues var1);

   @Accessor("defences")
   void setDefences(GuildResourceValues var1);
}
