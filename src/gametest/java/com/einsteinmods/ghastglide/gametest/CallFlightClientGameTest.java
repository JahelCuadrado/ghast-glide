package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.anchor.GhastAttachments;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.client.ClientGlideState;
import com.einsteinmods.ghastglide.client.GhastGlideClient;
import com.einsteinmods.ghastglide.client.config.GlideSettingsScreen;
import com.einsteinmods.ghastglide.core.CallCruise;
import com.einsteinmods.ghastglide.core.FlightPreset;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Instrument;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.Instruments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The new call flight and options in a real singleplayer world, with real keys: the settings
 * sections (screenshots in English, German and narrow), a far caller hearing the ghast and a near
 * one not hearing it twice, a call climbing to cruise height, the goat horn replacing the call key,
 * and the top speed a real pilot reaches with each Speed effect (the flight runs on the controlling
 * client, so only here do synced effects, cached speeds and input meet).
 */
public final class CallFlightClientGameTest implements FabricClientGameTest {
  private static final float FACING_EAST_YAW = -90.0F;
  private static final float LOOK_UP_PITCH = -20.0F;
  private static final int SCENARIO_SPACING = 80;
  private static final int NEAR_GHAST_OFFSET = 20;
  private static final int FAR_GHAST_OFFSET = 70;
  private static final int CRUISE_GHAST_OFFSET = 90;
  private static final int CRUISE_WATCH_TICKS = 200;
  private static final int CALL_TICKS = 900;
  private static final int MESSAGE_TICKS = 5;
  private static final int SETTLE_TICKS = 10;
  private static final int SCROLL_TO_LEAVING_GROUP = -16;
  private static final int NARROW_WINDOW_WIDTH = 640;
  private static final int NARROW_WINDOW_HEIGHT = 480;
  private static final double MIN_CRUISE_HEIGHT = CallCruise.HEIGHT_ABOVE_GROUND - 3.0;

  // A sound "at the caller" is played on their position, not on the far ghast's.
  private static final double AT_CALLER_DISTANCE = 2.0;

  // Top speed: fly level for this long, then measure over the second span. Vanilla reaches 90% in
  // 1.2 s, Fast in 1.5 s, Creative in 1.2 s.
  private static final int ACCELERATION_TICKS = 70;
  private static final int MEASURE_TICKS = 20;
  private static final int FLIGHT_HEIGHT = 40;
  private static final double VANILLA_BLOCKS_PER_SECOND = 3.29;
  private static final double FAST_BLOCKS_PER_SECOND = 8.0;
  private static final double CREATIVE_BLOCKS_PER_SECOND = 10.11;
  private static final double SPEED_TOLERANCE = 0.1;
  private static final int EFFECT_TICKS = 600;
  private static final int SPEED_I = 0;
  private static final int SPEED_II = 1;
  private static final int TICKS_PER_SECOND = 20;

  private static final String LONG_LANGUAGE = "de_de";
  private static final String DEFAULT_LANGUAGE = "en_us";

  private static final List<String> overlayKeys = new ArrayList<>();
  private static final List<HeardSound> heard = new ArrayList<>();

