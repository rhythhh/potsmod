package org.pots.potsmod.config.setting;

import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Generated;

public abstract class ConfigSetting<T> {
   private final String id;
   private final String title;
   private final String description;
   private final SettingKind kind;
   private final Supplier<T> getter;
   private final Consumer<T> setter;

   public T get() {
      return this.getter.get();
   }

   public void set(T value) {
      this.setter.accept(value);
   }

   public abstract String format();

   public abstract boolean tryParseAndSet(String var1);

   public boolean isBoolean() {
      return this.kind == SettingKind.BOOLEAN;
   }

   @Generated
   public String getId() {
      return this.id;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public SettingKind getKind() {
      return this.kind;
   }

   @Generated
   public Supplier<T> getGetter() {
      return this.getter;
   }

   @Generated
   public Consumer<T> getSetter() {
      return this.setter;
   }

   @Generated
   protected ConfigSetting(String id, String title, String description, SettingKind kind, Supplier<T> getter, Consumer<T> setter) {
      this.id = id;
      this.title = title;
      this.description = description;
      this.kind = kind;
      this.getter = getter;
      this.setter = setter;
   }
}
