package com.einsteinmods.ghastglide.core;

/**
 * Flight speeds of {@link GlideSettings#speedFromPotions()}: {@link FlightPreset#VANILLA} without a
 * Speed effect, {@link FlightPreset#FAST} with Speed I and {@link FlightPreset#CREATIVE} with Speed
 * II or stronger. Each one is already resolved against the server policy, so a lower cap wins, and
 * built only when settings or policy change, so reading one per tick allocates nothing.
 */
public record PotionFlightSpeeds(
    GlideSettings withoutEffect, GlideSettings speedOne, GlideSettings speedTwoOrMore) {
  /** Amplifier meaning "no Speed effect"; vanilla amplifiers start at 0 (Speed I). */
  public static final int NO_EFFECT = -1;

  public static PotionFlightSpeeds of(GlideSettings requested, ServerPolicy policy) {
    return new PotionFlightSpeeds(
        SettingsResolver.effective(FlightPreset.VANILLA.applyTo(requested), policy),
        SettingsResolver.effective(FlightPreset.FAST.applyTo(requested), policy),
        SettingsResolver.effective(FlightPreset.CREATIVE.applyTo(requested), policy));
  }

  /** The settings for a Speed effect of {@code amplifier}, or {@link #NO_EFFECT}. */
  public GlideSettings forAmplifier(int amplifier) {
    if (amplifier < 0) {
      return withoutEffect;
    }
    return amplifier == 0 ? speedOne : speedTwoOrMore;
  }
}
