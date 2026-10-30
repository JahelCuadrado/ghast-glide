package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.anchor.CallResult;
import com.einsteinmods.ghastglide.anchor.GhastAnchors;
import com.einsteinmods.ghastglide.anchor.GhastAttachments;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.core.CallCruise;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.LeaveMode;
import com.einsteinmods.ghastglide.glide.ServerGlideSessions;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** How a called ghast flies: cruise height, terrain, ceilings and liquids. Never into blocks. */
public final class CallFlightGameTest {
  private static final String ARENA = "ghastglide:cruise_arena";
  private static final int ARENA_LENGTH = 72;
  private static final int ARENA_DEPTH = 8;
  private static final int CALL_TICKS = 500;
  private static final double FLOOR_Y = 1.0;
  private static final Vec3 GHAST_START = new Vec3(4.0, FLOOR_Y, 4.0);
  private static final Vec3 CALLER = new Vec3(68.5, FLOOR_Y, 4.0);

  // Cruise is about 20 blocks up; the flight tops out just short of it because the descent starts
  // while it still closes the last bit.
  private static final double MIN_CRUISE_HEIGHT = CallCruise.HEIGHT_ABOVE_GROUND - 3.0;
  private static final double STOP_DISTANCE = 6.0;
  private static final double STOP_TOLERANCE = 0.1;
  private static final double CONTACT_TOLERANCE = 1.0E-6;

  // A plateau in the middle of the way: over its centre the ghast must have followed it up.
  private static final int PLATEAU_FROM_X = 20;
  private static final int PLATEAU_TO_X = 48;
  private static final int PLATEAU_TOP_LAYER = 6;
  private static final int PLATEAU_CENTRE_X = 34;
  private static final double MIN_HEIGHT_OVER_PLATEAU = 8.0;

  // Ceiling over the whole arena, the ghast (4 high) fitting under it with room to spare.
  private static final int CEILING_LAYER = 9;
  private static final double MAX_RISE_UNDER_CEILING = 0.01;

  // Pool under the end of the way, as deep as the caller's feet.
  private static final int POOL_FROM_X = 44;
  private static final int POOL_TOP_LAYER = 2;
  private static final double POOL_CALLER_Y = 3.0;

  @GameTest(structure = ARENA, maxTicks = CALL_TICKS, skyAccess = true)
  public void calledGhastRisesToCruiseHeightAndLandsBesideCaller(GameTestHelper helper) {
    Flight flight = call(helper, CALLER);
    helper.onEachTick(() -> flight.observe(helper));
    helper.succeedWhen(
        () -> {
          assertArrived(helper, flight);
          helper.assertTrue(
              flight.peakAboveGround >= MIN_CRUISE_HEIGHT,
              "ghast only rose " + flight.peakAboveGround + " above the ground");
        });
  }

  @GameTest(structure = ARENA, maxTicks = CALL_TICKS, skyAccess = true)
  public void calledGhastFollowsRaisedGround(GameTestHelper helper) {
    fillRows(helper, PLATEAU_FROM_X, PLATEAU_TO_X, 0, PLATEAU_TOP_LAYER, Blocks.STONE);
    Flight flight = call(helper, CALLER);
    double overPlateauX = helper.absoluteVec(new Vec3(PLATEAU_CENTRE_X, 0.0, 0.0)).x;
    helper.onEachTick(
        () -> {
          flight.observe(helper);
          if (Math.abs(flight.ghast.getX() - overPlateauX) < 1.0) {
            double above = flight.aboveGround(helper);
            helper.assertTrue(
                above >= MIN_HEIGHT_OVER_PLATEAU, "only " + above + " over the plateau");
          }
        });
    helper.succeedWhen(() -> assertArrived(helper, flight));
  }

  @GameTest(structure = ARENA, maxTicks = CALL_TICKS)
  public void underARoofTheGhastKeepsItsHeight(GameTestHelper helper) {
    fillRows(helper, 0, ARENA_LENGTH - 1, CEILING_LAYER, CEILING_LAYER, Blocks.STONE);
    Flight flight = call(helper, CALLER);
    double startY = flight.ghast.getY();
    helper.onEachTick(
        () -> {
          flight.observe(helper);
          double rise = flight.ghast.getY() - startY;
          helper.assertTrue(rise <= MAX_RISE_UNDER_CEILING, "ghast rose " + rise + " under a roof");
        });
    helper.succeedWhen(() -> assertArrived(helper, flight));
  }

