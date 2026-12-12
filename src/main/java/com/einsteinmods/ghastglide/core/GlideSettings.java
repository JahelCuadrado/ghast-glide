package com.einsteinmods.ghastglide.core;

/**
 * Per-player flight settings.
 *
 * @param horizontalMultiplier multiplier over creative horizontal top speed
 * @param verticalMultiplier multiplier over creative vertical top speed
 * @param sprintMultiplier horizontal top speed factor while sprinting (creative uses 2.0)
 * @param accelerationSeconds seconds needed to reach 90% of top speed (and to lose 90% of it)
 * @param noclipEnabled whether the ghast ignores block collisions
 * @param leaveMode what a ghast this player dismounts (or calls) does once left
 * @param controlScheme how the player flies: the mod's controls or vanilla's (speeds unused then)
 * @param hangBoatWithClick whether using a boat on the ridden ghast hangs it below with a lead
 * @param buildThroughGhast whether the ridden ghast (and its other passengers) never obstruct the
 *     blocks this player places while riding it
 * @param mineAtNormalSpeed whether this player mines at ground speed while riding a ghast (vanilla
 *     divides mining speed by 5 off the ground, and passengers are never on the ground)
 * @param passThroughEntities whether the ghast this player flies neither collides with nor pushes
 *     other entities (boats, mobs, other ghasts)
 * @param callDistance farthest distance, in blocks, from which this player's last-ridden ghast
 *     answers a call (the server policy may lower it)
 * @param callWithHorn whether any goat horn this player plays calls their ghast, instead of the
 *     call key
 * @param speedFromPotions whether the ghast this player flies takes its speeds from the Speed
 *     effect on it instead of the speed fields above (see {@link PotionFlightSpeeds})
 * @param beaconCountsForSpeed whether a beacon's Speed effect on this player counts: with {@code
 *     speedFromPotions} like one on the ghast, without it only to raise the speeds above (see
 *     {@link PotionFlightSpeeds#of})
 * @param removeTankControls whether, with the mod's controls on a server with the mod, the ghast
 *     this player flies faces where they look at once and speeds up and slows down like creative
 *     flight (same top speeds; {@code accelerationSeconds} unused then)
 * @param ignoreNaturalForces whether the ghast this player flies (either control scheme) is not
 *     pushed by water or lava currents, bubble columns, explosions or wind charges, nor slowed by
 *     cobwebs, powder snow or sweet berry bushes
 * @param passThroughBlocksWhenCalled whether this player's called ghast flies straight through
 *     blocks, always stopping at a free spot near them (only where the server policy allows noclip)
 */
