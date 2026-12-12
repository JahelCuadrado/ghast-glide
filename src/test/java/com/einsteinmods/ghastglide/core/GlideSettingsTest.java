package com.einsteinmods.ghastglide.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GlideSettingsTest {

  @Test
  void sanitizedClampsOutOfRangeValuesAndReplacesNan() {
    GlideSettings result =
        new GlideSettings(
                50.0,
                -3.0,
                Double.NaN,
                99.0,
                true,
                LeaveMode.NATURAL,
                ControlScheme.MOD,
                true,
                false,
                true,
                true,
                GlideSettings.DEFAULT_CALL_DISTANCE,
                false,
                false,
                false,
                false,
                false,
                false)
            .sanitized();

    assertEquals(GlideSettings.MAX_SPEED_MULTIPLIER, result.horizontalMultiplier());
    assertEquals(GlideSettings.MIN_SPEED_MULTIPLIER, result.verticalMultiplier());
    assertEquals(GlideSettings.DEFAULTS.sprintMultiplier(), result.sprintMultiplier());
    assertEquals(GlideSettings.MAX_ACCELERATION_SECONDS, result.accelerationSeconds());
  }

  @Test
  void missingOrInvalidAccelerationFallsBackToDefault() {
    for (double invalid : new double[] {0.0, -1.0, Double.NaN}) {
      GlideSettings result =
          new GlideSettings(
                  1.0,
                  1.0,
                  1.0,
                  invalid,
                  true,
                  LeaveMode.NATURAL,
                  ControlScheme.MOD,
                  true,
                  false,
                  true,
                  true,
                  GlideSettings.DEFAULT_CALL_DISTANCE,
                  false,
                  false,
                  false,
                  false,
                  false,
                  false)
              .sanitized();

      assertEquals(GlideSettings.DEFAULT_ACCELERATION_SECONDS, result.accelerationSeconds());
    }
  }

  @Test
  void
      defaultsAreRecommendedWithPassThroughNaturalLeaveModeBoatHangingNormalMiningAndEntityPassing() {
    assertSame(FlightPreset.RECOMMENDED, FlightPreset.matching(GlideSettings.DEFAULTS));
    assertTrue(GlideSettings.DEFAULTS.noclipEnabled());
    assertSame(LeaveMode.NATURAL, GlideSettings.DEFAULTS.leaveMode());
    assertTrue(GlideSettings.DEFAULTS.hangBoatWithClick());
    assertFalse(GlideSettings.DEFAULTS.buildThroughGhast());
    assertTrue(GlideSettings.DEFAULTS.mineAtNormalSpeed());
    assertTrue(GlideSettings.DEFAULTS.passThroughEntities());
  }

  @Test
  void removeTankControlsIsOffByDefaultAndSurvivesSanitizing() {
    assertFalse(GlideSettings.DEFAULTS.removeTankControls());
    assertTrue(
        GlideSettings.DEFAULTS.withRemoveTankControls(true).sanitized().removeTankControls());
  }

  @Test
  void ignoreNaturalForcesIsOffByDefaultAndSurvivesSanitizing() {
    assertFalse(GlideSettings.DEFAULTS.ignoreNaturalForces());
    assertTrue(
        GlideSettings.DEFAULTS.withIgnoreNaturalForces(true).sanitized().ignoreNaturalForces());
  }

  @Test
  void passThroughBlocksWhenCalledIsOffByDefaultAndSurvivesSanitizing() {
    assertFalse(GlideSettings.DEFAULTS.passThroughBlocksWhenCalled());
    assertTrue(
        GlideSettings.DEFAULTS
            .withPassThroughBlocksWhenCalled(true)
            .sanitized()
            .passThroughBlocksWhenCalled());
  }

  @Test
  void leaveModeSurvivesSanitizingAndMissingOneBecomesDefault() {
    for (LeaveMode mode : LeaveMode.values()) {
      assertSame(mode, GlideSettings.DEFAULTS.withLeaveMode(mode).sanitized().leaveMode());
    }
    assertSame(
        LeaveMode.DEFAULT, GlideSettings.DEFAULTS.withLeaveMode(null).sanitized().leaveMode());
  }

  @Test
  void controlSchemeSurvivesSanitizingAndMissingOneBecomesModControls() {
    assertSame(ControlScheme.MOD, GlideSettings.DEFAULTS.controlScheme());
    for (ControlScheme scheme : ControlScheme.values()) {
      assertSame(
          scheme, GlideSettings.DEFAULTS.withControlScheme(scheme).sanitized().controlScheme());
    }
    assertSame(
        ControlScheme.MOD,
        GlideSettings.DEFAULTS.withControlScheme(null).sanitized().controlScheme());
  }

  @Test
  void tooShortAccelerationIsClampedToMinimum() {
    GlideSettings result =
        new GlideSettings(
                1.0,
                1.0,
                1.0,
                0.01,
                true,
                LeaveMode.NATURAL,
                ControlScheme.MOD,
                true,
                false,
                true,
                true,
                GlideSettings.DEFAULT_CALL_DISTANCE,
                false,
                false,
                false,
                false,
                false,
                false)
            .sanitized();

    assertEquals(GlideSettings.MIN_ACCELERATION_SECONDS, result.accelerationSeconds());
  }

  @Test
  void callDistanceIsClampedToItsRangeAndNanFallsBackToDefault() {
    assertEquals(
        GlideSettings.MIN_CALL_DISTANCE,
        GlideSettings.DEFAULTS.withCallDistance(1.0).sanitized().callDistance());
    assertEquals(
        GlideSettings.MAX_CALL_DISTANCE,
        GlideSettings.DEFAULTS.withCallDistance(5000.0).sanitized().callDistance());
    assertEquals(
        GlideSettings.DEFAULT_CALL_DISTANCE,
        GlideSettings.DEFAULTS.withCallDistance(Double.NaN).sanitized().callDistance());
    assertEquals(GlideSettings.DEFAULT_CALL_DISTANCE, GlideSettings.DEFAULTS.callDistance());
  }
}
