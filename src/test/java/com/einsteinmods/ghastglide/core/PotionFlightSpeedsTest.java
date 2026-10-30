package com.einsteinmods.ghastglide.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PotionFlightSpeedsTest {
  private static final int SPEED_I = 0;
  private static final int SPEED_II = 1;
  private static final int SPEED_V = 4;
  private static final double LOW_CAP = 0.5;

  private static final GlideSettings REQUESTED =
      GlideSettings.DEFAULTS.withSpeedFromPotions(true).withBeaconCountsForSpeed(true);

  private static PotionFlightSpeeds speeds(ServerPolicy policy) {
    return PotionFlightSpeeds.of(REQUESTED, policy);
  }

  @Test
  void eachEffectFliesLikeItsPreset() {
    PotionFlightSpeeds speeds = speeds(ServerPolicy.UNRESTRICTED);

    assertSame(
        FlightPreset.VANILLA,
        FlightPreset.matching(speeds.forAmplifier(PotionFlightSpeeds.NO_EFFECT)));
    assertSame(FlightPreset.FAST, FlightPreset.matching(speeds.forAmplifier(SPEED_I)));
    assertSame(FlightPreset.CREATIVE, FlightPreset.matching(speeds.forAmplifier(SPEED_II)));
  }

  @Test
  void strongerEffectsStayAtTheTopSpeed() {
    PotionFlightSpeeds speeds = speeds(ServerPolicy.UNRESTRICTED);

    assertSame(speeds.speedTwoOrMore(), speeds.forAmplifier(SPEED_V));
  }

  @Test
  void aLowerServerCapWins() {
    ServerPolicy capped = new ServerPolicy(true, LOW_CAP, GlideSettings.DEFAULT_CALL_DISTANCE);
    GlideSettings fastest = speeds(capped).forAmplifier(SPEED_II);

    assertEquals(LOW_CAP, fastest.horizontalMultiplier());
    assertEquals(LOW_CAP, fastest.verticalMultiplier());
    assertTrue(
        fastest.horizontalMultiplier() * fastest.sprintMultiplier() <= LOW_CAP + 1.0E-9,
        "sprint must stay under the cap");
  }

  @Test
  void onlySpeedsChange() {
    GlideSettings resolved = speeds(ServerPolicy.UNRESTRICTED).forAmplifier(SPEED_I);

    assertTrue(resolved.speedFromPotions());
    assertTrue(resolved.beaconCountsForSpeed());
    assertEquals(REQUESTED.leaveMode(), resolved.leaveMode());
    assertEquals(REQUESTED.callDistance(), resolved.callDistance());
  }
}
