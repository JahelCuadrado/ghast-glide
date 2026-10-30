package com.einsteinmods.ghastglide.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PlayerPolicyResolverTest {
  private static final ServerPolicy RESTRICTIVE_FILE_POLICY =
      new ServerPolicy(false, 2.0, GlideSettings.DEFAULT_CALL_DISTANCE);

  @Test
  void singleplayerOwnerIsNeverLimited() {
    assertEquals(
        ServerPolicy.UNRESTRICTED, PlayerPolicyResolver.forPlayer(true, RESTRICTIVE_FILE_POLICY));
  }

  @Test
  void otherPlayersFollowFilePolicy() {
    assertEquals(
        RESTRICTIVE_FILE_POLICY, PlayerPolicyResolver.forPlayer(false, RESTRICTIVE_FILE_POLICY));
  }

  @Test
  void filePolicyIsSanitized() {
    ServerPolicy outOfRange =
        new ServerPolicy(true, Double.NaN, GlideSettings.DEFAULT_CALL_DISTANCE);

    assertEquals(outOfRange.sanitized(), PlayerPolicyResolver.forPlayer(false, outOfRange));
  }

  @Test
  void unrestrictedCallDistanceIsTheSliderMaximum() {
    assertEquals(GlideSettings.MAX_CALL_DISTANCE, ServerPolicy.UNRESTRICTED.maxCallDistance());
  }

  @Test
  void dedicatedDefaultCallDistanceIsTheFormerFixedDistance() {
    assertEquals(
        GlideSettings.DEFAULT_CALL_DISTANCE, ServerPolicy.DEDICATED_DEFAULTS.maxCallDistance());
  }

  @Test
  void policyCallDistanceIsClampedToTheSliderRange() {
    assertEquals(
        GlideSettings.MAX_CALL_DISTANCE,
        new ServerPolicy(true, 15.0, 5000.0).sanitized().maxCallDistance());
    assertEquals(
        GlideSettings.MIN_CALL_DISTANCE,
        new ServerPolicy(true, 15.0, 1.0).sanitized().maxCallDistance());
    assertEquals(
        ServerPolicy.DEDICATED_DEFAULTS.maxCallDistance(),
        new ServerPolicy(true, 15.0, Double.NaN).sanitized().maxCallDistance());
  }
}
