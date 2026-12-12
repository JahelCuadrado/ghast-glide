package com.einsteinmods.ghastglide.glide;

import com.einsteinmods.ghastglide.anchor.GhastAnchors;
import com.einsteinmods.ghastglide.anchor.GhastCalls;
import com.einsteinmods.ghastglide.core.ControlScheme;
import com.einsteinmods.ghastglide.core.FlightInput;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.PotionFlightSpeeds;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Single entry point that mixins use to decide whether glide applies, on either logical side. */
public final class GlideRules {
  private static volatile ClientGlideBridge clientBridge = ClientGlideBridge.NONE;

  private GlideRules() {}

  public static void installClientBridge(ClientGlideBridge bridge) {
    clientBridge = bridge;
  }

  /** Effective settings of the player flying {@code ghast}, or null if glide does not apply. */
  public static @Nullable GlideSettings activeSettings(HappyGhast ghast) {
    return ghast.getControllingPassenger() instanceof Player rider ? settingsFor(rider) : null;
  }

  public static @Nullable GlideSettings settingsFor(Player rider) {
    return rider.level().isClientSide()
        ? clientBridge.effectiveSettings(rider)
        : ServerGlideSessions.get(rider);
  }

  /**
   * The settings {@code rider} flies {@code ghast} with this tick: {@code settings}, or with "Speed
   * from potions" the speeds of the Speed effect in force, or with only "beacon too" the faster of
   * {@code settings} and the speeds of a beacon's Speed on {@code rider}. Controlling client only,
   * like the flight itself; vanilla sends the rider the effects of their vehicle ({@code
   * ServerPlayer#startRiding}, {@code LivingEntity#sendEffectToPassengers}). Cost: two boolean
   * tests, plus one or two effect lookups per tick for a ghast flown with either option on; the
   * sets are precomputed ({@link PotionFlightSpeeds#of}), so nothing is allocated or compared.
   */
  public static GlideSettings flightSettings(
      HappyGhast ghast, Player rider, GlideSettings settings) {
    boolean fromPotions = settings.speedFromPotions();
    if (!fromPotions && !settings.beaconCountsForSpeed()) {
      return settings;
    }
    PotionFlightSpeeds speeds = clientBridge.potionSpeeds(rider);
    if (speeds == null) {
      return settings;
    }
    return speeds.forAmplifier(
        fromPotions
            ? speedAmplifier(ghast, rider, settings.beaconCountsForSpeed())
            : beaconAmplifier(rider));
  }

  /**
   * Strongest Speed amplifier that counts, or {@link PotionFlightSpeeds#NO_EFFECT}: the effect on
   * {@code ghast} and, with {@code beaconCounts}, a beacon's on {@code rider} ({@link
   * #beaconAmplifier}). Vanilla Speed itself never changes how a Happy Ghast flies: it only
   * modifies {@code MOVEMENT_SPEED}, and {@code HappyGhast#travel} reads {@code FLYING_SPEED}.
   */
  public static int speedAmplifier(HappyGhast ghast, Player rider, boolean beaconCounts) {
    MobEffectInstance onGhast = ghast.getEffect(MobEffects.SPEED);
    int amplifier = onGhast == null ? PotionFlightSpeeds.NO_EFFECT : onGhast.getAmplifier();
    return beaconCounts ? Math.max(amplifier, beaconAmplifier(rider)) : amplifier;
  }

  /**
   * Amplifier of a beacon's Speed on {@code rider}, or {@link PotionFlightSpeeds#NO_EFFECT}.
   * Vanilla beacons only affect players, with ambient effects ({@code
   * BeaconBlockEntity#applyEffects}), which is how they are told from a potion the rider drank.
   */
  public static int beaconAmplifier(Player rider) {
    MobEffectInstance onRider = rider.getEffect(MobEffects.SPEED);
    return onRider != null && onRider.isAmbient()
        ? onRider.getAmplifier()
        : PotionFlightSpeeds.NO_EFFECT;
  }

