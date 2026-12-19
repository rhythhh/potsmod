# Potsmod 0.20.5

A client-side Wynncraft utility mod by **rhythhh** (PotatoSigmas), built on
Nia Mod by Nerfuria. See the notices under `src/main/resources/META-INF/`
for third-party credits and licenses. Potsmod is licensed under LGPL-3.0-only.

## Runtime
Use Minecraft 1.21.11, Java 21, Fabric Loader, Fabric API, and Wynntils.
Version requirements are declared in `src/main/resources/fabric.mod.json`.
Replace an older Potsmod JAR rather than installing both. Keep your configs.

## Build
With Java 21 and the Gradle dependencies available, run `./gradlew remapJar`.
The installable JAR is written to `build/libs/` (not the development JAR).

## Fieldwork.24 relay
Verified guild chat uses the raw server packet's sender metadata. Messages
without player evidence, NPC/system dialogue, private/encrypted content, and
render-only chat are not forwarded by this client. The Discord Bridge settings
card was removed. Account/guild access and earlier outbound privacy opt-outs
remain enforced. Guild bank and economy reports use only the authenticated
backend, not a local fallback webhook.

The backend must accept the player-v2 relay protocol for this build to forward
Minecraft guild chat. A backend rollout may keep v1 observers temporarily for
compatibility; the strict backend must wait for at least one v2 observer online.

## 0.20.5 release fixes
- Practice Eco share codes keep outgoing tributes negative and preserve amounts
  above 65,535. New share codes are copied locally, with no external upload.
  Existing local and hosted codes remain importable.
- War tower effective health now works for territory names containing apostrophes
  or hyphens, including Bandit's Toll.
