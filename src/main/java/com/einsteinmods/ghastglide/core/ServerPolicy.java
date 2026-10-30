package com.einsteinmods.ghastglide.core;

/**
 * Server-side limits applied to every player's {@link GlideSettings}.
 *
 * @param allowNoclip whether players may make their ghast pass through blocks
 * @param maxSpeedMultiplier upper bound for vertical speed and for horizontal speed including the
 *     sprint factor
 * @param maxCallDistance upper bound, in blocks, for the distance a ghast answers a call from
 */
public record ServerPolicy(boolean allowNoclip, double maxSpeedMultiplier, double maxCallDistance) {

  /** Highest reachable combined horizontal multiplier (speed x sprint). */
  public static final double MAX_COMBINED_MULTIPLIER =
      GlideSettings.MAX_SPEED_MULTIPLIER * GlideSettings.MAX_SPRINT_MULTIPLIER;

  /** Used in singleplayer / LAN host: no limits. */
  public static final ServerPolicy UNRESTRICTED =
      new ServerPolicy(true, MAX_COMBINED_MULTIPLIER, GlideSettings.MAX_CALL_DISTANCE);

  /**
   * Default for dedicated servers. Vanilla rejects vehicle moves over 10 blocks/tick ("moved too
   * quickly"); creative terminal speed is ~0.506 blocks/tick per multiplier unit, so 15 keeps a
   * safe margin. Calls keep the distance they had before it was configurable.
   */
  public static final ServerPolicy DEDICATED_DEFAULTS =
      new ServerPolicy(true, 15.0, GlideSettings.DEFAULT_CALL_DISTANCE);

  /**
   * Applied by the client on servers without the mod: vanilla replays every vehicle move with
   * normal collision (noclip would be snapped back) and keeps the "moved too quickly" limit.
   */
  public static final ServerPolicy WITHOUT_SERVER_MOD =
      new ServerPolicy(
          false, DEDICATED_DEFAULTS.maxSpeedMultiplier(), DEDICATED_DEFAULTS.maxCallDistance());

  public ServerPolicy sanitized() {
    return new ServerPolicy(
        allowNoclip,
        GlideSettings.clamp(
            maxSpeedMultiplier,
            GlideSettings.MIN_SPEED_MULTIPLIER,
            MAX_COMBINED_MULTIPLIER,
            DEDICATED_DEFAULTS.maxSpeedMultiplier),
        GlideSettings.clamp(
            maxCallDistance,
            GlideSettings.MIN_CALL_DISTANCE,
            GlideSettings.MAX_CALL_DISTANCE,
            DEDICATED_DEFAULTS.maxCallDistance));
  }
}
