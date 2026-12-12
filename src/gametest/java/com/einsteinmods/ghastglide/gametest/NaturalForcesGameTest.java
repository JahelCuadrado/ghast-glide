package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.core.ControlScheme;
import com.einsteinmods.ghastglide.core.CreativeFlightModel;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.glide.ServerGlideSessions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * "Unaffected by the elements" against the real vanilla paths: {@code
 * Entity#updateFluidInteraction} (currents), {@code BubbleColumnBlock#entityInside}, {@code
 * ServerExplosion#hurtEntities} and {@code WebBlock#entityInside}. Ticks are driven by hand with
 * {@link HappyGhast#tick()} inside the test's first tick, so sessions cleared by other tests cannot
 * interfere and fluids placed by the test have no time to spread. The mock rider is not
 * client-authoritative, so the server simulates the ghast as its controlling client would.
 */
public final class NaturalForcesGameTest {
  // Ghast (4x4x4) at x=4, z=2 spans x 2..6, z 0..4, y 1..5 (block cells x 2..5, z 0..3).
  private static final Vec3 GHAST_POSITION = new Vec3(4.0, 1.0, 2.0);
  private static final int GHAST_MIN_X = 2;
  private static final int GHAST_MAX_X = 5;
  private static final int GHAST_MIN_Z = 0;
  private static final int GHAST_MAX_Z = 3;
  private static final int FLOOR_Y = 0;
  private static final double EPSILON = 1.0E-6;

  // A water layer flowing toward +x: a source at x=0, then flowing levels 7..1. Its z range is the
  // ghast's, so the outward flows at both z edges cancel.
  private static final int WATER_Y = 1;
  private static final int WATER_MAX_X = 7;
  private static final int SOURCE_AMOUNT = 8;
  private static final int CURRENT_TICKS = 20;
  private static final double MIN_CARRIED_DISTANCE = 0.05;

  // Bubble column under and around a ghast raised to y 2..6: y=3 has air above
  // (onAboveBubbleColumn),
  // y=2 has the column above (onInsideBubbleColumn).
  private static final Vec3 RAISED_GHAST_POSITION = new Vec3(4.0, 2.0, 2.0);
  private static final int COLUMN_MIN_Y = 1;
  private static final int COLUMN_MAX_Y = 3;
  private static final int BUBBLE_TICKS = 5;
  private static final double MIN_BUBBLE_DISTANCE = 0.01;

  // Explosion one block in front of the ghast's face (z = 4), level with its middle.
  private static final Vec3 EXPLOSION_OFFSET = new Vec3(0.0, 2.0, 3.0);
  private static final float EXPLOSION_RADIUS = 2.0F;

  // Cobwebs filling the ghast's lower cells and its path along +z; the rider (feet at y 4.4) stays
  // clear.
  private static final int WEB_MIN_Y = 1;
  private static final int WEB_MAX_Y = 3;
  private static final int WEB_MAX_Z = 5;
  private static final double WEB_START_SPEED = 0.2;
  private static final int WEB_TICKS = 3;

  private static final GlideSettings IMMUNE = GlideSettings.DEFAULTS.withIgnoreNaturalForces(true);
  private static final GlideSettings IMMUNE_VANILLA_CONTROLS =
      IMMUNE.withControlScheme(ControlScheme.VANILLA);

  @GameTest(maxTicks = 20)
  public void waterCurrentDoesNotCarryGhastWithOption(GameTestHelper helper) {
    double carried = carriedByCurrent(helper, IMMUNE);

    helper.assertTrue(carried < EPSILON, "current must not carry the ghast, moved " + carried);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void waterCurrentCarriesGhastWithoutOption(GameTestHelper helper) {
    double carried = carriedByCurrent(helper, GlideSettings.DEFAULTS);

    helper.assertTrue(
        carried > MIN_CARRIED_DISTANCE, "vanilla current must carry the ghast, moved " + carried);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void waterCurrentDoesNotCarryGhastWithVanillaControlsAndOption(GameTestHelper helper) {
    double carried = carriedByCurrent(helper, IMMUNE_VANILLA_CONTROLS);

    helper.assertTrue(carried < EPSILON, "current must not carry the ghast, moved " + carried);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void waterCurrentCarriesGhastWithVanillaControlsWithoutOption(GameTestHelper helper) {
    double carried =
        carriedByCurrent(helper, GlideSettings.DEFAULTS.withControlScheme(ControlScheme.VANILLA));

    helper.assertTrue(
        carried > MIN_CARRIED_DISTANCE, "vanilla current must carry the ghast, moved " + carried);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void soulSandBubbleColumnDoesNotLiftGhastWithOption(GameTestHelper helper) {
    double rise = bubbleColumnRise(helper, IMMUNE, Blocks.SOUL_SAND, false);

    helper.assertTrue(Math.abs(rise) < EPSILON, "column must not move the ghast, rose " + rise);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void soulSandBubbleColumnLiftsGhastWithoutOption(GameTestHelper helper) {
    double rise = bubbleColumnRise(helper, GlideSettings.DEFAULTS, Blocks.SOUL_SAND, false);

    helper.assertTrue(
        rise > MIN_BUBBLE_DISTANCE, "vanilla column must lift the ghast, rose " + rise);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void magmaBubbleColumnDoesNotPullGhastWithOption(GameTestHelper helper) {
    double rise = bubbleColumnRise(helper, IMMUNE, Blocks.MAGMA_BLOCK, true);

    helper.assertTrue(Math.abs(rise) < EPSILON, "column must not move the ghast, rose " + rise);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void magmaBubbleColumnPullsGhastWithoutOption(GameTestHelper helper) {
    double rise = bubbleColumnRise(helper, GlideSettings.DEFAULTS, Blocks.MAGMA_BLOCK, true);

    helper.assertTrue(
        rise < -MIN_BUBBLE_DISTANCE, "vanilla column must pull the ghast down, rose " + rise);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void explosionHurtsButDoesNotPushGhastWithOption(GameTestHelper helper) {
    Mounted mounted = mount(helper, GHAST_POSITION, IMMUNE);
    HappyGhast ghast = mounted.ghast();
    Vec3 center = ghast.position().add(EXPLOSION_OFFSET);

    double immuneDamage = explode(helper, ghast, center);
    double immunePush = ghast.getDeltaMovement().length();

    ServerGlideSessions.update(mounted.rider().getUUID(), GlideSettings.DEFAULTS);
    double vanillaDamage = explode(helper, ghast, center);
    double vanillaPush = ghast.getDeltaMovement().length();

    helper.assertTrue(immunePush < EPSILON, "explosion must not push the ghast, " + immunePush);
    helper.assertTrue(vanillaPush > EPSILON, "vanilla explosion must push the ghast");
    helper.assertTrue(vanillaDamage > 0.0, "the explosion must hurt the ghast");
    helper.assertTrue(
        Math.abs(immuneDamage - vanillaDamage) < EPSILON,
        "damage must not change: "
            + immuneDamage
            + " with the option, "
            + vanillaDamage
            + " without");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void cobwebDoesNotSlowGhastWithOption(GameTestHelper helper) {
    double travelled = travelledThroughCobwebs(helper, IMMUNE);
    double inAir = distanceInAir(IMMUNE);

    helper.assertTrue(
        Math.abs(travelled - inAir) < EPSILON,
        "cobwebs must not slow the ghast: " + travelled + " vs " + inAir + " in air");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void cobwebSlowsGhastWithoutOption(GameTestHelper helper) {
    double travelled = travelledThroughCobwebs(helper, GlideSettings.DEFAULTS);
    double inAir = distanceInAir(GlideSettings.DEFAULTS);

    helper.assertTrue(
        travelled < inAir - EPSILON,
        "vanilla cobwebs must slow the ghast: " + travelled + " vs " + inAir + " in air");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void unriddenGhastStaysVanillaAfterRiderWithOptionLeaves(GameTestHelper helper) {
    Mounted mounted = mount(helper, GHAST_POSITION, IMMUNE);
    HappyGhast ghast = mounted.ghast();
    mounted.rider().stopRiding();
    Vec3 push = new Vec3(0.0, 0.0, WEB_START_SPEED);

    ghast.pushFromExplosion(push);

    helper.assertTrue(ghast.isPushedByFluid(), "an unridden ghast must follow currents");
    helper.assertTrue(
        ghast.getDeltaMovement().distanceTo(push) < EPSILON,
        "an unridden ghast must be pushed by explosions");
    helper.succeed();
  }

  /** Horizontal distance the ghast moves in a +x water current without any input. */
  private static double carriedByCurrent(GameTestHelper helper, GlideSettings settings) {
    for (int x = 0; x <= WATER_MAX_X; x++) {
      BlockState water =
          x == 0
              ? Blocks.WATER.defaultBlockState()
              : Fluids.FLOWING_WATER.getFlowing(SOURCE_AMOUNT - x, false).createLegacyBlock();
      for (int z = GHAST_MIN_Z; z <= GHAST_MAX_Z; z++) {
        helper.setBlock(x, WATER_Y, z, water);
      }
    }
    HappyGhast ghast = mount(helper, GHAST_POSITION, settings).ghast();
    Vec3 before = ghast.position();

    tick(ghast, CURRENT_TICKS);

    return ghast.position().subtract(before).horizontalDistance();
  }

  /** Vertical distance the ghast moves in a bubble column above {@code floor} without input. */
  private static double bubbleColumnRise(
      GameTestHelper helper, GlideSettings settings, Block floor, boolean dragDown) {
    BlockState column =
        Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, dragDown);
    for (int x = GHAST_MIN_X; x <= GHAST_MAX_X; x++) {
      for (int z = GHAST_MIN_Z; z <= GHAST_MAX_Z; z++) {
        helper.setBlock(x, FLOOR_Y, z, floor);
        for (int y = COLUMN_MIN_Y; y <= COLUMN_MAX_Y; y++) {
          helper.setBlock(x, y, z, column);
        }
      }
    }
    HappyGhast ghast = mount(helper, RAISED_GHAST_POSITION, settings).ghast();
    double before = ghast.getY();

    tick(ghast, BUBBLE_TICKS);

    return ghast.getY() - before;
  }

  /** Damage dealt by one explosion at {@code center}, starting from full health and no motion. */
  private static double explode(GameTestHelper helper, HappyGhast ghast, Vec3 center) {
    ghast.setHealth(ghast.getMaxHealth());
    // LivingEntity#hurtServer would otherwise count the second explosion as within cooldown.
    ghast.damageCooldownTime = 0;
    ghast.setDeltaMovement(Vec3.ZERO);
    helper
        .getLevel()
        .explode(
            null, center.x, center.y, center.z, EXPLOSION_RADIUS, Level.ExplosionInteraction.NONE);
    return ghast.getMaxHealth() - ghast.getHealth();
  }

  /** Distance flown along +z through cobwebs, coasting from {@link #WEB_START_SPEED}. */
  private static double travelledThroughCobwebs(GameTestHelper helper, GlideSettings settings) {
    for (int x = GHAST_MIN_X; x <= GHAST_MAX_X; x++) {
      for (int y = WEB_MIN_Y; y <= WEB_MAX_Y; y++) {
        for (int z = GHAST_MIN_Z; z <= WEB_MAX_Z; z++) {
          helper.setBlock(x, y, z, Blocks.COBWEB);
        }
      }
    }
    HappyGhast ghast = mount(helper, GHAST_POSITION, settings).ghast();
    double before = ghast.getZ();
    ghast.setDeltaMovement(0.0, 0.0, WEB_START_SPEED);

    tick(ghast, WEB_TICKS);

    return ghast.getZ() - before;
  }

  /** The same coast in open air: each tick moves by the speed, then glide drag scales it. */
  private static double distanceInAir(GlideSettings settings) {
    double drag = CreativeFlightModel.drag(settings);
    double speed = WEB_START_SPEED;
    double distance = 0.0;
    for (int tick = 0; tick < WEB_TICKS; tick++) {
      distance += speed;
      speed *= drag;
    }
    return distance;
  }

  private static void tick(HappyGhast ghast, int ticks) {
    for (int tick = 0; tick < ticks; tick++) {
      ghast.tick();
    }
  }

  private static Mounted mount(GameTestHelper helper, Vec3 position, GlideSettings settings) {
    HappyGhast ghast = helper.spawn(EntityTypes.HAPPY_GHAST, position);
    ghast.setNoAi(true);
    ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
    Player rider = helper.makeMockPlayer(GameType.SURVIVAL);
    rider.startRiding(ghast, true, false);
    ServerGlideSessions.join(rider.getUUID(), true);
    ServerGlideSessions.update(rider.getUUID(), settings);
    helper.assertTrue(ghast.getControllingPassenger() == rider, "rider must control the ghast");
    return new Mounted(ghast, rider);
  }

  private record Mounted(HappyGhast ghast, Player rider) {}
}
