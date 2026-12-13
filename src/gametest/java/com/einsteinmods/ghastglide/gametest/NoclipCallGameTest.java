package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.anchor.CallResult;
import com.einsteinmods.ghastglide.anchor.GhastAnchors;
import com.einsteinmods.ghastglide.anchor.GhastAttachments;
import com.einsteinmods.ghastglide.anchor.GhastCall;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.LeaveMode;
import com.einsteinmods.ghastglide.core.ServerPolicy;
import com.einsteinmods.ghastglide.core.SettingsResolver;
import com.einsteinmods.ghastglide.glide.ServerGlideSessions;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Calls with "Pass through blocks when called": straight through blocks, never left inside. */
public final class NoclipCallGameTest {
  // Call arena (24x16x8, barriers around and above): the ghast (box x 0..4, y 1..5, z 2..6)
  // starts at the west end, the caller stands 18.5 blocks east; the usual stop point is 6 blocks
  // west of the caller (centre x 14.5, box x 12.5..16.5).
  private static final String CALL_ARENA = "ghastglide:call_arena";
  private static final int ARENA_WIDTH = 24;
  private static final int ARENA_HEIGHT = 16;
  private static final int ARENA_DEPTH = 8;
  private static final Vec3 GHAST_POSITION = new Vec3(2.0, 1.0, 4.0);
  private static final Vec3 CALLER_POSITION = new Vec3(20.5, 1.0, 4.0);
  private static final double CALL_STOP_DISTANCE = 6.0;
  private static final int CALL_TICKS = 300;

  // Wall: stone x 9..11 (3 thick) across the whole arena, floor to roof, so it cannot be climbed.
  private static final int WALL_WEST_X = 9;
  private static final int WALL_EAST_X = 11;
  private static final double MAX_ARRIVAL_DISTANCE = 8.0;

  // Hillside: stone x 0..15 up to layer 4 under the stop point; the ghast starts above it.
  private static final int HILL_EAST_X = 15;
  private static final int HILL_TOP_LAYER = 4;
  private static final Vec3 HILL_GHAST_POSITION = new Vec3(2.0, HILL_TOP_LAYER + 1.0, 4.0);
  private static final double MAX_SPOT_DISTANCE = 6.0;

  // Tunnel: stone x 8..23 floor to roof except a 2x2 tunnel (x 16..23, y 1..2, z 3..4) where the
  // caller stands; nothing near the stop point is free, so the ghast goes back to where it left
  // the open air (its box ends west of x 8).
  private static final int ROCK_WEST_X = 8;
  private static final int TUNNEL_WEST_X = 16;
  private static final int TUNNEL_BOTTOM_Y = 1;
  private static final int TUNNEL_TOP_Y = 2;
  private static final int TUNNEL_NORTH_Z = 3;
  private static final int TUNNEL_SOUTH_Z = 4;

  // Flush start: the rock starts right at the ghast's east face (box x 0..4), so the start is the
  // only free spot it ever passes.
  private static final int FLUSH_ROCK_WEST_X = 4;

  // Leash: held this long inside the wall, then removed.
  private static final int LEASH_TICKS = 2;

  // Load: default 8x8x8 structure; dirt over layers 0..3 buries the saved ghast (box y 2..6) two
  // blocks deep, sky open above.
  private static final int LOAD_STRUCTURE_SIZE = 8;
  private static final int BURIED_GROUND_TOP_LAYER = 3;
  private static final Vec3 BURIED_GHAST_POSITION = new Vec3(2.0, 2.0, 2.0);

  // Endings inside the wall: once the box overlaps it, the call times out on its next tick or
  // the caller leaves; the ghast must still end outside blocks.
  private static final int LAST_TICK = 1;

  // Forbidden noclip: the ghast may press against the wall, never cross it.
  private static final int BLOCKED_CHECK_TICKS = 60;

