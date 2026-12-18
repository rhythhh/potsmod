package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.gui.screen.IgnoreManagerScreen;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.KeybindManager;
import org.pots.potsmod.managers.SchedulerManager;
import org.pots.potsmod.models.events.ChatMessageReceivedEvent;
import org.pots.potsmod.models.ignore.IgnoreAction;
import org.pots.potsmod.models.ignore.IgnorePlayerEntry;
import org.pots.potsmod.models.ignore.IgnorePlayerMode;
import org.pots.potsmod.models.ignore.QueuedIgnoreCommand;
import org.pots.potsmod.util.WynncraftAPI;

public class IgnoreFeature extends Feature {
   private static final int IGNORE_QUEUE_INTERVAL_TICKS = 10;
   private static final String IGNORE_PREFIX = "(\udaff\udffc\ue008\udaff\udfff\ue002\udaff\udffe|\udaff\udffc\ue001\udb00\udc06)";
   private static final String IGNORE_PLAYER = "([A-Za-z0-9]{3,16})";
   private static final Pattern IGNORED_PATTERN = Pattern.compile(
      "(\udaff\udffc\ue008\udaff\udfff\ue002\udaff\udffe|\udaff\udffc\ue001\udb00\udc06) ([A-Za-z0-9]{3,16}) has been added to your ignore list!"
   );
   private static final Pattern ALREADY_IGNORED_PATTERN = Pattern.compile(
      "(\udaff\udffc\ue008\udaff\udfff\ue002\udaff\udffe|\udaff\udffc\ue001\udb00\udc06) ([A-Za-z0-9]{3,16}) is already ignored!"
   );
   private static final Pattern UNIGNORED_PATTERN = Pattern.compile(
      "(\udaff\udffc\ue008\udaff\udfff\ue002\udaff\udffe|\udaff\udffc\ue001\udb00\udc06) ([A-Za-z0-9]{3,16}) has been removed from your ignore list!"
   );
   private final Set<String> ignoredPlayers = new HashSet<>();
   private final Set<String> chatDetectedPlayers = new HashSet<>();
   private final Deque<QueuedIgnoreCommand> queuedCommands = new ArrayDeque<>();
   private IgnoreAction nextFavouriteAction = IgnoreAction.IGNORE;
   private int revision;
   private List<String> players;
   private boolean guildLoaded = false;

   private static Optional<String> playerName(String message, Pattern pattern) {
      Matcher matcher = pattern.matcher(message);
      if (matcher.find() && matcher.groupCount() >= 2) {
         String playerName = matcher.group(2);
         return playerName != null && !playerName.isBlank() ? Optional.of(playerName) : Optional.empty();
      } else {
         return Optional.empty();
      }
   }

   public static void registerKeys() {
      KeybindManager.registerKeybinding("Open Ignore Manager", 92, () -> {
         IgnoreFeature f = FeatureManager.getIgnoreFeature();
         if (f != null) {
            f.runSafe("open_manager", f::openScreen);
         }
      });
      KeybindManager.registerKeybinding("Mass Ignore", 93, () -> {
         IgnoreFeature f = FeatureManager.getIgnoreFeature();
         if (f != null) {
            f.runSafe("toggle_favourite_ignores", f::toggleFavourites);
         }
      });
   }

   @Override
   public void init() {
      REventBus.subscribe(this);
      this.players = List.of();
      this.loadPersistedIgnoredPlayers();
      this.scheduleQueuedCommands();
   }

   private void loadGuildPlayersAsync() {
      String guildName = Models.Guild.getGuildName();
      if (guildName != null && !guildName.isBlank()) {
         WynncraftAPI.guildResponseAsync(guildName).whenComplete((response, throwable) -> {
            if (throwable != null) {
               PotsmodClient.LOGGER.warn("Failed to load guild players", throwable);
            } else {
               List<String> loadedPlayers = response == null ? List.of() : response.allUsernames();
               Minecraft.getInstance().execute(() -> {
                  this.players = loadedPlayers;
                  this.markChanged();
               });
            }
         });
      } else {
         PotsmodClient.LOGGER.info("No guild. Skipped loading ignorelist guild members.");
      }
   }

   public List<IgnorePlayerEntry> getVisiblePlayers(String searchQuery) {
      String query = this.normalise(searchQuery);
      return this.listedPlayers()
         .stream()
         .filter(entry -> query.isEmpty() || this.normalise(entry.playerName()).contains(query))
         .sorted(Comparator.comparingInt(this::rowRank).thenComparing(entry -> this.normalise(entry.playerName())))
         .toList();
   }