  @Override
  public void runTest(ClientGameTestContext context) {
    ClientReceiveMessageEvents.GAME.register(CallFlightClientGameTest::recordOverlay);
    context.runOnClient(mc -> mc.getSoundManager().addListener(new GhastSoundRecorder()));
    ClientGlideState state = GhastGlideClient.state();
    GlideSettings original = context.computeOnClient(mc -> state.requested());
    try {
      captureSettingsSections(context, state);
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
        TestServerConnection connection = world.getConnection();
        connection.waitForChunksRender();
        BlockPos base =
            world
                .getServer()
                .computeOnServer(server -> connection.getServerPlayer().blockPosition());
        world
            .getServer()
            .runOnServer(server -> connection.getServerPlayer().setGameMode(GameType.SURVIVAL));
        Scenarios scenarios = new Scenarios(context, world, connection, state, original, base);
        scenarios.soundForFarCallerOnly();
        scenarios.cruise();
        scenarios.horn();
        scenarios.potionSpeeds();
        scenarios.beaconWithoutPotions();
      }
    } finally {
      context.runOnClient(mc -> state.update(original));
    }
  }

  private static void captureSettingsSections(
      ClientGameTestContext context, ClientGlideState state) {
    context.runOnClient(
        mc ->
            mc.gui.setScreen(new GlideSettingsScreen(null, state, GhastGlideClient.keyMappings())));
    context.waitForScreen(GlideSettingsScreen.class);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-sections-top-en");
    int width = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
    int height = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());
    context.getInput().setCursorPos(width / 4.0, height / 2.0);
    context.getInput().scroll(SCROLL_TO_LEAVING_GROUP);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-sections-middle-en");
    switchLanguage(context, LONG_LANGUAGE);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-sections-middle-de");
    context.getInput().resizeWindow(NARROW_WINDOW_WIDTH, NARROW_WINDOW_HEIGHT);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-sections-narrow-de");
    context.getInput().resizeWindow(width, height);
    switchLanguage(context, DEFAULT_LANGUAGE);
    context.runOnClient(mc -> mc.gui.setScreen(null));
  }

  private static void switchLanguage(ClientGameTestContext context, String language) {
    context.runOnClient(
        mc -> {
          mc.options.languageCode = language;
          mc.getLanguageManager().setSelected(language);
          mc.reloadResourcePacks();
        });
    context.waitFor(mc -> mc.gui.overlay() == null);
  }

  private static void recordOverlay(Component message, boolean overlay) {
    if (overlay && message.getContents() instanceof TranslatableContents translatable) {
      overlayKeys.add(translatable.getKey());
    }
  }

  private record HeardSound(double x, double y, double z) {
    private double distanceTo(double otherX, double otherY, double otherZ) {
      return Math.sqrt(
          (x - otherX) * (x - otherX) + (y - otherY) * (y - otherY) + (z - otherZ) * (z - otherZ));
    }
  }

  /** Every Happy Ghast ambient sound the client starts, wherever it comes from. */
  private static final class GhastSoundRecorder implements SoundEventListener {
    @Override
    public void onPlaySound(
        SoundInstance sound,
        WeighedSoundEvents soundEvent,
        float range,
        boolean soundEngineLoaded) {
      if (sound.getIdentifier().equals(SoundEvents.HAPPY_GHAST_AMBIENT.location())) {
        heard.add(new HeardSound(sound.getX(), sound.getY(), sound.getZ()));
      }
    }
  }

  /** Each scenario in its own area east of a caller standing at {@code base}. */
  private static final class Scenarios {
    private final ClientGameTestContext context;
    private final TestServerContext server;
    private final TestServerConnection connection;
    private final ClientGlideState state;
    private final GlideSettings original;
    private final BlockPos base;
    private int area;

    private Scenarios(
        ClientGameTestContext context,
        TestSingleplayerContext world,
        TestServerConnection connection,
        ClientGlideState state,
        GlideSettings original,
        BlockPos base) {
      this.context = context;
      this.server = world.getServer();
      this.connection = connection;
      this.state = state;
      this.original = original;
      this.base = base;
    }

    void soundForFarCallerOnly() {
      BlockPos caller = nextArea();
      parkGhast(caller, FAR_GHAST_OFFSET);
      pressCall();
      expectLast(GhastCalls.STARTED_MESSAGE);
      if (heardAtCaller(caller) != 1) {
        throw new AssertionError("far caller must hear the ghast once, heard " + heard);
      }

      caller = nextArea();
      parkGhast(caller, NEAR_GHAST_OFFSET);
      pressCall();
      expectLast(GhastCalls.STARTED_MESSAGE);
      if (heardAtCaller(caller) != 0) {
        throw new AssertionError("near caller must only hear the ghast itself, heard " + heard);
      }
    }

    void cruise() {
      BlockPos caller = nextArea();
      forceLoad(caller, CRUISE_GHAST_OFFSET);
      UUID ghast = parkGhast(caller, CRUISE_GHAST_OFFSET);
      context.getInput().lookAt(FACING_EAST_YAW, LOOK_UP_PITCH);
      pressCall();
      double peak = 0.0;
      boolean captured = false;
      for (int tick = 0; tick < CRUISE_WATCH_TICKS; tick++) {
        context.waitTick();
        double above = server.computeOnServer(s -> heightAboveGround(ghast));
        peak = Math.max(peak, above);
        if (!captured && above >= MIN_CRUISE_HEIGHT) {
          context.takeScreenshot("call-in-flight-at-cruise-height");
          captured = true;
        }
      }
      if (peak < MIN_CRUISE_HEIGHT) {
        throw new AssertionError("called ghast only rose " + peak + " above the ground");
      }
      waitForCallEnd(ghast);
      context.takeScreenshot("call-landed-beside-caller");
      expectLast(GhastCalls.ARRIVED_MESSAGE);
    }

    void horn() {
      setSettings(original.withCallWithHorn(true));
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      pressCall();
      if (isCalling(ghast) || !overlayKeys.isEmpty()) {
        throw new AssertionError("the call key must do nothing with the horn option on");
      }
      server.runOnServer(s -> giveHorn(connection.getServerPlayer()));
      context.waitTicks(MESSAGE_TICKS);
      context.getInput().pressKey(options -> options.keyUse);
      context.waitTicks(MESSAGE_TICKS);
      connection.waitForClientboundPackets();
      context.takeScreenshot("horn-call-on-its-way");
      if (!isCalling(ghast)) {
        throw new AssertionError("the goat horn must call");
      }
      expectLast(GhastCalls.STARTED_MESSAGE);
      boolean coolingDown =
          server.computeOnServer(
              s -> {
                ServerPlayer player = connection.getServerPlayer();
                return player
                    .getCooldowns()
                    .isOnCooldown(player.getItemInHand(InteractionHand.MAIN_HAND));
              });
      if (!coolingDown) {
        throw new AssertionError("the horn must keep its cooldown");
      }
      waitForCallEnd(ghast);
      server.runOnServer(
          s ->
              connection
                  .getServerPlayer()
                  .setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
      setSettings(original);
    }

    void potionSpeeds() {
      GlideSettings potions = original.withSpeedFromPotions(true).withBeaconCountsForSpeed(true);
      setSettings(potions);
      expectTopSpeed(mount(), VANILLA_BLOCKS_PER_SECOND);

      UUID speedOne = mount();
      server.runOnServer(s -> addSpeedToGhast(speedOne, SPEED_I));
      expectTopSpeed(speedOne, FAST_BLOCKS_PER_SECOND);

      UUID speedTwo = mount();
      server.runOnServer(s -> addSpeedToGhast(speedTwo, SPEED_II));
      expectTopSpeed(speedTwo, CREATIVE_BLOCKS_PER_SECOND);

      // A ghast splashed before it is mounted: the effect must reach the new rider's client.
      UUID splashedFirst = spawnGhastForRide();
      server.runOnServer(s -> addSpeedToGhast(splashedFirst, SPEED_I));
      ride(splashedFirst);
      expectTopSpeed(splashedFirst, FAST_BLOCKS_PER_SECOND);

      // Beacon effect on the rider.
      UUID withBeacon = mount();
      server.runOnServer(
          s ->
              connection
                  .getServerPlayer()
                  .addEffect(
                      new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_I, true, true)));
      expectTopSpeed(withBeacon, FAST_BLOCKS_PER_SECOND);
      setSettings(potions.withBeaconCountsForSpeed(false));
      expectTopSpeed(mount(), VANILLA_BLOCKS_PER_SECOND);
      server.runOnServer(s -> connection.getServerPlayer().removeEffect(MobEffects.SPEED));
      setSettings(original);
    }

    /**
     * "Beacon too" alone: a beacon's Speed II raises the Vanilla preset to Creative, while Speed on
     * the ghast changes nothing (it goes through {@code GlideRules.flightSettings}).
     */
    void beaconWithoutPotions() {
      setSettings(
          FlightPreset.VANILLA
              .applyTo(original)
              .withSpeedFromPotions(false)
              .withBeaconCountsForSpeed(true));
      expectTopSpeed(mount(), VANILLA_BLOCKS_PER_SECOND);

      // Without "Speed from potions" a Speed effect on the ghast itself is ignored.
      UUID splashed = mount();
      server.runOnServer(s -> addSpeedToGhast(splashed, SPEED_II));
      expectTopSpeed(splashed, VANILLA_BLOCKS_PER_SECOND);

      UUID withBeacon = mount();
      server.runOnServer(
          s ->
              connection
                  .getServerPlayer()
                  .addEffect(
                      new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_II, true, true)));
      expectTopSpeed(withBeacon, CREATIVE_BLOCKS_PER_SECOND);
      server.runOnServer(s -> connection.getServerPlayer().removeEffect(MobEffects.SPEED));
      setSettings(original);
    }

    private UUID mount() {
      UUID ghast = spawnGhastForRide();
      ride(ghast);
      return ghast;
    }

    private void ride(UUID ghast) {
      server.runOnServer(
          s -> {
            if (!connection
                .getServerPlayer()
                .startRiding(ghastIn(connection.getServerLevel(), ghast), true, true)) {
              throw new AssertionError("player must ride the ghast");
            }
          });
      context.waitTicks(SETTLE_TICKS);
      connection.waitForClientboundPackets();
    }

    /** A harnessed ghast high above the next area, clear of the ground, and the player on top. */
    private UUID spawnGhastForRide() {
      BlockPos spot = nextArea().above(FLIGHT_HEIGHT);
      UUID ghast =
          server.computeOnServer(
              s -> {
                HappyGhast spawned = spawnHarnessed(spot.getX(), spot.getY(), spot.getZ());
                return spawned.getUUID();
              });
      context.waitTicks(SETTLE_TICKS);
      return ghast;
    }

    private void addSpeedToGhast(UUID ghast, int amplifier) {
      ghastIn(connection.getServerLevel(), ghast)
          .addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, amplifier));
    }

    /** Holds W as the pilot, on the client that flies the ghast, then measures its speed. */
    private void expectTopSpeed(UUID ghast, double blocksPerSecond) {
      connection.waitForClientboundPackets();
      context.getInput().lookAt(FACING_EAST_YAW, 0.0F);
      context.getInput().holdKey(InputConstants.KEY_W);
      context.waitTicks(ACCELERATION_TICKS);
      double from = context.computeOnClient(mc -> mc.player.getVehicle().getX());
      context.waitTicks(MEASURE_TICKS);
      double to = context.computeOnClient(mc -> mc.player.getVehicle().getX());
      context.getInput().releaseKey(InputConstants.KEY_W);
      double measured = (to - from) * TICKS_PER_SECOND / MEASURE_TICKS;
      if (Math.abs(measured - blocksPerSecond) > blocksPerSecond * SPEED_TOLERANCE) {
        throw new AssertionError(
            "pilot flew " + measured + " blocks/s, expected " + blocksPerSecond);
      }
      server.runOnServer(
          s -> {
            connection.getServerPlayer().stopRiding();
            ghastIn(connection.getServerLevel(), ghast).discard();
          });
      context.waitTicks(SETTLE_TICKS);
    }

    private void giveHorn(ServerPlayer player) {
      Holder<Instrument> instrument =
          connection
              .getServerLevel()
              .registryAccess()
              .lookupOrThrow(Registries.INSTRUMENT)
              .getOrThrow(Instruments.PONDER_GOAT_HORN);
      player.setItemInHand(
          InteractionHand.MAIN_HAND, InstrumentItem.create(Items.GOAT_HORN, instrument));
    }

    /** Moves the caller to the next area, facing east; returns their feet block. */
    private BlockPos nextArea() {
      BlockPos caller = base.offset(0, 0, SCENARIO_SPACING * area++);
      server.runOnServer(s -> teleportCaller(caller));
      connection.waitForChunksRender();
      context.getInput().lookAt(FACING_EAST_YAW, 0.0F);
      return caller;
    }

    private void teleportCaller(BlockPos caller) {
      connection
          .getServerPlayer()
          .teleportTo(
              connection.getServerLevel(),
              caller.getX() + 0.5,
              caller.getY(),
              caller.getZ() + 0.5,
              Set.of(),
              FACING_EAST_YAW,
              0.0F,
              true);
    }

    private HappyGhast spawnHarnessed(double x, double y, double z) {
      ServerLevel level = connection.getServerLevel();
      HappyGhast spawned = EntityTypes.HAPPY_GHAST.create(level, EntitySpawnReason.COMMAND);
      if (spawned == null) {
        throw new AssertionError("happy ghast must spawn");
      }
      spawned.setPos(x, y, z);
      spawned.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
      level.addFreshEntity(spawned);
      return spawned;
    }

    /** Spawns a ghast {@code offset} blocks east, rides it and dismounts, and sends them back. */
    private UUID parkGhast(BlockPos caller, int offset) {
      UUID ghast =
          server.computeOnServer(
              s -> {
                HappyGhast spawned =
                    spawnHarnessed(caller.getX() + offset, caller.getY(), caller.getZ() + 0.5);
                ServerPlayer player = connection.getServerPlayer();
                if (!player.startRiding(spawned, true, true)) {
                  throw new AssertionError("player must ride the ghast");
                }
                player.stopRiding();
                teleportCaller(caller);
                return spawned.getUUID();
              });
      context.waitTicks(SETTLE_TICKS);
      return ghast;
    }

    private void pressCall() {
      overlayKeys.clear();
      heard.clear();
      context.getInput().pressKey(InputConstants.KEY_G);
      context.waitTicks(MESSAGE_TICKS);
      connection.waitForClientboundPackets();
    }

    private long heardAtCaller(BlockPos caller) {
      return context.computeOnClient(
          mc ->
              heard.stream()
                  .filter(
                      sound ->
                          sound.distanceTo(caller.getX() + 0.5, caller.getY(), caller.getZ() + 0.5)
                              < AT_CALLER_DISTANCE)
                  .count());
    }

    private boolean isCalling(UUID ghast) {
      return server.computeOnServer(
          s -> ghastIn(connection.getServerLevel(), ghast).hasAttached(GhastAttachments.CALL));
    }

    private double heightAboveGround(UUID ghast) {
      HappyGhast entity = ghastIn(connection.getServerLevel(), ghast);
      return entity.getY()
          - connection
              .getServerLevel()
              .getHeight(
                  Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                  entity.getBlockX(),
                  entity.getBlockZ());
    }

    private void waitForCallEnd(UUID ghast) {
      for (int tick = 0; tick < CALL_TICKS; tick++) {
        context.waitTick();
        if (!isCalling(ghast)) {
          context.waitTicks(MESSAGE_TICKS);
          connection.waitForClientboundPackets();
          return;
        }
      }
      throw new AssertionError("call still running after " + CALL_TICKS + " ticks");
    }

    private void expectLast(String key) {
      String last = overlayKeys.isEmpty() ? "" : overlayKeys.getLast();
      if (!last.equals(key)) {
        throw new AssertionError("expected " + key + ", action bar got " + overlayKeys);
      }
    }

    private void setSettings(GlideSettings settings) {
      context.runOnClient(mc -> state.update(settings));
      context.waitTicks(MESSAGE_TICKS);
      connection.waitForServerboundPackets();
    }

    private void forceLoad(BlockPos caller, int offset) {
      server.runCommand(
          "forceload add "
              + caller.getX()
              + " "
              + (caller.getZ() - 1)
              + " "
              + (caller.getX() + offset + 4)
              + " "
              + (caller.getZ() + 1));
    }
  }

  private static HappyGhast ghastIn(ServerLevel level, UUID id) {
    if (level.getEntity(id) instanceof HappyGhast ghast) {
      return ghast;
    }
    throw new AssertionError("ghast " + id + " is not loaded");
  }
}
