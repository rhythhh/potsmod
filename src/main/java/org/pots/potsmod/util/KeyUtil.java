package org.pots.potsmod.util;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.lang.reflect.Field;
import java.util.Locale;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.pots.potsmod.config.setting.KeybindSetting;

public final class KeyUtil {
   public static final String UNBOUND = "";

   public static Key parse(String raw) {
      if (raw == null) {
         return InputConstants.UNKNOWN;
      } else {
         String s = raw.trim();
         if (!s.isEmpty() && !s.equalsIgnoreCase("none") && !s.equalsIgnoreCase("unbound")) {
            try {
               Key direct = InputConstants.getKey(s);
               if (direct != null && direct != InputConstants.UNKNOWN) {
                  return direct;
               }
            } catch (Exception var11) {
            }

            String lower = s.toLowerCase(Locale.ROOT);

            try {
               Key prefixed = InputConstants.getKey("key.keyboard." + lower);
               if (prefixed != null && prefixed != InputConstants.UNKNOWN) {
                  return prefixed;
               }
            } catch (Exception var10) {
            }

            try {
               Key mouse = InputConstants.getKey("key.mouse." + lower);
               if (mouse != null && mouse != InputConstants.UNKNOWN) {
                  return mouse;
               }
            } catch (Exception var9) {
            }

            try {
               int code = Integer.parseInt(s);
               if (code >= 0) {
                  return Type.KEYSYM.getOrCreate(code);
               }
            } catch (NumberFormatException var8) {
            }

            if (s.length() != 1) {
               String upper = s.toUpperCase(Locale.ROOT);
               String glfwFieldName = upper.startsWith("GLFW_KEY_") ? upper : "GLFW_KEY_" + upper;

               try {
                  Field field = GLFW.class.getField(glfwFieldName);
                  int code = field.getInt(null);
                  return Type.KEYSYM.getOrCreate(code);
               } catch (Exception var7) {
                  return InputConstants.UNKNOWN;
               }
            } else {
               char c = s.charAt(0);

               return switch (c) {
                  case '\'' -> Type.KEYSYM.getOrCreate(39);
                  case ',' -> Type.KEYSYM.getOrCreate(44);
                  case '-' -> Type.KEYSYM.getOrCreate(45);
                  case '.' -> Type.KEYSYM.getOrCreate(46);
                  case '/' -> Type.KEYSYM.getOrCreate(47);
                  case ';' -> Type.KEYSYM.getOrCreate(59);
                  case '=' -> Type.KEYSYM.getOrCreate(61);
                  case '[' -> Type.KEYSYM.getOrCreate(91);
                  case '\\' -> Type.KEYSYM.getOrCreate(92);
                  case ']' -> Type.KEYSYM.getOrCreate(93);
                  case '`' -> Type.KEYSYM.getOrCreate(96);
                  default -> c >= 'a' && c <= 'z'
                  ? Type.KEYSYM.getOrCreate(65 + (c - 'a'))
                  : (
                     c >= 'A' && c <= 'Z'
                        ? Type.KEYSYM.getOrCreate(65 + (c - 'A'))
                        : (c >= '0' && c <= '9' ? Type.KEYSYM.getOrCreate(48 + (c - '0')) : InputConstants.UNKNOWN)
                  );
               };
            }
         } else {
            return InputConstants.UNKNOWN;
         }
      }
   }

   public static String normalizeKey(String raw, String defaultKeyName) {
      if (raw != null && !raw.trim().isEmpty() && !raw.equalsIgnoreCase("none") && !raw.equalsIgnoreCase("unbound")) {
         Key key = parse(raw);
         if (key != null && key != InputConstants.UNKNOWN) {
            return key.getName();
         } else {
            if (defaultKeyName != null && !defaultKeyName.isEmpty()) {
               Key def = parse(defaultKeyName);
               if (def != null && def != InputConstants.UNKNOWN) {
                  return def.getName();
               }
            }

            return "";
         }
      } else {
         return "";
      }
   }

   public static String getDisplayName(String keyName) {
      Key key = parse(keyName);
      if (key != null && key != InputConstants.UNKNOWN) {
         try {
            return key.getDisplayName().getString();
         } catch (Exception var3) {
            return key.getName();
         }
      } else {
         return "Unbound";
      }
   }

   public static boolean matches(KeybindSetting setting, KeyEvent event) {
      return setting == null ? false : matches(setting.get(), event);
   }

   public static boolean matches(String keyName, KeyEvent event) {
      if (event == null) {
         return false;
      } else {
         Key bound = parse(keyName);
         if (bound != null && bound != InputConstants.UNKNOWN) {
            Key eventKey = InputConstants.getKey(event);
            return bound.equals(eventKey) || bound.getType() == Type.KEYSYM && bound.getValue() == event.key();
         } else {
            return false;
         }
      }
   }

   public static boolean matchesMouse(String keyName, int button) {
      Key bound = parse(keyName);
      return bound != null && bound != InputConstants.UNKNOWN ? bound.getType() == Type.MOUSE && bound.getValue() == button : false;
   }

   public static boolean isDown(KeybindSetting setting) {
      return setting == null ? false : isDown(setting.get());
   }

   public static boolean isDown(String rawKey) {
      Key key = parse(rawKey);
      if (key != null && key != InputConstants.UNKNOWN) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getWindow() != null) {
            long window = mc.getWindow().handle();
            if (window == 0L) {
               return false;
            } else if (key.getType() == Type.MOUSE) {
               return GLFW.glfwGetMouseButton(window, key.getValue()) == 1;
            } else {
               if (key.getType() == Type.KEYSYM) {
                  int keyCode = key.getValue();
                  if (keyCode >= 0) {
                     return GLFW.glfwGetKey(window, keyCode) == 1;
                  }
               }

               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @Generated
   private KeyUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