  // Vanilla collision lets a box rest up to Shapes.EPSILON (1e-7) inside a block face it touches.
  private static final double CONTACT_TOLERANCE = 1.0E-6;

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void callFliesThroughThickWall(GameTestHelper helper) {
    fillStone(helper, WALL_WEST_X, WALL_EAST_X, 0, ARENA_HEIGHT - 1);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    double wallEast = helper.absoluteVec(new Vec3(WALL_EAST_X + 1.0, 0.0, 0.0)).x;

    helper.succeedWhen(
        () -> {
          helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must finish");
          helper.assertTrue(ghast.getBoundingBox().minX >= wallEast, "ghast must cross the wall");
          double distance = ghast.position().distanceTo(called.caller().position());
          helper.assertTrue(distance < MAX_ARRIVAL_DISTANCE, "ghast stopped " + distance + " away");
          assertFree(helper, ghast);
          assertMessage(helper, called.caller(), GhastCalls.ARRIVED_MESSAGE);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void stopPointInsideHillsideStopsAtNearbyFreeSpot(GameTestHelper helper) {
    fillStone(helper, 0, HILL_EAST_X, 0, HILL_TOP_LAYER);
    Called called = callThroughBlocks(helper, HILL_GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    Vec3 stopPoint = helper.absoluteVec(CALLER_POSITION.add(-CALL_STOP_DISTANCE, 0.0, 0.0));
    helper.assertFalse(
        helper.getLevel().noBlockCollision(ghast, boxAt(ghast, stopPoint)),
        "the usual stop point must lie inside the hill");

    helper.succeedWhen(
        () -> {
          helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must finish");
          assertFree(helper, ghast);
          double offset = ghast.position().distanceTo(stopPoint);
          helper.assertTrue(offset < MAX_SPOT_DISTANCE, "ghast stopped " + offset + " away");
          helper.assertTrue(ghast.hasLineOfSight(called.caller()), "ghast must see the caller");
          assertMessage(helper, called.caller(), GhastCalls.ARRIVED_MESSAGE);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void noFreeSpotNearCallerGoesBackOutsideBlocks(GameTestHelper helper) {
    fillStone(helper, ROCK_WEST_X, ARENA_WIDTH - 1, 0, ARENA_HEIGHT - 1);
    carveTunnel(helper);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    double rockWest = helper.absoluteVec(new Vec3(ROCK_WEST_X, 0.0, 0.0)).x;
    boolean[] enteredRock = {false};
    helper.onEachTick(
        () -> enteredRock[0] |= ghast.getBoundingBox().maxX > rockWest + CONTACT_TOLERANCE);

    helper.succeedWhen(
        () -> {
          helper.assertTrue(enteredRock[0], "ghast must fly into the rock first");
          helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must finish");
          helper.assertFalse(
              ghast.hasAttached(GhastAttachments.UNSTUCK), "it must go back, not get unstuck");
          assertFree(helper, ghast);
          helper.assertTrue(GhastAnchors.isAnchored(ghast), "ghast must anchor");
          assertMessage(helper, called.caller(), GhastCalls.CANNOT_REACH_MESSAGE);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void timeoutInsideWallEndsOutsideBlocks(GameTestHelper helper) {
    fillStone(helper, WALL_WEST_X, WALL_EAST_X, 0, ARENA_HEIGHT - 1);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    boolean[] cut = {false};
    helper.onEachTick(
        () -> {
          GhastCall call = ghast.getAttached(GhastAttachments.CALL);
          if (!cut[0] && call != null && !isOutsideBlocks(helper, ghast)) {
            ghast.setAttached(GhastAttachments.CALL, withRemainingTicks(call, LAST_TICK));
            cut[0] = true;
          }
        });

    helper.succeedWhen(
        () -> {
          helper.assertTrue(cut[0], "call must time out inside the wall");
          assertEndedOutsideBlocks(helper, ghast);
          assertMessage(helper, called.caller(), GhastCalls.CANNOT_REACH_MESSAGE);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void callerLeavingWhileInsideWallEndsOutsideBlocks(GameTestHelper helper) {
    fillStone(helper, WALL_WEST_X, WALL_EAST_X, 0, ARENA_HEIGHT - 1);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    boolean[] left = {false};
    helper.onEachTick(
        () -> {
          if (!left[0] && !isOutsideBlocks(helper, ghast)) {
            called.caller().remove(Entity.RemovalReason.DISCARDED);
            left[0] = true;
          }
        });

    helper.succeedWhen(
        () -> {
          helper.assertTrue(left[0], "caller must leave while the ghast is inside the wall");
          assertEndedOutsideBlocks(helper, ghast);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = BLOCKED_CHECK_TICKS + 20)
  public void serverForbiddingNoclipKeepsCallsColliding(GameTestHelper helper) {
    fillStone(helper, WALL_WEST_X, WALL_EAST_X, 0, ARENA_HEIGHT - 1);
    HappyGhast ghast = spawnHarnessed(helper, GHAST_POSITION);
    RecordingPlayer player = rideAndDismount(helper, ghast);
    // Settings resolved under a policy forbidding noclip, stored for an unrestricted player (the
    // file policy is shared with tests running in parallel).
    ServerPolicy forbidding =
        new ServerPolicy(
            false, ServerPolicy.MAX_COMBINED_MULTIPLIER, GlideSettings.MAX_CALL_DISTANCE);
    ServerGlideSessions.join(player.getUUID(), true);
    ServerGlideSessions.update(
        player.getUUID(), SettingsResolver.effective(throughBlocksSettings(), forbidding));
    helper.assertTrue(
        GhastCalls.requestCall(player, helper.getLevel()) == CallResult.STARTED, "call must start");
    double wallWest = helper.absoluteVec(new Vec3(WALL_WEST_X, 0.0, 0.0)).x;
    helper.onEachTick(
        () -> {
          helper.assertTrue(isOutsideBlocks(helper, ghast), "ghast entered the wall");
          double past = ghast.getBoundingBox().maxX - wallWest;
          helper.assertTrue(past <= CONTACT_TOLERANCE, "ghast is " + past + " into the wall");
        });
    helper.runAfterDelay(BLOCKED_CHECK_TICKS, helper::succeed);
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void ghastStartingFlushAgainstRockGoesBackToItsStart(GameTestHelper helper) {
    fillStone(helper, FLUSH_ROCK_WEST_X, ARENA_WIDTH - 1, 0, ARENA_HEIGHT - 1);
    carveTunnel(helper);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    Vec3 start = ghast.position();

    helper.succeedWhen(
        () -> {
          helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must finish");
          helper.assertFalse(
              ghast.hasAttached(GhastAttachments.UNSTUCK), "it must go back, not get unstuck");
          assertFree(helper, ghast);
          double offset = ghast.position().distanceTo(start);
          helper.assertTrue(offset <= CONTACT_TOLERANCE, "ghast stopped " + offset + " away");
          assertMessage(helper, called.caller(), GhastCalls.CANNOT_REACH_MESSAGE);
        });
  }

  @GameTest(structure = CALL_ARENA, maxTicks = CALL_TICKS)
  public void leashInsideWallThenUntiedEndsOutsideBlocks(GameTestHelper helper) {
    fillStone(helper, WALL_WEST_X, WALL_EAST_X, 0, ARENA_HEIGHT - 1);
    Called called = callThroughBlocks(helper, GHAST_POSITION);
    HappyGhast ghast = called.ghast();
    boolean[] leashed = {false};
    helper.onEachTick(
        () -> {
          if (!leashed[0] && !isOutsideBlocks(helper, ghast)) {
            // Held from the ghast's own position: no pull that could drag it out by itself.
            Player holder = helper.makeMockPlayer(GameType.SURVIVAL);
            holder.setPos(ghast.position());
            ghast.setLeashedTo(holder, true);
            leashed[0] = true;
            helper.runAfterDelay(LEASH_TICKS, ghast::removeLeash);
          }
        });

    helper.succeedWhen(
        () -> {
          helper.assertTrue(leashed[0], "ghast must be leashed inside the wall");
          helper.assertFalse(ghast.isLeashed(), "leash must be removed");
          assertEndedOutsideBlocks(helper, ghast);
        });
  }

  @GameTest(maxTicks = CALL_TICKS, skyAccess = true)
  public void anchoredGhastLoadedInsideBlocksGetsOutUnharmed(GameTestHelper helper) {
    HappyGhast parked = spawnHarnessed(helper, BURIED_GHAST_POSITION);
    RecordingPlayer rider = rideAndDismount(helper, parked);
    helper.assertTrue(GhastAnchors.isAnchored(parked), "dismounted ghast must be anchored");
    TagValueOutput output =
        TagValueOutput.createWithContext(
            ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
    parked.saveWithoutId(output);
    parked.discard();
    rider.discard();
    for (int x = 0; x < LOAD_STRUCTURE_SIZE; x++) {
      for (int y = 0; y <= BURIED_GROUND_TOP_LAYER; y++) {
        for (int z = 0; z < LOAD_STRUCTURE_SIZE; z++) {
          helper.setBlock(x, y, z, Blocks.DIRT);
        }
      }
    }
    HappyGhast loaded = EntityTypes.HAPPY_GHAST.create(helper.getLevel(), EntitySpawnReason.LOAD);
    helper.assertTrue(loaded != null, "ghast must be created");
    loaded.load(
        TagValueInput.create(
            ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
    helper.assertFalse(isOutsideBlocks(helper, loaded), "ghast must load inside the ground");
    helper.getLevel().addFreshEntity(loaded);
    float health = loaded.getHealth();

    helper.onEachTick(
        () -> helper.assertTrue(loaded.getHealth() >= health, "loaded ghast took damage"));
    helper.succeedWhen(() -> assertEndedOutsideBlocks(helper, loaded));
  }

  private static void carveTunnel(GameTestHelper helper) {
    for (int x = TUNNEL_WEST_X; x < ARENA_WIDTH; x++) {
      for (int y = TUNNEL_BOTTOM_Y; y <= TUNNEL_TOP_Y; y++) {
        for (int z = TUNNEL_NORTH_Z; z <= TUNNEL_SOUTH_Z; z++) {
          helper.setBlock(x, y, z, Blocks.AIR);
        }
      }
    }
  }

  private static void assertEndedOutsideBlocks(GameTestHelper helper, HappyGhast ghast) {
    helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must end");
    helper.assertFalse(ghast.hasAttached(GhastAttachments.UNSTUCK_PENDING), "move must start");
    helper.assertFalse(ghast.hasAttached(GhastAttachments.UNSTUCK), "move must finish");
    assertFree(helper, ghast);
    helper.assertTrue(GhastAnchors.isAnchored(ghast), "ghast must stay anchored");
  }

  /** Box clear of blocks (beyond contact) and of water. */
  private static void assertFree(GameTestHelper helper, HappyGhast ghast) {
    helper.assertTrue(
        isOutsideBlocks(helper, ghast), "ghast overlaps blocks at " + ghast.position());
    helper.assertFalse(
        hasWaterInside(helper, ghast.getBoundingBox()), "ghast is in water at " + ghast.position());
  }

  private static void assertMessage(GameTestHelper helper, RecordingPlayer player, String key) {
    helper.assertTrue(
        player.lastMessageKey().equals(key),
        "caller must be told " + key + ", got " + player.messageKeys());
  }

  private static boolean isOutsideBlocks(GameTestHelper helper, HappyGhast ghast) {
    return helper
        .getLevel()
        .noBlockCollision(ghast, ghast.getBoundingBox().deflate(CONTACT_TOLERANCE));
  }

  private static boolean hasWaterInside(GameTestHelper helper, AABB box) {
    for (BlockPos pos :
        BlockPos.betweenClosed(
            Mth.floor(box.minX),
            Mth.floor(box.minY),
            Mth.floor(box.minZ),
            Mth.ceil(box.maxX) - 1,
            Mth.ceil(box.maxY) - 1,
            Mth.ceil(box.maxZ) - 1)) {
      FluidState fluid = helper.getLevel().getFluidState(pos);
      if (fluid.is(Fluids.WATER)
          && pos.getY() + fluid.getHeight(helper.getLevel(), pos) > box.minY) {
        return true;
      }
    }
    return false;
  }

  private static AABB boxAt(HappyGhast ghast, Vec3 position) {
    return ghast.getBoundingBox().move(position.subtract(ghast.position()));
  }

  /** Stone over columns {@code minX..maxX}, layers {@code minY..maxY}, across the whole depth. */
  private static void fillStone(GameTestHelper helper, int minX, int maxX, int minY, int maxY) {
    for (int x = minX; x <= maxX; x++) {
      for (int y = minY; y <= maxY; y++) {
        for (int z = 0; z < ARENA_DEPTH; z++) {
          helper.setBlock(x, y, z, Blocks.STONE);
        }
      }
    }
  }

  private static GlideSettings throughBlocksSettings() {
    return GlideSettings.DEFAULTS
        .withPassThroughBlocksWhenCalled(true)
        .withLeaveMode(LeaveMode.STILL);
  }

  /** An unrestricted caller with the option on calls the ghast it just left at {@code position}. */
  private static Called callThroughBlocks(GameTestHelper helper, Vec3 position) {
    HappyGhast ghast = spawnHarnessed(helper, position);
    RecordingPlayer player = rideAndDismount(helper, ghast);
    ServerGlideSessions.join(player.getUUID(), true);
    ServerGlideSessions.update(player.getUUID(), throughBlocksSettings());
    helper.assertTrue(
        GhastCalls.requestCall(player, helper.getLevel()) == CallResult.STARTED, "call must start");
    GhastCall call = ghast.getAttached(GhastAttachments.CALL);
    helper.assertTrue(call != null && call.passesThroughBlocks(), "call must pass through blocks");
    return new Called(ghast, player);
  }

  private static HappyGhast spawnHarnessed(GameTestHelper helper, Vec3 position) {
    HappyGhast ghast = helper.spawn(EntityTypes.HAPPY_GHAST, position);
    ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
    return ghast;
  }

  /** Rides {@code ghast} with a mock player, dismounts and moves them to the caller position. */
  private static RecordingPlayer rideAndDismount(GameTestHelper helper, HappyGhast ghast) {
    RecordingPlayer rider = new RecordingPlayer(helper.getLevel());
    rider.startRiding(ghast, true, false);
    helper.assertTrue(ghast.getControllingPassenger() == rider, "rider must control the ghast");
    ghast.ejectPassengers();
    rider.setPos(helper.absoluteVec(CALLER_POSITION));
    return rider;
  }

  private static GhastCall withRemainingTicks(GhastCall call, int ticks) {
    return new GhastCall(
        call.caller(),
        call.leaveMode(),
        call.alreadyNear(),
        ticks,
        call.speed(),
        call.blockedSideways(),
        call.blockedVertically(),
        call.closestDistance(),
        call.peakHeight(),
        call.stalledTicks(),
        call.cruiseY(),
        call.passesThroughBlocks(),
        call.stopSpot(),
        call.stopSpotFree(),
        call.stopSpotCallerBlock(),
        call.stopSpotSearchedAt(),
        call.trail());
  }

  private record Called(HappyGhast ghast, RecordingPlayer caller) {}

  /**
   * Survival mock player (as {@code GameTestHelper#makeMockPlayer}) that keeps the translation keys
   * of the action bar messages it is sent.
   */
  private static final class RecordingPlayer extends Player {
    private final List<String> messageKeys = new ArrayList<>();

    private RecordingPlayer(Level level) {
      super(level, new GameProfile(UUID.randomUUID(), "test-mock-player"));
    }

    @Override
    public GameType gameMode() {
      return GameType.SURVIVAL;
    }

    @Override
    public boolean isClientAuthoritative() {
      return false;
    }

    @Override
    public void sendOverlayMessage(Component message) {
      messageKeys.add(
          message.getContents() instanceof TranslatableContents translatable
              ? translatable.getKey()
              : message.getString());
    }

    private List<String> messageKeys() {
      return messageKeys;
    }

    private String lastMessageKey() {
      return messageKeys.isEmpty() ? "" : messageKeys.getLast();
    }
  }
}