   public IgnorePlayerMode modeFor(String playerName) {
      if (this.isFavourite(playerName)) {
         return IgnorePlayerMode.FAVOURITE;
      } else {
         return this.isAvoided(playerName) ? IgnorePlayerMode.AVOID : IgnorePlayerMode.NONE;
      }
   }

   public boolean isFavourite(String playerName) {
      return this.containsName(PotsmodConfig.getData().getFavouritePlayers(), playerName);
   }

   public boolean isAvoided(String playerName) {
      return this.containsName(PotsmodConfig.getData().getAvoidedPlayers(), playerName);
   }

   public boolean canChangeMode(String playerName) {
      return !this.isChatDetected(playerName);
   }

   public void setMode(String playerName, IgnorePlayerMode mode) {
      if (this.canChangeMode(playerName)) {
         this.removeName(PotsmodConfig.getData().getFavouritePlayers(), playerName);
         this.removeName(PotsmodConfig.getData().getAvoidedPlayers(), playerName);
         if (mode == IgnorePlayerMode.FAVOURITE) {
            this.addName(PotsmodConfig.getData().getFavouritePlayers(), playerName);
         } else if (mode == IgnorePlayerMode.AVOID) {
            this.addName(PotsmodConfig.getData().getAvoidedPlayers(), playerName);
         }

         PotsmodConfig.save();
         this.markChanged();
      }
   }

   public void setFavourite(String playerName) {
      this.setMode(playerName, IgnorePlayerMode.FAVOURITE);
   }

   public void setAvoided(String playerName) {
      this.setMode(playerName, IgnorePlayerMode.AVOID);
   }

   public void clearMode(String playerName) {
      this.setMode(playerName, IgnorePlayerMode.NONE);
   }

   public void addChatDetectedPlayer(String playerName) {
      if (playerName != null && !playerName.isBlank()) {
         String trimmed = playerName.trim();
         boolean detectedChanged = this.addChatDetected(trimmed);
         boolean ignoredChanged = this.setIgnored(trimmed, true);
         if (detectedChanged || ignoredChanged) {
            this.persistIgnoredPlayers();
            this.markChanged();
         }
      }
   }

   public void clearChatDetectedPlayers() {
      if (!this.chatDetectedPlayers.isEmpty()) {
         this.chatDetectedPlayers.clear();
         this.markChanged();
      }
   }

   public boolean isIgnored(String playerName) {
      return this.ignoredPlayers.contains(this.normalise(playerName));
   }

   public boolean hasIgnoredPlayers() {
      return !this.ignoredPlayers.isEmpty();
   }

   public void markIgnored(String playerName) {
      this.setIgnoredState(playerName, true);
   }

   public void markUnignored(String playerName) {
      this.setIgnoredState(playerName, false);
   }

   public void setIgnoredState(String playerName, boolean ignored) {
      boolean ignoredChanged = this.setIgnored(playerName, ignored);
      boolean detectedChanged = !ignored && this.removeChatDetected(playerName);
      if (ignoredChanged || detectedChanged) {
         this.persistIgnoredPlayers();
         this.markChanged();
      }
   }

   public void toggleIgnored(String playerName) {
      String normalised = this.normalise(playerName);
      boolean ignored = this.ignoredPlayers.contains(normalised);
      this.queueAction(playerName, ignored ? IgnoreAction.UNIGNORE : IgnoreAction.IGNORE);
   }

   public void toggleFavourites() {
      if (PotsmodConfig.getData().isIgnoreBulkActions()) {
         IgnoreAction action = this.nextFavouriteAction;
         this.runFavouriteAction(action);
         this.setNextFavouriteAction(action.opposite());
      }
   }

   public void setNextFavouriteAction(IgnoreAction action) {
      if (action != null && this.nextFavouriteAction != action) {
         this.nextFavouriteAction = action;
         this.markChanged();
      }
   }

   public void runFavouriteAction(IgnoreAction action) {
      if (PotsmodConfig.getData().isIgnoreBulkActions()) {
         this.queue(this.cleanNames(PotsmodConfig.getData().getFavouritePlayers()), action);
      }
   }

   public void unignoreEveryone() {
      if (PotsmodConfig.getData().isIgnoreBulkActions()) {
         this.queue(this.ignoredNames(), IgnoreAction.UNIGNORE);
      }
   }

   @Subscribe
   public void onChatMessage(ChatMessageReceivedEvent event) {
      if (event.message() != null) {
         this.addPlayerFromChatMessage(event.message().getString());
      }
   }

   public void addPlayerFromChatMessage(String message) {
      if (PotsmodConfig.getData().isIgnoreChatTracking() && message != null && !message.isBlank()) {
         playerName(message, IGNORED_PATTERN).or(() -> playerName(message, ALREADY_IGNORED_PATTERN)).ifPresent(this::markIgnoredFromChat);
         playerName(message, UNIGNORED_PATTERN).ifPresent(this::markUnignored);
      }
   }

