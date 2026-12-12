package com.einsteinmods.ghastglide.core;

/**
 * Flight speeds of {@link GlideSettings#speedFromPotions()}: {@link FlightPreset#VANILLA} without a
 * Speed effect, {@link FlightPreset#FAST} with Speed I and {@link FlightPreset#CREATIVE} with Speed
 * II or stronger. With only {@link GlideSettings#beaconCountsForSpeed()}, each set is instead the
 * faster of the player's own speeds and that preset (see {@link #of}). Each one is already resolved
 * against the server policy, so a lower cap wins, and built only when settings or policy change, so
 * reading one per tick allocates nothing.
 */
public record PotionFlightSpeeds(
    GlideSettings withoutEffect, GlideSettings speedOne, GlideSettings speedTwoOrMore) {
  /** Amplifier meaning "no Speed effect"; vanilla amplifiers start at 0 (Speed I). */
  public static final int NO_EFFECT = -1;

  /**
   * The speeds {@code requested} flies with per Speed effect. With "Speed from potions" off, a
   * beacon's Speed only raises the player's own speeds: each effect gets whichever whole set has
   * the higher top speed (ties keep the player's), never a mix of fields.
   */
  public static PotionFlightSpeeds of(GlideSettings requested, ServerPolicy policy) {
    GlideSettings fast = SettingsResolver.effective(FlightPreset.FAST.applyTo(requested), policy);
    GlideSettings creative =
        SettingsResolver.effective(FlightPreset.CREATIVE.applyTo(requested), policy);
    if (requested.speedFromPotions()) {
      return new PotionFlightSpeeds(
          SettingsResolver.effective(FlightPreset.VANILLA.applyTo(requested), policy),
          fast,
          creative);
    }
    GlideSettings own = SettingsResolver.effective(requested, policy);
    return new PotionFlightSpeeds(own, faster(own, fast), faster(own, creative));
  }

  /** The settings for a Speed effect of {@code amplifier}, or {@link #NO_EFFECT}. */
  public GlideSettings forAmplifier(int amplifier) {
    if (amplifier < 0) {
      return withoutEffect;
    }
    return amplifier == 0 ? speedOne : speedTwoOrMore;
  }

  /** {@code candidate} if its top speed (horizontal times sprint) beats {@code own}, else own. */
  private static GlideSettings faster(GlideSettings own, GlideSettings candidate) {
    return topSpeed(candidate) > topSpeed(own) ? candidate : own;
  }

  private static double topSpeed(GlideSettings settings) {
    return settings.horizontalMultiplier() * settings.sprintMultiplier();
  }
}
