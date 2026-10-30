package com.einsteinmods.ghastglide.core;

/**
 * When a called ghast has stopped getting anywhere. Every tick of its flight counts as progress
 * when it got {@link #MIN_PROGRESS} closer to its target than ever before, or {@link #MIN_PROGRESS}
 * higher than ever before (climbing over an obstacle moves it away from the target first, so a new
 * height also restarts the closest distance). A ghast that rises and falls back to the same spot
 * again and again makes neither. After {@link #GIVE_UP_TICKS} ticks in a row without progress
 * (boxed in, under a ceiling, the target inside terrain) the call gives up.
 */
public final class CallProgress {
  /** Blocks closer, or higher, that count as progress. */
  public static final double MIN_PROGRESS = 0.1;

  /**
   * 3 seconds: longer than turning around before flying (from facing away, thrust starts after ~8
   * ticks) and than the slow last braking steps of an arrival.
   */
  public static final int GIVE_UP_TICKS = 60;

  private CallProgress() {}

  /** True when {@code distance} beats the closest distance so far by {@link #MIN_PROGRESS}. */
  public static boolean isCloser(double distance, double closestDistance) {
    return distance <= closestDistance - MIN_PROGRESS;
  }

  /** True when {@code height} beats the highest so far by {@link #MIN_PROGRESS}. */
  public static boolean isHigher(double height, double peakHeight) {
    return height >= peakHeight + MIN_PROGRESS;
  }

  /** Ticks in a row without progress, after a tick that {@code progressed} or not. */
  public static int stalledTicks(boolean progressed, int stalledTicks) {
    return progressed ? 0 : stalledTicks + 1;
  }

  /** True once the ghast has gone {@link #GIVE_UP_TICKS} ticks in a row without progress. */
  public static boolean hasStalled(int stalledTicks) {
    return stalledTicks >= GIVE_UP_TICKS;
  }
}