   private void markIgnoredFromChat(String playerName) {
      if (playerName != null && !playerName.isBlank()) {
         String trimmed = playerName.trim();
         boolean ignoredChanged = this.setIgnored(trimmed, true);
         boolean detectedChanged = false;
         if (!this.isKnownPlayer(trimmed)) {
            detectedChanged = this.addChatDetected(trimmed);
         }

         if (ignoredChanged || detectedChanged) {
            this.persistIgnoredPlayers();
            this.markChanged();
         }
      }
   }

   private List<IgnorePlayerEntry> listedPlayers() {
      Map<String, IgnorePlayerEntry> entries = new LinkedHashMap<>();
      this.addKnownPlayers(entries, this.getPlayers());
      this.addKnownPlayers(entries, PotsmodConfig.getData().getFavouritePlayers());
      this.addKnownPlayers(entries, PotsmodConfig.getData().getAvoidedPlayers());
      this.addPersistedIgnoredPlayers(entries);
      this.addChatPlayers(entries, this.chatDetectedPlayers);
      return new ArrayList<>(entries.values());
   }

   private void addKnownPlayers(Map<String, IgnorePlayerEntry> entries, List<String> names) {
      if (names != null) {
         for (String name : names) {
            if (name != null && !name.isBlank()) {
               String trimmed = name.trim();
               entries.putIfAbsent(this.normalise(trimmed), this.player(trimmed, this.canChangeMode(trimmed)));
            }
         }
      }
   }

   private void addChatPlayers(Map<String, IgnorePlayerEntry> entries, Set<String> names) {
      for (String name : names) {
         if (name != null && !name.isBlank()) {
            String trimmed = name.trim();
            entries.put(this.normalise(trimmed), this.player(trimmed, false));
         }
      }
   }

   private void addPersistedIgnoredPlayers(Map<String, IgnorePlayerEntry> entries) {
      for (String name : PotsmodConfig.getData().getIgnoredPlayers()) {
         if (name != null && !name.isBlank()) {
            String trimmed = name.trim();
            String normalised = this.normalise(trimmed);
            if (this.ignoredPlayers.contains(normalised)) {
               entries.putIfAbsent(normalised, this.player(trimmed, false));
            }
         }
      }
   }

   private IgnorePlayerEntry player(String playerName, boolean modeEditable) {
      return new IgnorePlayerEntry(playerName, this.modeFor(playerName), this.isIgnored(playerName), modeEditable);
   }

   private boolean addChatDetected(String playerName) {
      String trimmed = playerName.trim();
      boolean removed = this.chatDetectedPlayers.removeIf(name -> this.normalise(name).equals(this.normalise(trimmed)));
      boolean added = this.chatDetectedPlayers.add(trimmed);
      return removed || added;
   }

   private boolean removeChatDetected(String playerName) {
      String normalised = this.normalise(playerName);
      return this.chatDetectedPlayers.removeIf(name -> this.normalise(name).equals(normalised));
   }

   private int rowRank(IgnorePlayerEntry entry) {
      if (entry.mode() == IgnorePlayerMode.FAVOURITE) {
         return 0;
      } else if (entry.ignored() && entry.modeEditable()) {
         return 1;
      } else {
         return !entry.modeEditable() ? 2 : entry.mode().getSortOrder();
      }
   }

   private boolean isChatDetected(String playerName) {
      String normalised = this.normalise(playerName);
      return this.chatDetectedPlayers.stream().anyMatch(name -> this.normalise(name).equals(normalised));
   }

   private boolean isKnownPlayer(String playerName) {
      return this.containsName(this.getPlayers(), playerName)
         || this.containsName(PotsmodConfig.getData().getFavouritePlayers(), playerName)
         || this.containsName(PotsmodConfig.getData().getAvoidedPlayers(), playerName)
         || this.containsName(PotsmodConfig.getData().getIgnoredPlayers(), playerName)
         || this.isChatDetected(playerName);
   }

   private boolean setIgnored(String playerName, boolean ignored) {
      if (playerName != null && !playerName.isBlank()) {
         String normalised = this.normalise(playerName);
         return ignored ? this.ignoredPlayers.add(normalised) : this.ignoredPlayers.remove(normalised);
      } else {
         return false;
      }
   }

   private void scheduleQueuedCommands() {
      SchedulerManager.scheduleRepeating(this.safeRunnable("ignore_queue", this::runNextQueuedCommand), 10, 10, () -> false);
   }

