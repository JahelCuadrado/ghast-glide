package com.einsteinmods.ghastglide.anchor;

import com.einsteinmods.ghastglide.core.CallProgress;
import com.einsteinmods.ghastglide.core.LeaveMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An ongoing call: the ghast flies to {@code caller}. {@code leaveMode} is the caller's effective
 * setting when the call started (it applies once the ghast arrives); {@code alreadyNear} means the
 * ghast is already near the caller (when the call started, or when it stopped getting anywhere
 * beside them), so it only turns to face them; {@code speed} is the flight speed left after last
 * tick's drag.
 *
 * <p>Obstacles ({@link CallProgress}): {@code blockedSideways} is set when the last move was
 * blocked horizontally, so the ghast climbs; {@code blockedVertically} when it was blocked above or
 * below, so the ghast flies level; {@code closestDistance} is the closest it has been to its target
 * since it last reached a new height; {@code peakHeight} is the highest Y it has reached; {@code
 * stalledTicks} counts ticks in a row without progress; {@code cruiseY} is the height it wants to
 * fly at ({@link com.einsteinmods.ghastglide.core.CallCruise}).
 *
 * <p>Through blocks: {@code passesThroughBlocks} is the caller's effective "Pass through blocks
 * when called" when the call started (the obstacle fields are then unused); {@code stopSpot} is
 * where it stops, null until the last stretch of the flight; {@code stopSpotFree} whether that is a
 * free spot near the caller ({@link FreeSpots#nearStop}) or, none being free, where it goes back
 * to; {@code stopSpotCallerBlock} is the caller's block ({@code BlockPos#asLong}) it was found for;
 * {@code stopSpotSearchedAt} the {@code remainingTicks} when it was searched; {@code trail} the
 * last free spot passed, where it goes back to when none near the caller is free (one mutable
 * instance shared by every copy of the call).
 */
public record GhastCall(
    Player caller,
    LeaveMode leaveMode,
    boolean alreadyNear,
    int remainingTicks,
    double speed,
    boolean blockedSideways,
    boolean blockedVertically,
    double closestDistance,
    double peakHeight,
    int stalledTicks,
    double cruiseY,
    boolean passesThroughBlocks,
    @Nullable Vec3 stopSpot,
    boolean stopSpotFree,
    long stopSpotCallerBlock,
    int stopSpotSearchedAt,
    @Nullable FreeTrail trail) {
  /** A call that has not moved yet: at rest, no climb, no progress measured, no stop spot. */
  static GhastCall started(
      Player caller,
      LeaveMode leaveMode,
      boolean alreadyNear,
      int timeoutTicks,
      double height,
      double cruiseY,
      boolean passesThroughBlocks) {
    return new GhastCall(
        caller,
        leaveMode,
        alreadyNear,
        timeoutTicks,
        GhastMotion.AT_REST,
        false,
        false,
        Double.POSITIVE_INFINITY,
        height,
        0,
        cruiseY,
        passesThroughBlocks,
        null,
        false,
        0L,
        0,
        passesThroughBlocks ? new FreeTrail() : null);
  }

  /** One tick later without flying (waiting to get unstuck, or turning on arrival). */
  GhastCall waited() {
    return new GhastCall(
        caller,
        leaveMode,
        alreadyNear,
        remainingTicks - 1,
        GhastMotion.AT_REST,
        blockedSideways,
        blockedVertically,
        closestDistance,
        peakHeight,
        stalledTicks,
        cruiseY,
        passesThroughBlocks,
        stopSpot,
        stopSpotFree,
        stopSpotCallerBlock,
        stopSpotSearchedAt,
        trail);
  }

  /** Stopped beside the caller: from now on it only turns to face them, then arrives. */
  GhastCall stoppedNear() {
    return new GhastCall(
        caller,
        leaveMode,
        true,
        remainingTicks,
        GhastMotion.AT_REST,
        false,
        false,
        closestDistance,
        peakHeight,
        0,
        cruiseY,
        passesThroughBlocks,
        stopSpot,
        stopSpotFree,
        stopSpotCallerBlock,
        stopSpotSearchedAt,
        trail);
  }

  /** One flight tick later. */
  GhastCall advanced(
      double nextSpeed,
      boolean nextBlockedSideways,
      boolean nextBlockedVertically,
      double nextClosestDistance,
      double nextPeakHeight,
      int nextStalledTicks,
      double nextCruiseY) {
    return new GhastCall(
        caller,
        leaveMode,
        alreadyNear,
        remainingTicks - 1,
        nextSpeed,
        nextBlockedSideways,
        nextBlockedVertically,
        nextClosestDistance,
        nextPeakHeight,
        nextStalledTicks,
        nextCruiseY,
        passesThroughBlocks,
        stopSpot,
        stopSpotFree,
        stopSpotCallerBlock,
        stopSpotSearchedAt,
        trail);
  }

  /** One flight tick through blocks later: only the speed changes. */
  GhastCall flownThroughBlocks(double nextSpeed) {
    return new GhastCall(
        caller,
        leaveMode,
        alreadyNear,
        remainingTicks - 1,
        nextSpeed,
        blockedSideways,
        blockedVertically,
        closestDistance,
        peakHeight,
        stalledTicks,
        cruiseY,
        passesThroughBlocks,
        stopSpot,
        stopSpotFree,
        stopSpotCallerBlock,
        stopSpotSearchedAt,
        trail);
  }

  /**
   * The same call stopping at {@code spot} (null: not chosen yet), found for the caller standing in
   * {@code callerBlock}.
   */
  GhastCall withStopSpot(@Nullable Vec3 spot, boolean free, long callerBlock) {
    return new GhastCall(
        caller,
        leaveMode,
        alreadyNear,
        remainingTicks,
        speed,
        blockedSideways,
        blockedVertically,
        closestDistance,
        peakHeight,
        stalledTicks,
        cruiseY,
        passesThroughBlocks,
        spot,
        free,
        callerBlock,
        remainingTicks,
        trail);
  }
}