  /**
   * Gliding with noclip, getting unstuck after a dismount or before a call, or flying a call with
   * "Pass through blocks when called" (the last two server only). Otherwise a call collides,
   * whatever the caller's glide noclip setting. A flown ghast only reads its pilot's setting (it is
   * never anchored); an unridden one pays two attachment lookups.
   */
  public static boolean isNoclipActive(HappyGhast ghast) {
    GlideSettings settings = activeSettings(ghast);
    if (settings != null) {
      return settings.noclipEnabled();
    }
    return GhastAnchors.isGettingUnstuck(ghast) || GhastCalls.isNoclipCall(ghast);
  }

  /**
   * True when {@code rider} is flying a ghast with glide and the mod's controls, so sneak means
   * "descend". With {@link ControlScheme#VANILLA} sneak dismounts as in vanilla.
   */
  public static boolean isGliding(Player rider) {
    GlideSettings settings = pilotSettings(rider);
    return settings != null && usesModControls(settings);
  }

  /** True when {@code rider} flies a ghast with glide, whatever the control scheme. */
  public static boolean isPiloting(Player rider) {
    return pilotSettings(rider) != null;
  }

  /**
   * True when {@code settings} replace vanilla flight with the mod's ({@code HappyGhast#travel}).
   */
  public static boolean usesModControls(GlideSettings settings) {
    return settings.controlScheme() == ControlScheme.MOD;
  }

  /**
   * True when {@code rider} flies with "Remove tank controls" in effect: the mod's controls on a
   * server with the mod. Pitch-steered flight (servers without the mod) keeps vanilla's turn, since
   * the server turns the ghast at its own rate and would correct a faster client turn in jumps.
   */
  public static boolean usesCreativeHandling(Player rider, GlideSettings settings) {
    return settings.removeTankControls() && usesModControls(settings) && !pitchSteering(rider);
  }

  private static @Nullable GlideSettings pilotSettings(Player rider) {
    Entity vehicle = rider.getVehicle();
    return vehicle instanceof HappyGhast ghast && ghast.getControllingPassenger() == rider
        ? settingsFor(rider)
        : null;
  }

  /**
   * True when {@code player} rides a Happy Ghast (as pilot or passenger) and asked to mine at
   * normal speed. Both sides read the player's own effective settings: the server decides how long
   * a block takes ({@code ServerPlayerGameMode}), the client only predicts the crack animation.
   */
  public static boolean minesAtGroundSpeed(Player player) {
    if (!(player.getVehicle() instanceof HappyGhast)) {
      return false;
    }
    GlideSettings settings = settingsFor(player);
    return settings != null && settings.mineAtNormalSpeed();
  }

  /**
   * True when a player flies {@code ghast} with "Pass through entities" on: it then neither
   * collides with nor pushes other entities. Both sides must agree, as for noclip: the server
   * replays every vehicle move ({@code ServerGamePacketListenerImpl#handleMoveVehicle}).
   */
  public static boolean passesThroughEntities(HappyGhast ghast) {
    GlideSettings settings = activeSettings(ghast);
    return settings != null && settings.passThroughEntities();
  }

  /**
   * True when a player flies {@code ghast} with "Unaffected by the elements" on (either control
   * scheme): currents, bubble columns, explosion pushes and cobweb-like slowdowns then leave it
   * alone. Unridden ghasts stay vanilla. Both sides must agree, as for {@link
   * #passesThroughEntities}: the server replays every vehicle move. Cheapest check first: an
   * unridden ghast pays one passenger-list test.
   */
  public static boolean ignoresNaturalForces(HappyGhast ghast) {
    if (!ghast.isVehicle()) {
      return false;
    }
    GlideSettings settings = activeSettings(ghast);
    return settings != null && settings.ignoreNaturalForces();
  }

  public static FlightInput input(Player rider) {
    return clientBridge.input(rider);
  }

  public static boolean pitchSteering(Player rider) {
    return clientBridge.pitchSteering(rider);
  }
}
