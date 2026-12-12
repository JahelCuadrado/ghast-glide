package com.einsteinmods.ghastglide.core;

/** Combines a player's requested settings with the server policy. Pure and side-agnostic. */
public final class SettingsResolver {
  private SettingsResolver() {}

  /**
   * The settings a client flies with on a server without the mod: options that change the vehicle's
   * own movement on the client but that the vanilla server would not apply are off. The server
   * replays every vehicle move with its own rules ({@code
   * ServerGamePacketListenerImpl#handleMoveVehicle}) and snaps the ghast back on mismatch, e.g. a
   * cobweb the client ignored slows the replay to a quarter. ("Remove tank controls" is ignored
   * there by pitch-steered flight itself.)
   */
  public static GlideSettings withoutServerMod(GlideSettings requested) {
    return requested.withIgnoreNaturalForces(false);
  }

  public static GlideSettings effective(GlideSettings requested, ServerPolicy policy) {
    GlideSettings settings = requested.sanitized();
    ServerPolicy limits = policy.sanitized();
    double cap = limits.maxSpeedMultiplier();
    double horizontal = Math.min(settings.horizontalMultiplier(), cap);
    double sprint =
        Math.max(
            GlideSettings.MIN_SPRINT_MULTIPLIER,
            Math.min(settings.sprintMultiplier(), cap / horizontal));
    double vertical = Math.min(settings.verticalMultiplier(), cap);
    // Acceleration only changes how fast top speed is reached, never the top speed: not capped.
    return new GlideSettings(
        horizontal,
        vertical,
        sprint,
        settings.accelerationSeconds(),
        settings.noclipEnabled() && limits.allowNoclip(),
        settings.leaveMode(),
        settings.controlScheme(),
        settings.hangBoatWithClick(),
        settings.buildThroughGhast(),
        settings.mineAtNormalSpeed(),
        settings.passThroughEntities(),
        Math.min(settings.callDistance(), limits.maxCallDistance()),
        settings.callWithHorn(),
        settings.speedFromPotions(),
        settings.beaconCountsForSpeed(),
        settings.removeTankControls(),
        settings.ignoreNaturalForces(),
        settings.passThroughBlocksWhenCalled() && limits.allowNoclip());
  }
}
