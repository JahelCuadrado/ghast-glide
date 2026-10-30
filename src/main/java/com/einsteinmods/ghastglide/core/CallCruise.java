package com.einsteinmods.ghastglide.core;

/**
 * Height profile of a call: instead of hugging the ground, a called ghast aims {@link
 * #HEIGHT_ABOVE_GROUND} blocks above it, follows the terrain and glides down over the last {@link
 * #DESCENT_DISTANCE} blocks before its stop point. Heights are world Y of the ghast's feet.
 *
 * <p>The cruise height moves at most {@link #MAX_RISE_PER_TICK} up or {@link #MAX_SINK_PER_TICK}
 * down per tick, so one tree trunk or a small hill does not make the ghast bob; steeper ground is
 * the job of the call's normal climb over obstacles.
 */
public final class CallCruise {
  /** Cruise height over the ground: well above trees and houses, still in view of the caller. */
  public static final double HEIGHT_ABOVE_GROUND = 20.0;

  /** Horizontal distance the descent takes: a glide of about 30 degrees from cruise height. */
  public static final double DESCENT_DISTANCE = 32.0;

  /**
   * How far ahead the ghast aims. Short enough to reach cruise height early in the flight, long
   * enough that its arrival braking ({@code ArrivalRamp}, under 3 blocks at call speed) never
   * starts while it still aims ahead of itself.
   */
  public static final double LOOKAHEAD = 8.0;

  /** 3 blocks/s, half the call speed: follows a 1-in-2 slope. */
  static final double MAX_RISE_PER_TICK = 0.15;

  /** 2 blocks/s. */
  static final double MAX_SINK_PER_TICK = 0.1;

  private CallCruise() {}

  /**
   * Cruise height when a call starts: {@link #HEIGHT_ABOVE_GROUND} over {@code groundY}, or the
   * ghast's own height when it is already higher, from where it then sinks slowly. Never above
   * {@code highestY}, the highest feet height the ghast fits at.
   */
  public static double startHeight(double groundY, double ghastY, double highestY) {
    return Math.min(Math.max(groundY + HEIGHT_ABOVE_GROUND, ghastY), highestY);
  }

  /** The cruise height one tick after {@code cruiseY}, over ground at {@code groundY}. */
  public static double nextHeight(double cruiseY, double groundY, double highestY) {
    double wanted = Math.min(groundY + HEIGHT_ABOVE_GROUND, highestY);
    return cruiseY + Math.clamp(wanted - cruiseY, -MAX_SINK_PER_TICK, MAX_RISE_PER_TICK);
  }

  /**
   * Height to aim at, {@link #LOOKAHEAD} blocks ahead of a ghast {@code horizontalDistance} blocks
   * from its stop point at {@code targetY}: cruise height (never below the target, so a caller on a
   * mountain is climbed to early) until the descent, then a straight line down to the target.
   * Within {@link #LOOKAHEAD} of the stop point it is the target itself.
   */
  public static double aimHeight(double cruiseY, double targetY, double horizontalDistance) {
    double cruise = Math.max(cruiseY, targetY);
    double remaining = Math.max(0.0, horizontalDistance - LOOKAHEAD);
    if (remaining >= DESCENT_DISTANCE) {
      return cruise;
    }
    return targetY + (cruise - targetY) * remaining / DESCENT_DISTANCE;
  }
}