   private void queueAction(String playerName, IgnoreAction action) {
      if (action != null && playerName != null && !playerName.isBlank()) {
         String trimmed = playerName.trim();
         this.queuedCommands.addLast(new QueuedIgnoreCommand(trimmed, action));
         boolean ignoredChanged = this.setIgnored(trimmed, action.isIgnoredState());
         boolean detectedChanged = !action.isIgnoredState() && this.removeChatDetected(trimmed);
         if (ignoredChanged || detectedChanged) {
            this.persistIgnoredPlayers();
            this.markChanged();
         }
      }
   }

   private void runNextQueuedCommand() {
      if (!this.isDisabled() && !this.queuedCommands.isEmpty()) {
         QueuedIgnoreCommand command = this.queuedCommands.removeFirst();
         this.sendIgnoreCommand(command.playerName(), command.action());
      }
   }

   private void markChanged() {
      this.revision++;
   }

   private void loadPersistedIgnoredPlayers() {
      List<String> current = PotsmodConfig.getData().getIgnoredPlayers();
      List<String> saved = this.sortedNames(this.cleanNames(PotsmodConfig.getData().getIgnoredPlayers()));
      this.ignoredPlayers.clear();

      for (String playerName : saved) {
         this.ignoredPlayers.add(this.normalise(playerName));
      }

      if (!current.equals(saved)) {
         this.replaceSavedIgnoredPlayers(saved);
         PotsmodConfig.save();
      }

      if (!saved.isEmpty()) {
         this.markChanged();
      }
   }

   private void persistIgnoredPlayers() {
      List<String> saved = this.sortedNames(this.ignoredNames());
      if (!PotsmodConfig.getData().getIgnoredPlayers().equals(saved)) {
         this.replaceSavedIgnoredPlayers(saved);
         PotsmodConfig.save();
      }
   }

   private void replaceSavedIgnoredPlayers(List<String> playerNames) {
      List<String> saved = PotsmodConfig.getData().getIgnoredPlayers();
      saved.clear();
      saved.addAll(playerNames);
   }

   private void addName(List<String> names, String playerName) {
      if (names != null && !this.containsName(names, playerName)) {
         names.add(playerName);
      }
   }

   private void removeName(List<String> names, String playerName) {
      if (names != null) {
         names.removeIf(name -> this.normalise(name).equals(this.normalise(playerName)));
      }
   }

   private List<String> cleanNames(List<String> names) {
      Map<String, String> uniqueNames = new LinkedHashMap<>();
      if (names != null) {
         for (String name : names) {
            if (name != null && !name.isBlank()) {
               String trimmed = name.trim();
               uniqueNames.putIfAbsent(this.normalise(trimmed), trimmed);
            }
         }
      }

      return new ArrayList<>(uniqueNames.values());
   }

   private List<String> sortedNames(List<String> names) {
      List<String> sorted = new ArrayList<>(names);
      sorted.sort(String.CASE_INSENSITIVE_ORDER);
      return sorted;
   }

   private List<String> ignoredNames() {
      Map<String, String> names = new LinkedHashMap<>();
      this.listedPlayers()
         .stream()
         .filter(IgnorePlayerEntry::ignored)
         .forEach(entry -> names.putIfAbsent(this.normalise(entry.playerName()), entry.playerName()));
      this.ignoredPlayers.forEach(name -> names.putIfAbsent(name, name));
      return new ArrayList<>(names.values());
   }

   private boolean containsName(List<String> names, String playerName) {
      if (names == null) {
         return false;
      } else {
         String normalised = this.normalise(playerName);
         return names.stream().anyMatch(name -> this.normalise(name).equals(normalised));
      }
   }

   public void openScreen() {
      if (!this.guildLoaded) {
         this.guildLoaded = true;
         this.loadGuildPlayersAsync();
      }

      Minecraft minecraft = Minecraft.getInstance();
      minecraft.setScreen(new IgnoreManagerScreen(minecraft.screen, this));
   }

   private void queue(List<String> playerNames, IgnoreAction action) {
      if (action != null) {
         for (String playerName : playerNames) {
            this.queueAction(playerName, action);
         }
      }
   }

   private void sendIgnoreCommand(String playerName, IgnoreAction action) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.getConnection() != null) {
         minecraft.getConnection().sendCommand("ignore " + action.getCommandAction() + " " + playerName);
      }
   }

   private String normalise(String playerName) {
      return playerName == null ? "" : playerName.trim().toLowerCase(Locale.ROOT);
   }

   @Generated
   public IgnoreAction getNextFavouriteAction() {
      return this.nextFavouriteAction;
   }

   @Generated
   public int getRevision() {
      return this.revision;
   }

   @Generated
   public List<String> getPlayers() {
      return this.players;
   }
}