public record GlideSettings(
    double horizontalMultiplier,
    double verticalMultiplier,
    double sprintMultiplier,
    double accelerationSeconds,
    boolean noclipEnabled,
    LeaveMode leaveMode,
    ControlScheme controlScheme,
    boolean hangBoatWithClick,
    boolean buildThroughGhast,
    boolean mineAtNormalSpeed,
    boolean passThroughEntities,
    double callDistance,
    boolean callWithHorn,
    boolean speedFromPotions,
    boolean beaconCountsForSpeed,
    boolean removeTankControls,
    boolean ignoreNaturalForces,
    boolean passThroughBlocksWhenCalled) {

  public static final double MIN_SPEED_MULTIPLIER = 0.1;
  public static final double MAX_SPEED_MULTIPLIER = 10.0;
  public static final double MIN_SPRINT_MULTIPLIER = 1.0;
  public static final double MAX_SPRINT_MULTIPLIER = 5.0;
  public static final double MIN_ACCELERATION_SECONDS = 0.1;
  public static final double MAX_ACCELERATION_SECONDS = 4.0;

  /** Default horizontal top speed: safe while elytra-flying players stay chunk-loaded. */
  public static final double DEFAULT_HORIZONTAL_BLOCKS_PER_SECOND = 6.0;

  /** {@code 6 / 10.11 ≈ 0.5934}: creative top speed is {@code 0.05 * 0.91 / 0.09} blocks/tick. */
  public static final double DEFAULT_HORIZONTAL_MULTIPLIER =
      DEFAULT_HORIZONTAL_BLOCKS_PER_SECOND
          / CreativeFlightModel.CREATIVE_HORIZONTAL_BLOCKS_PER_SECOND;

  /** Sprint reaches {@code 6 * 1.5 = 9} blocks/s with the default horizontal multiplier. */
  public static final double DEFAULT_SPRINT_MULTIPLIER = 1.5;

  public static final double DEFAULT_ACCELERATION_SECONDS = 2.0;

  public static final double MIN_CALL_DISTANCE = 16.0;
  public static final double MAX_CALL_DISTANCE = 512.0;

  /** The fixed call distance before it was configurable: existing players keep it. */
  public static final double DEFAULT_CALL_DISTANCE = 100.0;

  public static final GlideSettings DEFAULTS =
      new GlideSettings(
          DEFAULT_HORIZONTAL_MULTIPLIER,
          1.0,
          DEFAULT_SPRINT_MULTIPLIER,
          DEFAULT_ACCELERATION_SECONDS,
          true,
          LeaveMode.DEFAULT,
          ControlScheme.DEFAULT,
          true,
          false,
          true,
          true,
          DEFAULT_CALL_DISTANCE,
          false,
          false,
          false,
          false,
          false,
          false);

  /**
   * Returns a copy with every value forced into its allowed range (NaN falls back to default). A
   * non-positive acceleration also falls back to default: files written before the field existed
   * deserialize it as 0. A missing leave mode or control scheme becomes the default.
   */
  public GlideSettings sanitized() {
    return new GlideSettings(
        clamp(
            horizontalMultiplier,
            MIN_SPEED_MULTIPLIER,
            MAX_SPEED_MULTIPLIER,
            DEFAULTS.horizontalMultiplier),
        clamp(
            verticalMultiplier,
            MIN_SPEED_MULTIPLIER,
            MAX_SPEED_MULTIPLIER,
            DEFAULTS.verticalMultiplier),
        clamp(
            sprintMultiplier,
            MIN_SPRINT_MULTIPLIER,
            MAX_SPRINT_MULTIPLIER,
            DEFAULTS.sprintMultiplier),
        accelerationSeconds > 0.0
            ? clamp(
                accelerationSeconds,
                MIN_ACCELERATION_SECONDS,
                MAX_ACCELERATION_SECONDS,
                DEFAULTS.accelerationSeconds)
            : DEFAULTS.accelerationSeconds,
        noclipEnabled,
        leaveMode == null ? LeaveMode.DEFAULT : leaveMode,
        controlScheme == null ? ControlScheme.DEFAULT : controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        clamp(callDistance, MIN_CALL_DISTANCE, MAX_CALL_DISTANCE, DEFAULTS.callDistance),
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withNoclipEnabled(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        enabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withLeaveMode(LeaveMode mode) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        mode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withControlScheme(ControlScheme scheme) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        scheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withHangBoatWithClick(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        enabled,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withBuildThroughGhast(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        enabled,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withMineAtNormalSpeed(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        enabled,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withPassThroughEntities(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        enabled,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withCallDistance(double distance) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        distance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withCallWithHorn(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        enabled,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withSpeedFromPotions(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        enabled,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withBeaconCountsForSpeed(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        enabled,
        removeTankControls,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withRemoveTankControls(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        enabled,
        ignoreNaturalForces,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withIgnoreNaturalForces(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        enabled,
        passThroughBlocksWhenCalled);
  }

  public GlideSettings withPassThroughBlocksWhenCalled(boolean enabled) {
    return new GlideSettings(
        horizontalMultiplier,
        verticalMultiplier,
        sprintMultiplier,
        accelerationSeconds,
        noclipEnabled,
        leaveMode,
        controlScheme,
        hangBoatWithClick,
        buildThroughGhast,
        mineAtNormalSpeed,
        passThroughEntities,
        callDistance,
        callWithHorn,
        speedFromPotions,
        beaconCountsForSpeed,
        removeTankControls,
        ignoreNaturalForces,
        enabled);
  }

  static double clamp(double value, double min, double max, double fallback) {
    if (Double.isNaN(value)) {
      return fallback;
    }
    return Math.clamp(value, min, max);
  }
}
