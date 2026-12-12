package com.einsteinmods.ghastglide.gametest;

import com.einsteinmods.ghastglide.anchor.AnchorRest;
import com.einsteinmods.ghastglide.anchor.GhastAnchors;
import com.einsteinmods.ghastglide.anchor.GhastAttachments;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.anchor.IdleDriftPhase;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.LeaveMode;
import com.einsteinmods.ghastglide.core.PotionFlightSpeeds;
import com.einsteinmods.ghastglide.glide.GlideRules;
import com.einsteinmods.ghastglide.glide.ServerGlideSessions;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Instrument;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.Instruments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The optional ways to use a ghast: goat horn calls, Speed from potions and the Wander mode. */
public final class GhastOptionsGameTest {
  private static final Vec3 GHAST_POSITION = new Vec3(2.0, 2.0, 2.0);
  private static final Vec3 CALLER_POSITION = new Vec3(7.5, 2.0, 7.5);
  private static final Vec3 POTION_ABOVE_GHAST = new Vec3(2.0, 7.5, 2.0);
  private static final int POTION_TICKS = 60;
  private static final int EFFECT_TICKS = 200;
  private static final int SPEED_I = 0;
  private static final int SPEED_II = 1;

  // Wander: a raised half, so keeping the height above the ground means changing height.
  private static final String WANDER_ARENA = "ghastglide:wander_arena";
  private static final int WANDER_ARENA_SIZE = 72;
  private static final int WANDER_WATCH_TICKS = 6000;
  private static final int RAISED_FROM_X = 38;
  private static final int RAISED_TOP_LAYER = 2;
  private static final double WANDER_HEIGHT_ABOVE_FLOOR = 6.0;
  private static final Vec3 WANDER_START = new Vec3(34.0, WANDER_HEIGHT_ABOVE_FLOOR, 36.0);
  private static final double NATURAL_RADIUS = 4.0;
  private static final double WANDER_RADIUS = 30.0;
  private static final double MOVING_PER_TICK = 0.03;
  private static final float FACING_HEADING_DEGREES = 35.0F;
  private static final double RADIUS_EPSILON = 1.0E-6;
  private static final double HEIGHT_TOLERANCE = 0.05;
  private static final int LEASH_WATCH_TICKS = 3;
  private static final double CONTACT_TOLERANCE = 1.0E-6;

  @GameTest(maxTicks = 20)
  public void hornCallsWhenTheOptionIsOn(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS.withCallWithHorn(true));

    playHorn(helper, parked.rider());

    helper.assertTrue(parked.ghast().hasAttached(GhastAttachments.CALL), "horn must call");
    helper.assertTrue(
        parked.rider().getCooldowns().isOnCooldown(hornIn(parked.rider())),
        "the horn must keep its cooldown");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void hornDoesNotCallWhenTheOptionIsOff(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);

    playHorn(helper, parked.rider());

    helper.assertFalse(parked.ghast().hasAttached(GhastAttachments.CALL), "horn must not call");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void callKeyIsIgnoredWhenTheOptionIsOn(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS.withCallWithHorn(true));

    GhastCalls.onCallKey(parked.rider(), helper.getLevel());

    helper.assertFalse(parked.ghast().hasAttached(GhastAttachments.CALL), "key must not call");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void callKeyCallsWhenTheOptionIsOff(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);

    GhastCalls.onCallKey(parked.rider(), helper.getLevel());

