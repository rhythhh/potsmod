package org.pots.potsmod.features;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.ModifyChat;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.HoverEvent.ShowText;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.models.events.ChatModifyEvent;
import org.pots.potsmod.models.events.CommandSentEvent;

public class ChatEncryptionFeature extends Feature {
   private static final int AAD_VALUE = 67;
   private static final int GCM_TAG_LENGTH = 128;
   private static final int GCM_NONCE_LENGTH = 12;
   private static final int GCM_TAG_LENGTH_BYTES = 16;
   private static final String CIPHER_ALGO = "AES/GCM/NoPadding";
   private static final String KEY_ALGO = "AES";
   private static final String KEY_DERIVATION_ALGO = "PBKDF2WithHmacSHA256";
   private static final String MSG_START = "£\udb8d\ude37-";
   private static final String MSG_END = "-\udb8d\ude37$";
   private static final SecureRandom SECURE_RANDOM = new SecureRandom();

   public static boolean isEncryptedMessage(String text) {
      if (text == null) {
         return false;
      } else {
         int start = text.indexOf("£\udb8d\ude37-");
         if (start != -1 && text.indexOf("-\udb8d\ude37$", start + "£\udb8d\ude37-".length()) != -1) {
            return true;
         } else {
            int pound = text.indexOf("£-");
            return pound != -1 && text.indexOf("-$", pound + 2) != -1 ? true : text.contains("£") && text.contains("$") && text.contains("- -");
         }
      }
   }

   private static String encode(byte[] bytes) {
      StringBuilder builder = new StringBuilder(bytes.length / 2 + bytes.length % 2);

      for (int i = 0; i < bytes.length - 1; i += 2) {
         int b1 = bytes[i] & 255;
         int b2 = bytes[i + 1] & 255;
         int codePoint = b1 == 255 && b2 >= 254 ? 1048576 + (b2 - 254) : 983040 + (b1 << 8 | b2);
         builder.appendCodePoint(codePoint);
      }

      if (bytes.length % 2 == 1) {
         builder.appendCodePoint(1048576 + ((bytes[bytes.length - 1] & 255) << 8) + 238);
      }

      return builder.toString();
   }

   private static byte[] decode(String string) {
      List<Byte> byteList = new ArrayList<>();

      for (int cp : string.codePoints().toArray()) {
         if (cp >= 1048576) {
            if ((cp & 0xFF) == 238) {
               byteList.add((byte)(cp - 1048576 >> 8));
            } else {
               byteList.add((byte)-1);
               byteList.add((byte)(cp - 1048576 + 2));
            }
         } else {
            int val = cp - 983040;
            byteList.add((byte)(val >> 8));
            byteList.add((byte)(val & 0xFF));
         }
      }

      byte[] result = new byte[byteList.size()];

      for (int i = 0; i < byteList.size(); i++) {
         result[i] = byteList.get(i);
      }

      return result;
   }

   @Override
   public void init() {
      ClientSendMessageEvents.MODIFY_CHAT.register((ModifyChat)message -> this.callSafe("processMessage", () -> this.processMessage(message), message));
      REventBus.subscribe(this);
   }

   private byte[] encryptionKey() {
      try {
         String password = PotsmodConfig.getData().getEncryptionKey();
         byte[] salt = new byte[16];
         KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 100000, 256);
         return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      } catch (GeneralSecurityException var4) {
         throw new RuntimeException(var4);
      }
   }

   private GCMParameterSpec gcmSpec(byte[] iv) {
      if (iv.length != 12) {
         throw new IllegalArgumentException("Invalid GCM nonce length");
      } else {
         return new GCMParameterSpec(128, iv);
      }
   }

   private Cipher initCipher(int mode, byte[] iv) {
      try {
         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(mode, new SecretKeySpec(this.encryptionKey(), "AES"), this.gcmSpec(iv));
         cipher.updateAAD(ByteBuffer.allocate(4).putInt(67).array());
         return cipher;
      } catch (GeneralSecurityException var4) {
         throw new RuntimeException(var4);
      }
   }

   private String encryptMessage(String message) {
      try {
         byte[] iv = new byte[12];
         SECURE_RANDOM.nextBytes(iv);
         byte[] encrypted = this.initCipher(1, iv).doFinal(message.trim().getBytes(StandardCharsets.UTF_8));
         return "£\udb8d\ude37-" + encode(iv) + encode(encrypted) + "-\udb8d\ude37$";
      } catch (GeneralSecurityException var4) {
         throw new RuntimeException(var4);
      }
   }

   private String decrypt(String message) throws AEADBadTagException {
      try {
         byte[] bytes = decode(message);
         if (bytes.length < 28) {
            return message;
         } else {
            byte[] iv = Arrays.copyOfRange(bytes, 0, 12);
            byte[] decrypted = this.initCipher(2, iv).doFinal(bytes, 12, bytes.length - 12);
            return new String(decrypted, StandardCharsets.UTF_8);
         }
      } catch (AEADBadTagException var5) {
         throw var5;
      } catch (GeneralSecurityException var6) {
         throw new RuntimeException(var6);
      }
   }

   public String processMessage(String message) {
      String prefix = PotsmodConfig.getData().getEncryptionPrefix();
      int idx = message.indexOf(prefix);
      return idx == -1 ? message : message.substring(0, idx) + this.encryptMessage(message.substring(idx + prefix.length()));
   }

   @Subscribe
   public void commandSentEvent(CommandSentEvent event) {
      event.setCommand(this.processMessage(event.command()));
   }

   public String decodeMessage(String message) {
      int start = message.indexOf("£\udb8d\ude37-");
      int end = message.indexOf("-\udb8d\ude37$");
      if (start != -1 && end != -1) {
         try {
            return this.decrypt(message.substring(start + "£\udb8d\ude37-".length(), end));
         } catch (AEADBadTagException var5) {
            return message;
         }
      } else {
         return message;
      }
   }

   @Subscribe
   public void modifyChat(ChatModifyEvent event) {
      Component text = event.getMessage();
      MutableComponent copy = Component.empty();
      text.visit((style, string) -> {
         String decoded = this.decodeMessage(string);
         if (!decoded.equals(string)) {
            copy.append(Component.literal(string.substring(0, string.indexOf("£\udb8d\ude37-"))).withStyle(style));
            style = style.withHoverEvent(new ShowText(Component.nullToEmpty("This message was encoded with potsmod"))).withUnderlined(true);
         }

         copy.append(Component.literal(decoded).withStyle(style));
         return Optional.empty();
      }, Style.EMPTY);
      event.setMessage(copy);
   }
}
