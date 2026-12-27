# Narrow allowlist: mod entrypoints, Mixins, registries, configuration models,
# territory algorithms, third-party resources and every unrelated class retain names.
# Direct callers are rewritten by ProGuard as part of the same input archive.
-optimizationpasses 2
-optimizations code/simplification/variable,code/simplification/arithmetic
-keepattributes *Annotation*,Signature,Exceptions,InnerClasses,EnclosingMethod,MethodParameters,Record,PermittedSubclasses,NestHost,NestMembers,LineNumberTable,SourceFile
-renamesourcefileattribute Potsmod

-keep class !org.pots.potsmod.managers.BackendManager*,!org.pots.potsmod.managers.BackendRetry*,!org.pots.potsmod.managers.DiscordInbox*,!org.pots.potsmod.managers.ChibiPeers*,!org.pots.potsmod.managers.GuildRankFeed*,!org.pots.potsmod.managers.RankManager*,!org.pots.potsmod.util.WebUtils*,!org.pots.potsmod.util.WynncraftAPI*,!org.pots.potsmod.util.SafeModUpdate*,!org.pots.potsmod.features.GuildWebhookFeature*,!org.pots.potsmod.features.WarLogWebhookFeature*,!org.pots.potsmod.features.TerritoryApiFeature*,!org.pots.potsmod.features.TerritoryPollPolicy*,!org.pots.potsmod.features.NewestWorldSwitchFeature*,!org.pots.potsmod.features.RadianceSyncFeature*,!org.pots.potsmod.features.radiance.CloudflareSync*,!org.pots.potsmod.features.radiance.RadianceWebSocketListener*,!org.pots.potsmod.features.radiance.WebSocketCloseHandler*,!org.pots.potsmod.features.economysandbox.EconomySandboxStorage*,!org.pots.potsmod.chat.ImagePreviewManager*,!org.pots.potsmod.chat.InlineChatImages*,!org.pots.potsmod.chat.GuildRelayParser*,!org.pots.potsmod.gui.screen.LinkedDiscordBadge*,** { *; }
-keep,allowobfuscation,allowoptimization class org.pots.potsmod.managers.BackendManager*,org.pots.potsmod.managers.BackendRetry*,org.pots.potsmod.managers.DiscordInbox*,org.pots.potsmod.managers.ChibiPeers*,org.pots.potsmod.managers.GuildRankFeed*,org.pots.potsmod.managers.RankManager*,org.pots.potsmod.util.WebUtils*,org.pots.potsmod.util.WynncraftAPI*,org.pots.potsmod.util.SafeModUpdate*,org.pots.potsmod.features.GuildWebhookFeature*,org.pots.potsmod.features.WarLogWebhookFeature*,org.pots.potsmod.features.TerritoryApiFeature*,org.pots.potsmod.features.TerritoryPollPolicy*,org.pots.potsmod.features.NewestWorldSwitchFeature*,org.pots.potsmod.features.RadianceSyncFeature*,org.pots.potsmod.features.radiance.CloudflareSync*,org.pots.potsmod.features.radiance.RadianceWebSocketListener*,org.pots.potsmod.features.radiance.WebSocketCloseHandler*,org.pots.potsmod.features.economysandbox.EconomySandboxStorage*,org.pots.potsmod.chat.ImagePreviewManager*,org.pots.potsmod.chat.InlineChatImages*,org.pots.potsmod.chat.GuildRelayParser*,org.pots.potsmod.gui.screen.LinkedDiscordBadge* { *; }
# All classes and fields remain retained. Only the allowlisted bytecode may
# be renamed or receive the two conservative optimizations above.

# Feature names are used for diagnostics; their methods can still be renamed.
-keepnames class * extends org.pots.potsmod.features.Feature
# Event handlers are discovered through reflection. Keep their entry signatures.
-keepclassmembers class * {
    @org.pots.potsmod.eventbus.Subscribe <methods>;
}
# Keep record and enum member contracts and reflection-facing JSON models stable.
-keepclassmembers class * extends java.lang.Record { *; }
-keepclassmembers enum * { *; }
-keep class org.pots.potsmod.models.** { *; }
-keep class org.pots.potsmod.config.** { *; }
-keep class org.pots.potsmod.mixin.** { *; }
-keep class org.pots.potsmod.PotsmodClient { *; }
-keep class org.pots.potsmod.PotsmodModMenu { *; }
-keep class org.pots.potsmod.PotsmodMixinPlugin { *; }
