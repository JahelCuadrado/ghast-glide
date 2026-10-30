package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.anchor.GhastAnchors;
import com.einsteinmods.ghastglide.anchor.GhastAttachments;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.client.ClientGlideState;
import com.einsteinmods.ghastglide.client.GhastGlideClient;
import com.einsteinmods.ghastglide.client.config.GlideSettingsScreen;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Calls a ghast with the real call key (G) in a real singleplayer world and checks what the caller
 * reads (action bar messages as the client receives them) and where the ghast ends, on the
 * integrated server: plain call, adjustable distance (in range, out of range, a 300-block call),
 * leashed ghast, a wall climbed with noclip on, an enclosed ghast, a ghast left sunk in a hill (and
 * mounted afterwards) and a caller under a roof. A ghast must never overlap blocks during a call,
 * except while it gets out of the hill it was left in. Screenshots of the settings screen and of
 * each message go to the run directory's {@code screenshots} folder for a visual check.
 */
public final class GhastCallClientGameTest implements FabricClientGameTest {
  private static final float FACING_EAST_YAW = -90.0F;
  private static final float LOOK_UP_PITCH = -15.0F;

  /** Scenarios lie this far apart along z, so walls and boxes never meet. */
  private static final int SCENARIO_SPACING = 80;

  private static final int NEAR_GHAST_OFFSET = 30;
  private static final int IN_RANGE_GHAST_OFFSET = 150;
  private static final int OUT_OF_RANGE_GHAST_OFFSET = 75;
  private static final int LONG_CALL_GHAST_OFFSET = 300;
  private static final int LEASHED_GHAST_OFFSET = 10;
  private static final double LONG_CALL_DISTANCE = 200.0;
  private static final double SHORT_CALL_DISTANCE = 50.0;
  private static final double LONGEST_CALL_DISTANCE = 400.0;

  // Wall across the way, from the ground up this high, 15 blocks east of the caller.
  private static final int WALL_OFFSET = 15;
  private static final int WALL_HEIGHT = 20;
  private static final int WALL_HALF_WIDTH = 12;

  // Hill: stone 3 blocks high around the ghast (box x 28..32, y 0..4 relative to the caller), as a
  // ghast glided into a hillside is left (its rider collides, so the top stays in the air). A ghast
  // with blocks entirely above its box is under a ceiling for DismountUnstuck and only shifts to
  // the least-overlapping spot nearby, which a hill this wide does not offer.
  private static final int HILL_HALF_WIDTH = 8;
  private static final int HILL_TOP_LAYER = 2;

  // Roof over the caller, 3 blocks above their feet: the ghast (4 high) cannot fit under it.
  private static final int ROOF_HEIGHT = 3;
  private static final int ROOF_HALF_WIDTH = 10;

  private static final double STOP_DISTANCE = 6.0;
  private static final double STOP_TOLERANCE = 0.5;
  private static final double OVERLAP_TOLERANCE = 1.0E-6;
  private static final double MIN_APPROACH = 10.0;
  // Long enough to climb to cruise height first: the opening seconds are mostly upwards.
  private static final int APPROACH_TICKS = 120;
  private static final int CALL_TICKS = 900;
  private static final int LONG_CALL_TICKS = 2600;
  private static final int MESSAGE_TICKS = 5;
  private static final int SETTLE_TICKS = 10;
  private static final int RIDE_CHECK_TICKS = 40;
  private static final int SCROLL_TO_CALL_DISTANCE = -16;
  private static final String LONG_LANGUAGE = "de_de";
  private static final String DEFAULT_LANGUAGE = "en_us";

  private static final List<String> overlayKeys = new ArrayList<>();
  private static final List<String> overlayTexts = new ArrayList<>();

