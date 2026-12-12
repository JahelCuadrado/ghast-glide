package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.core.ControlScheme;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * "Remove tank controls": the ghast faces the rider's yaw within one {@code HappyGhast#tickRidden}
 * (driven by {@link HappyGhast#aiStep()}), where vanilla turns 8% of the way. Each test runs within
 * its first tick, so sessions cleared by other tests cannot interfere.
 */
public final class RemoveTankControlsGameTest {
  // Ghast (4x4x4) at x=4, z=2 spans x 2..6, z 0..4, y 1..5. Rider feet at y 4.4 (head 6.2).
  private static final Vec3 GHAST_POSITION = new Vec3(4.0, 1.0, 2.0);
  private static final float FACING_SOUTH = 0.0F;
  private static final float FACING_WEST = 90.0F;

  /** Vanilla {@code HappyGhast#tickRidden}: {@code yRot += wrapDegrees(target - yRot) * 0.08F}. */
  private static final float VANILLA_TURN_FRACTION = 0.08F;

  private static final float YAW_TOLERANCE_DEGREES = 1.0E-3F;

  // Pillar west of the ghast, level with the rider: the seat is blocked facing west.
  private static final int PILLAR_X = 2;
  private static final int PILLAR_MIN_Y = 4;
  private static final int PILLAR_MAX_Y = 6;
  private static final int PILLAR_MIN_Z = 1;
  private static final int PILLAR_MAX_Z = 3;

  private static final GlideSettings CREATIVE_HANDLING =
      GlideSettings.DEFAULTS.withRemoveTankControls(true);

  @GameTest(maxTicks = 20)
  public void ghastFacesRiderYawAtOnceWithOption(GameTestHelper helper) {
    HappyGhast ghast = turnOnce(helper, CREATIVE_HANDLING);

    assertYaw(helper, ghast, FACING_WEST);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void ghastTurnsAtVanillaRateWithoutOption(GameTestHelper helper) {
    HappyGhast ghast = turnOnce(helper, GlideSettings.DEFAULTS);

    assertYaw(helper, ghast, FACING_WEST * VANILLA_TURN_FRACTION);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void vanillaControlsIgnoreOption(GameTestHelper helper) {
    HappyGhast ghast = turnOnce(helper, CREATIVE_HANDLING.withControlScheme(ControlScheme.VANILLA));

    assertYaw(helper, ghast, FACING_WEST * VANILLA_TURN_FRACTION);
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void instantTurnIntoBlocksIsUndone(GameTestHelper helper) {
    for (int y = PILLAR_MIN_Y; y <= PILLAR_MAX_Y; y++) {
      for (int z = PILLAR_MIN_Z; z <= PILLAR_MAX_Z; z++) {
        helper.setBlock(PILLAR_X, y, z, Blocks.STONE);
      }
    }

    HappyGhast ghast = turnOnce(helper, CREATIVE_HANDLING);

    assertYaw(helper, ghast, FACING_SOUTH);
    helper.succeed();
  }

  /** Mounts a rider facing south, turns their head west and runs one ridden tick. */
  private static HappyGhast turnOnce(GameTestHelper helper, GlideSettings settings) {
    HappyGhast ghast = helper.spawn(EntityTypes.HAPPY_GHAST, GHAST_POSITION);
    ghast.setNoAi(true);
    ghast.setYRot(FACING_SOUTH);
    ghast.setYBodyRot(FACING_SOUTH);
    ghast.setYHeadRot(FACING_SOUTH);
    ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
    Player rider = helper.makeMockPlayer(GameType.SURVIVAL);
    rider.setYRot(FACING_SOUTH);
    rider.startRiding(ghast, true, false);
    ServerGlideSessions.join(rider.getUUID(), true);
    ServerGlideSessions.update(rider.getUUID(), settings);
    helper.assertTrue(ghast.getControllingPassenger() == rider, "rider must control the ghast");

    rider.setYRot(FACING_WEST);
    ghast.aiStep();
    return ghast;
  }

  private static void assertYaw(GameTestHelper helper, HappyGhast ghast, float expected) {
    helper.assertTrue(
        Math.abs(ghast.getYRot() - expected) < YAW_TOLERANCE_DEGREES
            && Math.abs(ghast.yBodyRot - expected) < YAW_TOLERANCE_DEGREES
            && Math.abs(ghast.getYHeadRot() - expected) < YAW_TOLERANCE_DEGREES,
        "ghast should face "
            + expected
            + ", yaw "
            + ghast.getYRot()
            + ", body "
            + ghast.yBodyRot
            + ", head "
            + ghast.getYHeadRot());
  }
}
