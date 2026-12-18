package org.pots.potsmod.functions;

import com.wynntils.core.consumers.functions.Function;
import java.util.Locale;
import net.minecraft.client.resources.language.I18n;

public abstract class RFunction<T> extends Function<T> {
   public String getTranslation(String keySuffix, Object... parameters) {
      return I18n.get(this.getTypeName().toLowerCase(Locale.ROOT) + ".rmod." + this.getTranslationKeyName() + "." + keySuffix, parameters);
   }
}