  @Override
  public void runTest(ClientGameTestContext context) {
    ClientReceiveMessageEvents.GAME.register(GhastCallClientGameTest::recordOverlay);
    ClientGlideState state = GhastGlideClient.state();
    GlideSettings original = context.computeOnClient(mc -> state.requested());
    try {
      checkSettingsScreen(context, state);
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
        scenarios.nearCall();
        scenarios.adjustableDistance();
        scenarios.longCall();
        scenarios.leashed();
        scenarios.wallWithNoclip();
        scenarios.enclosed();
        scenarios.insideHill();
        scenarios.underRoof();
      }
    } finally {
      context.runOnClient(mc -> state.update(original));
    }
  }

  /** "Call distance" right after "When left", at 100 blocks, in English and in German. */
  private static void checkSettingsScreen(ClientGameTestContext context, ClientGlideState state) {
    context.runOnClient(
        mc ->
            mc.gui.setScreen(new GlideSettingsScreen(null, state, GhastGlideClient.keyMappings())));
    context.waitForScreen(GlideSettingsScreen.class);
    int width = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
    int height = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());
    context.getInput().setCursorPos(width / 4.0, height / 2.0);
    context.getInput().scroll(SCROLL_TO_CALL_DISTANCE);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-call-distance-en");
    switchLanguage(context, LONG_LANGUAGE);
    context.waitTicks(MESSAGE_TICKS);
    context.takeScreenshot("settings-call-distance-de");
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
      overlayTexts.add(message.getString());
    }
  }

  /** The checklist scenarios, each in its own area east of a caller standing at {@code base}. */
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

    void nearCall() {
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      pressCall("near-call-on-its-way");
      expectLast(GhastCalls.STARTED_MESSAGE);
      watchCall(ghast, CALL_TICKS, false);
      context.takeScreenshot("near-call-arrived");
      expectLast(GhastCalls.ARRIVED_MESSAGE);
      expectStoppedBeside(ghast, caller);
    }

    void adjustableDistance() {
      setSettings(original.withCallDistance(LONG_CALL_DISTANCE));
      BlockPos caller = nextArea();
      forceLoad(caller, IN_RANGE_GHAST_OFFSET);
      UUID ghast = parkGhast(caller, IN_RANGE_GHAST_OFFSET);
      double before = horizontalDistance(ghast, caller);
      pressCall("call-200-ghast-150-on-its-way");
      expectLast(GhastCalls.STARTED_MESSAGE);
      context.waitTicks(APPROACH_TICKS);
      double after = horizontalDistance(ghast, caller);
      if (before - after < MIN_APPROACH) {
        throw new AssertionError("150-block ghast must come, " + before + " -> " + after);
      }

      setSettings(original.withCallDistance(SHORT_CALL_DISTANCE));
      caller = nextArea();
      forceLoad(caller, OUT_OF_RANGE_GHAST_OFFSET);
      parkGhast(caller, OUT_OF_RANGE_GHAST_OFFSET);
      pressCall("call-50-ghast-75-out-of-range");
      expectLast(GhastCalls.OUT_OF_RANGE_MESSAGE);
    }

    void longCall() {
      setSettings(original.withCallDistance(LONGEST_CALL_DISTANCE));
      BlockPos caller = nextArea();
      forceLoad(caller, LONG_CALL_GHAST_OFFSET);
      UUID ghast = parkGhast(caller, LONG_CALL_GHAST_OFFSET);
      pressCall("call-400-ghast-300-on-its-way");
      expectLast(GhastCalls.STARTED_MESSAGE);
      watchCall(ghast, LONG_CALL_TICKS, false);
      context.takeScreenshot("call-400-ghast-300-arrived");
      expectLast(GhastCalls.ARRIVED_MESSAGE);
      expectStoppedBeside(ghast, caller);
      setSettings(original);
    }

    void leashed() {
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, LEASHED_GHAST_OFFSET);
      BlockPos fence = caller.offset(LEASHED_GHAST_OFFSET, 0, -4);
      server.runOnServer(
          s -> {
            ServerLevel level = connection.getServerLevel();
            level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
            LeashFenceKnotEntity knot = LeashFenceKnotEntity.getOrCreateKnot(level, fence);
            ghastIn(level, ghast).setLeashedTo(knot, true);
          });
      context.waitTicks(MESSAGE_TICKS);
      pressCall("leashed-busy");
      expectLast(GhastCalls.BUSY_MESSAGE);
    }

    void wallWithNoclip() {
      setSettings(original.withNoclipEnabled(true));
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      fill(
          caller.offset(WALL_OFFSET, 0, -WALL_HALF_WIDTH),
          caller.offset(WALL_OFFSET, WALL_HEIGHT - 1, WALL_HALF_WIDTH),
          "stone");
      context.getInput().lookAt(FACING_EAST_YAW, LOOK_UP_PITCH);
      pressCall("wall-noclip-on-its-way");
      expectLast(GhastCalls.STARTED_MESSAGE);
      watchCall(ghast, CALL_TICKS, false);
      context.takeScreenshot("wall-noclip-arrived");
      expectLast(GhastCalls.ARRIVED_MESSAGE);
      expectStoppedBeside(ghast, caller);
      setSettings(original);
    }

    void enclosed() {
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      fill(
          caller.offset(NEAR_GHAST_OFFSET - 3, -1, -3),
          caller.offset(NEAR_GHAST_OFFSET + 3, 5, 3),
          "stone hollow");
      pressCall("enclosed-on-its-way");
      watchCall(ghast, CALL_TICKS, false);
      context.takeScreenshot("enclosed-cannot-reach");
      expectLast(GhastCalls.CANNOT_REACH_MESSAGE);
    }

    void insideHill() {
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      fill(
          caller.offset(NEAR_GHAST_OFFSET - HILL_HALF_WIDTH, 0, -HILL_HALF_WIDTH),
          caller.offset(NEAR_GHAST_OFFSET + HILL_HALF_WIDTH, HILL_TOP_LAYER, HILL_HALF_WIDTH),
          "stone");
      if (!isOverlapping(ghast)) {
        throw new AssertionError("ghast must start inside the hill");
      }
      context.getInput().lookAt(FACING_EAST_YAW, LOOK_UP_PITCH);
      pressCall("hill-on-its-way");
      watchCall(ghast, CALL_TICKS, true);
      context.takeScreenshot("hill-arrived");
      expectLast(GhastCalls.ARRIVED_MESSAGE);
      expectStoppedBeside(ghast, caller);

      float health =
          server.computeOnServer(
              s -> {
                ServerPlayer player = connection.getServerPlayer();
                if (!player.startRiding(ghastIn(connection.getServerLevel(), ghast), true, true)) {
                  throw new AssertionError("player must ride the called ghast");
                }
                return player.getHealth();
              });
      for (int tick = 0; tick < RIDE_CHECK_TICKS; tick++) {
        context.waitTick();
        String problem =
            server.computeOnServer(
                s -> {
                  ServerPlayer player = connection.getServerPlayer();
                  if (player.isInWall()) {
                    return "rider is inside a wall";
                  }
                  return player.getHealth() < health ? "rider took damage" : "";
                });
        if (!problem.isEmpty()) {
          throw new AssertionError("mounted after the hill, tick " + tick + ": " + problem);
        }
      }
      context.takeScreenshot("hill-mounted");
      server.runOnServer(s -> connection.getServerPlayer().stopRiding());
    }

    void underRoof() {
      BlockPos caller = nextArea();
      UUID ghast = parkGhast(caller, NEAR_GHAST_OFFSET);
      fill(
          caller.offset(-ROOF_HALF_WIDTH, ROOF_HEIGHT, -ROOF_HALF_WIDTH),
          caller.offset(ROOF_HALF_WIDTH, ROOF_HEIGHT, ROOF_HALF_WIDTH),
          "stone");
      pressCall("roof-on-its-way");
      watchCall(ghast, CALL_TICKS, false);
      context.takeScreenshot("roof-result");
      expectLast(GhastCalls.CANNOT_REACH_MESSAGE);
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
      ServerPlayer player = connection.getServerPlayer();
      player.teleportTo(
          connection.getServerLevel(),
          caller.getX() + 0.5,
          caller.getY(),
          caller.getZ() + 0.5,
          Set.of(),
          FACING_EAST_YAW,
          0.0F,
          true);
    }

    /**
     * Spawns a harnessed ghast {@code offset} blocks east of the caller on the ground, rides it and
     * dismounts (so it is the last ridden one, anchored there), then sends the caller back.
     */
    private UUID parkGhast(BlockPos caller, int offset) {
      UUID ghast =
          server.computeOnServer(
              s -> {
                ServerLevel level = connection.getServerLevel();
                ServerPlayer player = connection.getServerPlayer();
                HappyGhast spawned =
                    EntityTypes.HAPPY_GHAST.create(level, EntitySpawnReason.COMMAND);
                if (spawned == null) {
                  throw new AssertionError("happy ghast must spawn");
                }
                spawned.setPos(caller.getX() + offset, caller.getY(), caller.getZ() + 0.5);
                spawned.setItemSlot(
                    EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
                level.addFreshEntity(spawned);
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

    private void pressCall(String screenshot) {
      overlayKeys.clear();
      overlayTexts.clear();
      context.getInput().pressKey(InputConstants.KEY_G);
      context.waitTicks(MESSAGE_TICKS);
      connection.waitForClientboundPackets();
      context.takeScreenshot(screenshot);
    }

    /**
     * Waits until the call ends; every tick the ghast must be outside blocks (once out, when it
     * {@code startsInside}).
     */
    private void watchCall(UUID ghast, int maxTicks, boolean startsInside) {
      boolean inside = startsInside;
      for (int tick = 0; tick < maxTicks; tick++) {
        context.waitTick();
        CallState callState = server.computeOnServer(s -> callState(ghast));
        if (callState.overlapping() && !inside) {
          throw new AssertionError("called ghast overlaps blocks at tick " + tick);
        }
        inside = inside && callState.overlapping();
        if (!callState.calling()) {
          return;
        }
      }
      throw new AssertionError("call still running after " + maxTicks + " ticks");
    }

    private CallState callState(UUID ghast) {
      HappyGhast entity = ghastIn(connection.getServerLevel(), ghast);
      return new CallState(entity.hasAttached(GhastAttachments.CALL), overlaps(entity));
    }

    private boolean isOverlapping(UUID ghast) {
      return server.computeOnServer(s -> overlaps(ghastIn(connection.getServerLevel(), ghast)));
    }

    private void expectStoppedBeside(UUID ghast, BlockPos caller) {
      double distance = horizontalDistance(ghast, caller);
      if (Math.abs(distance - STOP_DISTANCE) > STOP_TOLERANCE) {
        throw new AssertionError("ghast stopped " + distance + " from the caller");
      }
      boolean anchored =
          server.computeOnServer(
              s -> GhastAnchors.isAnchored(ghastIn(connection.getServerLevel(), ghast)));
      if (!anchored || isOverlapping(ghast)) {
        throw new AssertionError("arrived ghast must anchor outside blocks");
      }
    }

    private double horizontalDistance(UUID ghast, BlockPos caller) {
      return server.computeOnServer(
          s -> {
            HappyGhast entity = ghastIn(connection.getServerLevel(), ghast);
            return Math.hypot(
                entity.getX() - (caller.getX() + 0.5), entity.getZ() - (caller.getZ() + 0.5));
          });
    }

    private void expectLast(String key) {
      String last = overlayKeys.isEmpty() ? "" : overlayKeys.getLast();
      if (!last.equals(key)) {
        throw new AssertionError("expected " + key + ", action bar got " + overlayTexts);
      }
    }

    private void setSettings(GlideSettings settings) {
      context.runOnClient(mc -> state.update(settings));
      context.waitTicks(MESSAGE_TICKS);
      connection.waitForServerboundPackets();
    }

    /** Force-loads the chunks between the caller and a ghast {@code offset} blocks east. */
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

    private void fill(BlockPos from, BlockPos to, String block) {
      server.runCommand(
          "fill "
              + from.getX()
              + " "
              + from.getY()
              + " "
              + from.getZ()
              + " "
              + to.getX()
              + " "
              + to.getY()
              + " "
              + to.getZ()
              + " "
              + block);
    }
  }

  private static HappyGhast ghastIn(ServerLevel level, UUID id) {
    if (level.getEntity(id) instanceof HappyGhast ghast) {
      return ghast;
    }
    throw new AssertionError("ghast " + id + " is not loaded");
  }

  private static boolean overlaps(HappyGhast ghast) {
    return !ghast
        .level()
        .noBlockCollision(ghast, ghast.getBoundingBox().deflate(OVERLAP_TOLERANCE));
  }

  private record CallState(boolean calling, boolean overlapping) {}
}
