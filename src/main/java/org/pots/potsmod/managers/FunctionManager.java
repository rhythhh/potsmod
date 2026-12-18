package org.pots.potsmod.managers;

import com.wynntils.core.WynntilsMod;
import com.wynntils.core.components.Managers;
import com.wynntils.core.consumers.functions.Function;
import com.wynntils.core.consumers.functions.arguments.Argument;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.functions.WarFunctions;

public class FunctionManager {
   public static void init() {
      try {
         registerAllFunctions();
      } catch (AssertionError var1) {
         PotsmodClient.LOGGER.error("Fix i18n for functions", var1);
         if (WynntilsMod.isDevelopmentEnvironment()) {
            System.exit(1);
         }
      }
   }

   private static void registerFunction(Function<?> function) {
      Managers.Function.getFunctions().add(function);
      String name = function.getTranslatedName();

      assert !name.startsWith("function.rmod.") : "Fix i18n name for " + name;

      String description = function.getDescription();

      assert !description.startsWith("function.rmod.") : "Fix i18n description for " + description;

      for (Argument<?> argument : function.getArgumentsBuilder().getArguments()) {
         String argument_description = function.getArgumentDescription(argument.getName());

         assert !argument_description.startsWith("function.rmod.") : "Fix i18n argument description for " + argument_description;
      }
   }

   private static void registerAllFunctions() {
      registerFunction(new WarFunctions.ResTickFunction());
      registerFunction(new WarFunctions.HqTimerFunction());
   }
}
