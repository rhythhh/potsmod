package org.pots.potsmod.models.bind;

import java.util.UUID;
import lombok.Generated;

public class CustomBindEntry {
   private String id;
   private String name;
   private String command;
   private String key;

   public static CustomBindEntry createDefault(int index) {
      return new CustomBindEntry(UUID.randomUUID().toString(), "Custom Bind " + index, "guild attack", "");
   }

   @Generated
   public String getId() {
      return this.id;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getCommand() {
      return this.command;
   }

   @Generated
   public String getKey() {
      return this.key;
   }

   @Generated
   public void setId(String id) {
      this.id = id;
   }

   @Generated
   public void setName(String name) {
      this.name = name;
   }

   @Generated
   public void setCommand(String command) {
      this.command = command;
   }

   @Generated
   public void setKey(String key) {
      this.key = key;
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof CustomBindEntry other)) {
         return false;
      } else if (!other.canEqual(this)) {
         return false;
      } else {
         Object this$id = this.getId();
         Object other$id = other.getId();
         if (this$id == null ? other$id == null : this$id.equals(other$id)) {
            Object this$name = this.getName();
            Object other$name = other.getName();
            if (this$name == null ? other$name == null : this$name.equals(other$name)) {
               Object this$command = this.getCommand();
               Object other$command = other.getCommand();
               if (this$command == null ? other$command == null : this$command.equals(other$command)) {
                  Object this$key = this.getKey();
                  Object other$key = other.getKey();
                  return this$key == null ? other$key == null : this$key.equals(other$key);
               } else {
                  return false;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof CustomBindEntry;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      Object $id = this.getId();
      result = result * 59 + ($id == null ? 43 : $id.hashCode());
      Object $name = this.getName();
      result = result * 59 + ($name == null ? 43 : $name.hashCode());
      Object $command = this.getCommand();
      result = result * 59 + ($command == null ? 43 : $command.hashCode());
      Object $key = this.getKey();
      return result * 59 + ($key == null ? 43 : $key.hashCode());
   }

   @Generated
   @Override
   public String toString() {
      return "CustomBindEntry(id=" + this.getId() + ", name=" + this.getName() + ", command=" + this.getCommand() + ", key=" + this.getKey() + ")";
   }

   @Generated
   public CustomBindEntry() {
   }

   @Generated
   public CustomBindEntry(String id, String name, String command, String key) {
      this.id = id;
      this.name = name;
      this.command = command;
      this.key = key;
   }
}