  /** The heightmap skips leaves: the ghast rises into them, then flies on just below. */
  @GameTest(structure = ARENA, maxTicks = CALL_TICKS)
  public void underLeavesTheGhastFliesLevelOutsideBlocks(GameTestHelper helper) {
    fillRows(helper, 0, ARENA_LENGTH - 1, CEILING_LAYER, CEILING_LAYER, Blocks.OAK_LEAVES);
    Flight flight = call(helper, CALLER);
    helper.onEachTick(() -> flight.observe(helper));
    helper.succeedWhen(() -> assertArrived(helper, flight));
  }

  /** The way down ends in water: the ghast hovers above it, close enough to have arrived. */
  @GameTest(structure = ARENA, maxTicks = CALL_TICKS, skyAccess = true)
  public void calledGhastStaysOutOfLiquids(GameTestHelper helper) {
    fillRows(helper, POOL_FROM_X, ARENA_LENGTH - 1, 0, POOL_TOP_LAYER, Blocks.WATER);
    Flight flight = call(helper, new Vec3(CALLER.x, POOL_CALLER_Y, CALLER.z));
    helper.onEachTick(
        () -> {
          flight.observe(helper);
          helper.assertFalse(
              helper.getLevel().containsAnyLiquid(flight.ghast.getBoundingBox()),
              "ghast entered the water at " + flight.ghast.position());
        });
    helper.succeedWhen(
        () -> {
          helper.assertFalse(flight.ghast.hasAttached(GhastAttachments.CALL), "call must finish");
          helper.assertTrue(
              flight.caller.lastMessageKey().equals(GhastCalls.ARRIVED_MESSAGE),
              "caller must be told it arrived, got " + flight.caller.messageKeys);
        });
  }

  private static void assertArrived(GameTestHelper helper, Flight flight) {
    HappyGhast ghast = flight.ghast;
    helper.assertFalse(ghast.hasAttached(GhastAttachments.CALL), "call must finish");
    helper.assertTrue(GhastAnchors.isAnchored(ghast), "arrived ghast must anchor");
    double distance =
        Math.hypot(ghast.getX() - flight.caller.getX(), ghast.getZ() - flight.caller.getZ());
    helper.assertTrue(
        Math.abs(distance - STOP_DISTANCE) <= STOP_TOLERANCE,
        "ghast stopped " + distance + " away");
    helper.assertTrue(
        flight.caller.lastMessageKey().equals(GhastCalls.ARRIVED_MESSAGE),
        "caller must be told it arrived, got " + flight.caller.messageKeys);
  }

  /** Starts a call from a ghast parked at the west end to a caller at {@code callerPosition}. */
  private static Flight call(GameTestHelper helper, Vec3 callerPosition) {
    HappyGhast ghast = helper.spawn(EntityTypes.HAPPY_GHAST, GHAST_START);
    ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
    RecordingPlayer caller = new RecordingPlayer(helper.getLevel());
    ServerGlideSessions.join(caller.getUUID(), true);
    ServerGlideSessions.update(
        caller.getUUID(), GlideSettings.DEFAULTS.withLeaveMode(LeaveMode.STILL));
    caller.startRiding(ghast, true, false);
    ghast.ejectPassengers();
    caller.setPos(helper.absoluteVec(callerPosition));
    helper.assertTrue(
        GhastCalls.requestCall(caller, helper.getLevel()) == CallResult.STARTED, "call must start");
    return new Flight(ghast, caller);
  }

  private static void fillRows(
      GameTestHelper helper, int fromX, int toX, int fromY, int toY, Block block) {
    for (int x = fromX; x <= toX; x++) {
      for (int y = fromY; y <= toY; y++) {
        for (int z = 0; z < ARENA_DEPTH; z++) {
          helper.setBlock(x, y, z, block);
        }
      }
    }
  }

  /** Per-tick bookkeeping of one call; every tick the ghast must be outside blocks. */
  private static final class Flight {
    private final HappyGhast ghast;
    private final RecordingPlayer caller;
    private double peakAboveGround;

    private Flight(HappyGhast ghast, RecordingPlayer caller) {
      this.ghast = ghast;
      this.caller = caller;
    }

    private void observe(GameTestHelper helper) {
      helper.assertTrue(
          helper
              .getLevel()
              .noBlockCollision(ghast, ghast.getBoundingBox().deflate(CONTACT_TOLERANCE)),
          "called ghast overlaps blocks at " + ghast.position());
      peakAboveGround = Math.max(peakAboveGround, aboveGround(helper));
    }

    private double aboveGround(GameTestHelper helper) {
      return ghast.getY()
          - helper
              .getLevel()
              .getHeight(
                  Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ghast.getBlockX(), ghast.getBlockZ());
    }
  }

  /** Survival mock player that keeps the translation keys of its action bar messages. */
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

    private String lastMessageKey() {
      return messageKeys.isEmpty() ? "" : messageKeys.getLast();
    }
  }
}