    helper.assertTrue(parked.ghast().hasAttached(GhastAttachments.CALL), "key must call");
    helper.succeed();
  }

  @GameTest(maxTicks = POTION_TICKS)
  public void splashPotionOfSpeedReachesTheGhast(GameTestHelper helper) {
    assertSplashGives(helper, Potions.SWIFTNESS, SPEED_I);
  }

  @GameTest(maxTicks = POTION_TICKS)
  public void strongSplashPotionOfSpeedReachesTheGhast(GameTestHelper helper) {
    assertSplashGives(helper, Potions.STRONG_SWIFTNESS, SPEED_II);
  }

  @GameTest(maxTicks = 20)
  public void speedAmplifierEndsWithTheEffect(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    HappyGhast ghast = parked.ghast();
    ghast.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_I));

    ghast.removeEffect(MobEffects.SPEED);

    helper.assertTrue(
        GlideRules.speedAmplifier(ghast, parked.rider(), false) == PotionFlightSpeeds.NO_EFFECT,
        "no effect must mean vanilla speed");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void beaconEffectOnTheRiderCountsOnlyWithItsOption(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    Player rider = parked.rider();
    HappyGhast ghast = parked.ghast();
    rider.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_II, true, true));

    helper.assertTrue(GlideRules.speedAmplifier(ghast, rider, true) == SPEED_II, "beacon counts");
    helper.assertTrue(
        GlideRules.speedAmplifier(ghast, rider, false) == PotionFlightSpeeds.NO_EFFECT,
        "beacon must not count without its option");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void withoutPotionsOnlyTheRidersBeaconCounts(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    Player rider = parked.rider();
    parked.ghast().addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_II));

    helper.assertTrue(
        GlideRules.beaconAmplifier(rider) == PotionFlightSpeeds.NO_EFFECT,
        "the ghast's own Speed must not count without potions");
    rider.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_I, true, true));
    helper.assertTrue(GlideRules.beaconAmplifier(rider) == SPEED_I, "beacon counts");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void potionTheRiderDrankDoesNotCount(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    Player rider = parked.rider();
    rider.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_II));

    helper.assertTrue(
        GlideRules.speedAmplifier(parked.ghast(), rider, true) == PotionFlightSpeeds.NO_EFFECT,
        "a potion on the rider is not a beacon");
    helper.succeed();
  }

  @GameTest(maxTicks = 20)
  public void strongestOfGhastAndBeaconWins(GameTestHelper helper) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    Player rider = parked.rider();
    parked.ghast().addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_I));
    rider.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, SPEED_II, true, true));

    helper.assertTrue(
        GlideRules.speedAmplifier(parked.ghast(), rider, true) == SPEED_II, "strongest wins");
    helper.succeed();
  }

  @GameTest(structure = WANDER_ARENA, maxTicks = WANDER_WATCH_TICKS + 20, skyAccess = true)
  public void wanderRoamsFarButWithinItsRadiusAndKeepsItsHeightAboveTheGround(
      GameTestHelper helper) {
    for (int x = RAISED_FROM_X; x < WANDER_ARENA_SIZE; x++) {
      for (int y = 0; y <= RAISED_TOP_LAYER; y++) {
        for (int z = 0; z < WANDER_ARENA_SIZE; z++) {
          helper.setBlock(x, y, z, Blocks.STONE);
        }
      }
    }
    Parked parked =
        parked(helper, WANDER_START, GlideSettings.DEFAULTS.withLeaveMode(LeaveMode.WANDER));
    HappyGhast ghast = parked.ghast();
    AnchorRest rest = ghast.getAttached(GhastAttachments.ANCHOR_REST);
    double aboveGround = aboveGround(helper, ghast);
    Vec3 origin = rest.origin();
    double[] farthest = {0.0};
    boolean[] restedHigher = {false};
    int[] movingTicks = {0};
    int[] facingHeadingTicks = {0};
    Vec3[] last = {ghast.position()};
    helper.onEachTick(
        () -> {
          Vec3 moved = ghast.position().subtract(last[0]);
          last[0] = ghast.position();
          if (moved.horizontalDistance() >= MOVING_PER_TICK) {
            movingTicks[0]++;
            float heading = (float) -Math.toDegrees(Math.atan2(moved.x, moved.z));
            if (Math.abs(Mth.wrapDegrees(heading - ghast.getYRot())) <= FACING_HEADING_DEGREES) {
              facingHeadingTicks[0]++;
            }
          }
          helper.assertTrue(
              helper
                  .getLevel()
                  .noBlockCollision(ghast, ghast.getBoundingBox().deflate(CONTACT_TOLERANCE)),
              "wandering ghast overlaps blocks at " + ghast.position());
          double distance = Math.hypot(ghast.getX() - origin.x, ghast.getZ() - origin.z);
          helper.assertTrue(
              distance <= WANDER_RADIUS + RADIUS_EPSILON, "wandered " + distance + " away");
          farthest[0] = Math.max(farthest[0], distance);
          if (ghast.getAttached(GhastAttachments.IDLE_DRIFT) instanceof IdleDriftPhase.Pause) {
            double height = aboveGround(helper, ghast);
            helper.assertTrue(
                Math.abs(height - aboveGround) <= HEIGHT_TOLERANCE,
                "rests " + height + " above ground, left " + aboveGround + " above it");
            restedHigher[0] |= ghast.getY() > origin.y + HEIGHT_TOLERANCE;
          }
        });
    helper.runAfterDelay(
        WANDER_WATCH_TICKS,
        () -> {
          helper.assertTrue(farthest[0] > NATURAL_RADIUS, "only went " + farthest[0] + " away");
          helper.assertTrue(restedHigher[0], "ghast never rested over the raised ground");
          helper.assertTrue(
              facingHeadingTicks[0] == movingTicks[0],
              "faced its heading " + facingHeadingTicks[0] + " of " + movingTicks[0] + " ticks");
          helper.succeed();
        });
  }

  @GameTest(maxTicks = 20)
  public void untiedGhastGoesBackToItsLeaveMode(GameTestHelper helper) {
    HappyGhast ghast =
        parked(helper, GlideSettings.DEFAULTS.withLeaveMode(LeaveMode.WANDER)).ghast();
    ghast.setLeashedTo(helper.spawn(EntityTypes.PIG, CALLER_POSITION), true);

    helper.runAfterDelay(
        LEASH_WATCH_TICKS,
        () -> {
          helper.assertFalse(GhastAnchors.isAnchored(ghast), "a leashed ghast is not anchored");
          ghast.removeLeash();
          helper.runAfterDelay(
              LEASH_WATCH_TICKS,
              () -> {
                helper.assertTrue(GhastAnchors.isAnchored(ghast), "untied ghast must anchor");
                helper.assertTrue(
                    ghast.getAttached(GhastAttachments.ANCHOR_REST).leaveMode() == LeaveMode.WANDER,
                    "untied ghast forgot its leave mode");
                helper.succeed();
              });
        });
  }

  private static double aboveGround(GameTestHelper helper, HappyGhast ghast) {
    return ghast.getY()
        - helper
            .getLevel()
            .getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ghast.getBlockX(), ghast.getBlockZ());
  }

  private static void assertSplashGives(
      GameTestHelper helper, Holder<Potion> potion, int amplifier) {
    Parked parked = parked(helper, GlideSettings.DEFAULTS);
    HappyGhast ghast = parked.ghast();
    Vec3 at = helper.absoluteVec(POTION_ABOVE_GHAST);
    ThrownSplashPotion thrown =
        new ThrownSplashPotion(
            helper.getLevel(),
            at.x,
            at.y,
            at.z,
            PotionContents.createItemStack(Items.SPLASH_POTION, potion));
    helper.getLevel().addFreshEntity(thrown);
    double flyingSpeed = ghast.getAttributeValue(Attributes.FLYING_SPEED);
    helper.succeedWhen(
        () -> {
          int found = GlideRules.speedAmplifier(ghast, parked.rider(), false);
          helper.assertTrue(found == amplifier, "ghast has Speed amplifier " + found);
          // Vanilla Speed must not add to the mod's own speeds.
          helper.assertTrue(
              ghast.getAttributeValue(Attributes.FLYING_SPEED) == flyingSpeed,
              "Speed changed the ghast's flying speed attribute");
        });
  }

  private static void playHorn(GameTestHelper helper, Player player) {
    Holder<Instrument> instrument =
        helper
            .getLevel()
            .registryAccess()
            .lookupOrThrow(Registries.INSTRUMENT)
            .getOrThrow(Instruments.PONDER_GOAT_HORN);
    player.setItemInHand(
        InteractionHand.MAIN_HAND, InstrumentItem.create(Items.GOAT_HORN, instrument));
    hornIn(player).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
  }

  private static ItemStack hornIn(Player player) {
    return player.getItemInHand(InteractionHand.MAIN_HAND);
  }

  /** A harnessed ghast its {@code settings} rider just left, with the rider beside it. */
  private static Parked parked(GameTestHelper helper, GlideSettings settings) {
    return parked(helper, GHAST_POSITION, settings);
  }

  private static Parked parked(GameTestHelper helper, Vec3 position, GlideSettings settings) {
    HappyGhast ghast = helper.spawn(EntityTypes.HAPPY_GHAST, position);
    ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.pick(DyeColor.WHITE)));
    Player rider = new MockRider(helper.getLevel());
    ServerGlideSessions.update(rider.getUUID(), settings);
    rider.startRiding(ghast, true, false);
    ghast.ejectPassengers();
    rider.setPos(helper.absoluteVec(CALLER_POSITION));
    return new Parked(ghast, rider);
  }

  private record Parked(HappyGhast ghast, Player rider) {}

  /** Survival mock player, as {@code GameTestHelper#makeMockPlayer}. */
  private static final class MockRider extends Player {
    private MockRider(Level level) {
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
  }
}
