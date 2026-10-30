package com.einsteinmods.ghastglide.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CallProgressTest {
  private static final double FULL_THRUST = 1.0;
  private static final int MAX_TICKS = 10_000;
  private static final double START_HEIGHT = 64.0;

  private static final GlideSettings SETTINGS = GlideSettings.DEFAULTS;
  private static final double DRAG = CreativeFlightModel.drag(SETTINGS);
  private static final double TOP_SPEED = CreativeFlightModel.horizontalTopSpeed(SETTINGS, false);
  private static final double IMPULSE = CreativeFlightModel.impulse(TOP_SPEED, SETTINGS);

  // Bobbing at an unreachable target: blocked 3 blocks from it, climbs 2 blocks, falls back.
  private static final double BLOCKED_DISTANCE = 3.0;
  private static final double BOB_HEIGHT = 2.0;
  private static final double BOB_STEP = 0.25;

  @Test
  void closerOnlyByAtLeastMinimumProgress() {
    assertTrue(CallProgress.isCloser(5.0 - CallProgress.MIN_PROGRESS, 5.0));
    assertFalse(CallProgress.isCloser(5.0 - CallProgress.MIN_PROGRESS / 2.0, 5.0));
    assertTrue(CallProgress.isCloser(100.0, Double.POSITIVE_INFINITY), "first tick is progress");
  }

  @Test
  void higherOnlyByAtLeastMinimumProgress() {
    assertTrue(CallProgress.isHigher(START_HEIGHT + CallProgress.MIN_PROGRESS, START_HEIGHT));
    assertFalse(CallProgress.isHigher(START_HEIGHT + CallProgress.MIN_PROGRESS / 2, START_HEIGHT));
    assertFalse(CallProgress.isHigher(START_HEIGHT - 1.0, START_HEIGHT));
  }

  @Test
  void stalledTicksCountUpAndResetOnProgress() {
    assertEquals(1, CallProgress.stalledTicks(false, 0));
    assertEquals(0, CallProgress.stalledTicks(true, CallProgress.GIVE_UP_TICKS - 1));
    assertFalse(CallProgress.hasStalled(CallProgress.GIVE_UP_TICKS - 1));
    assertTrue(CallProgress.hasStalled(CallProgress.GIVE_UP_TICKS));
  }

  /** A free flight braked by the arrival ramp (slow last steps) must never give up. */
  @ParameterizedTest
  @ValueSource(doubles = {0.05, 0.3, 1.8, 6.0, 31.0, 150.0})
  void rampedFlightNeverStalls(double distance) {
    double remaining = distance;
    double closest = Double.POSITIVE_INFINITY;
    double speed = 0.0;
    int stalled = 0;
    for (int tick = 0; remaining > 0.0 && tick < MAX_TICKS; tick++) {
      boolean closer = CallProgress.isCloser(remaining, closest);
      closest = closer ? remaining : closest;
      stalled = CallProgress.stalledTicks(closer, stalled);
      assertFalse(CallProgress.hasStalled(stalled), "stalled at tick " + tick);
      double step = ArrivalRamp.step(speed, remaining, FULL_THRUST, IMPULSE);
      remaining -= step;
      speed = step * DRAG;
    }
    assertEquals(0.0, remaining, 1.0E-9);
  }

  /** Rising and falling back to the same blocked spot again and again must give up. */
  @Test
  void bobbingAtTheSameSpotStalls() {
    double closest = Double.POSITIVE_INFINITY;
    double peak = START_HEIGHT;
    int stalled = 0;
    double rise = 0.0;
    double direction = BOB_STEP;
    for (int tick = 0; tick < MAX_TICKS; tick++) {
      double height = START_HEIGHT + rise;
      double distance = Math.hypot(BLOCKED_DISTANCE, rise);
      boolean closer = CallProgress.isCloser(distance, closest);
      boolean higher = CallProgress.isHigher(height, peak);
      stalled = CallProgress.stalledTicks(closer || higher, stalled);
      if (CallProgress.hasStalled(stalled)) {
        return;
      }
      closest = closer || higher ? distance : closest;
      peak = higher ? height : peak;
      rise += direction;
      if (rise >= BOB_HEIGHT || rise <= 0.0) {
        direction = -direction;
      }
    }
    throw new AssertionError("bobbing never gave up");
  }
}
