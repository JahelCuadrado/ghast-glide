package com.einsteinmods.ghastglide.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CallCruiseTest {
  private static final double GROUND = 64.0;
  private static final double WORLD_TOP = 316.0;
  private static final double CRUISE = GROUND + CallCruise.HEIGHT_ABOVE_GROUND;
  private static final double FAR = 200.0;
  private static final double EPSILON = 1.0E-9;

  @Test
  void callStartsAimingAboveTheGround() {
    assertEquals(CRUISE, CallCruise.startHeight(GROUND, GROUND, WORLD_TOP), EPSILON);
  }

  @Test
  void ghastAlreadyHigherKeepsItsHeightAtFirst() {
    double high = CRUISE + 50.0;

    assertEquals(high, CallCruise.startHeight(GROUND, high, WORLD_TOP), EPSILON);
  }

  @Test
  void cruiseNeverAimsAboveTheTopOfTheWorld() {
    double nearTop = WORLD_TOP - 5.0;

    assertEquals(WORLD_TOP, CallCruise.startHeight(nearTop, nearTop, WORLD_TOP), EPSILON);
    assertEquals(WORLD_TOP, CallCruise.nextHeight(WORLD_TOP, nearTop, WORLD_TOP), EPSILON);
  }

  @Test
  void steadyGroundKeepsTheCruiseHeight() {
    assertEquals(CRUISE, CallCruise.nextHeight(CRUISE, GROUND, WORLD_TOP), EPSILON);
  }

  @Test
  void aSingleTallColumnBarelyMovesTheCruiseHeight() {
    double treeTop = GROUND + 12.0;

    assertEquals(
        CRUISE + CallCruise.MAX_RISE_PER_TICK,
        CallCruise.nextHeight(CRUISE, treeTop, WORLD_TOP),
        EPSILON);
  }

  @Test
  void lowerGroundSinksTheCruiseHeightSlowly() {
    double valley = GROUND - 30.0;

    assertEquals(
        CRUISE - CallCruise.MAX_SINK_PER_TICK,
        CallCruise.nextHeight(CRUISE, valley, WORLD_TOP),
        EPSILON);
  }

  @Test
  void aimStaysAtCruiseHeightUntilTheDescent() {
    double start = CallCruise.LOOKAHEAD + CallCruise.DESCENT_DISTANCE;

    assertEquals(CRUISE, CallCruise.aimHeight(CRUISE, GROUND, FAR), EPSILON);
    assertEquals(CRUISE, CallCruise.aimHeight(CRUISE, GROUND, start), EPSILON);
  }

  @Test
  void descentIsAStraightLineDownToTheTarget() {
    double halfway = CallCruise.LOOKAHEAD + CallCruise.DESCENT_DISTANCE / 2.0;

    assertEquals((CRUISE + GROUND) / 2.0, CallCruise.aimHeight(CRUISE, GROUND, halfway), EPSILON);
    assertEquals(GROUND, CallCruise.aimHeight(CRUISE, GROUND, CallCruise.LOOKAHEAD), EPSILON);
  }

  @Test
  void callerAboveTheCruiseHeightIsClimbedToEarly() {
    double mountain = CRUISE + 40.0;

    assertEquals(mountain, CallCruise.aimHeight(CRUISE, mountain, FAR), EPSILON);
  }

  @Test
  void aimNeverLeavesTheRangeBetweenTargetAndCruise() {
    for (double distance = 0.0; distance < FAR; distance += 0.5) {
      double aim = CallCruise.aimHeight(CRUISE, GROUND, distance);

      assertTrue(aim >= GROUND - EPSILON && aim <= CRUISE + EPSILON, "aim " + aim);
    }
  }
}
