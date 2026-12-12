package com.einsteinmods.ghastglide.client.config;

import com.einsteinmods.ghastglide.core.ControlScheme;
import com.einsteinmods.ghastglide.core.FlightPreset;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.LeaveMode;
import org.jspecify.annotations.Nullable;

/**
 * On-disk shape of {@code config/ghastglide.json}.
 *
 * <p>Schema 3 adds {@code preset}, written as the preset matching the saved speeds. On load a named
 * preset (anything but {@code CUSTOM}) wins over the stored speeds, so retuning a preset in a later
 * version reaches players who chose it; edit speeds by hand only together with {@code "preset":
 * "CUSTOM"}. Older files have no preset: their speeds are used as stored, which reads as {@code
 * RECOMMENDED} when they equal the defaults and {@code CUSTOM} otherwise.
 *
 * <p>Schema 4 added the client-only boolean {@code hideGhastInFirstPerson}; schema 10 replaces it
 * with {@code ghastFirstPerson} and {@code cargoFirstPerson} ({@link ClientPreferences}). On load
 * an older file maps true to {@code HIDDEN} for both and false or missing to {@code NORMAL}; a
 * missing or unknown mode (Gson reads both as null) becomes {@code NORMAL}. Saving writes only the
 * modes (Gson skips the null {@code hideGhastInFirstPerson}).
 *
 * <p>Schema 5 added the boolean {@code idleDriftEnabled}; schema 6 replaces it with {@code
 * leaveMode}. On load a schema 5 file maps true to {@code NATURAL} and false to {@code STILL};
 * older files, a missing or an unknown mode (Gson reads both as null) get the default ({@code
 * NATURAL}). Saving writes only {@code leaveMode} (Gson skips the null {@code idleDriftEnabled}).
 *
 * <p>Schema 7 adds {@code hangBoatWithClick}; older files lack it and Gson reads the boxed value as
 * null, which loads as {@code true}, its default.
 *
 * <p>Schema 8 adds {@code buildThroughGhast}; older files lack it and Gson reads the boxed value as
 * null, which loads as {@code false}, its default.
 *
 * <p>Schema 9 adds {@code mineAtNormalSpeed} and {@code passThroughEntities}; older files lack them
 * and Gson reads the boxed values as null, which load as {@code true}, their default.
 *
 * <p>{@code controlScheme} needs no schema bump: older files lack it, and a missing or an unknown
 * scheme (Gson reads both as null) becomes the default ({@code MOD}).
 *
 * <p>{@code callDistance} needs no schema bump either: older files lack it and Gson reads the boxed
 * value as null, which loads as 100 blocks, its default.
 *
 * <p>{@code callWithHorn}, {@code speedFromPotions} and {@code beaconCountsForSpeed} need no schema
 * bump either: older files lack them and Gson reads the boxed values as null, which load as {@code
 * false}, their default.
 *
 * <p>Schema 11 adds {@code removeTankControls} and {@code ignoreNaturalForces}; older files lack
 * them and Gson reads the boxed values as null, which load as {@code false}, their default.
 *
 * <p>{@code passThroughBlocksWhenCalled} needs no schema bump: older files lack it and Gson reads
 * the boxed value as null, which loads as {@code false}, its default.
 */
public record ClientSettingsFile(
    int schemaVersion,
    @Nullable FlightPreset preset,
    double horizontalMultiplier,
    double verticalMultiplier,
    double sprintMultiplier,
    double accelerationSeconds,
    boolean noclipEnabled,
    @Nullable Boolean idleDriftEnabled,
    @Nullable LeaveMode leaveMode,
    @Nullable ControlScheme controlScheme,
    @Nullable Boolean hideGhastInFirstPerson,
    @Nullable Boolean hangBoatWithClick,
    @Nullable Boolean buildThroughGhast,
    @Nullable Boolean mineAtNormalSpeed,
    @Nullable Boolean passThroughEntities,
    @Nullable FirstPersonVisibility ghastFirstPerson,
    @Nullable FirstPersonVisibility cargoFirstPerson,
    @Nullable Double callDistance,
    @Nullable Boolean callWithHorn,
    @Nullable Boolean speedFromPotions,
    @Nullable Boolean beaconCountsForSpeed,
    @Nullable Boolean removeTankControls,
    @Nullable Boolean ignoreNaturalForces,
    @Nullable Boolean passThroughBlocksWhenCalled) {
  public static final int CURRENT_SCHEMA_VERSION = 11;
  public static final String FILE_NAME = "ghastglide.json";

  /** First schema with the {@code preset} field. */
  private static final int PRESET_SCHEMA_VERSION = 3;

  /** The only schema with the {@code idleDriftEnabled} field. */
  private static final int IDLE_DRIFT_SCHEMA_VERSION = 5;

  /** First schema with {@code ghastFirstPerson} and {@code cargoFirstPerson}. */
  private static final int VISIBILITY_SCHEMA_VERSION = 10;

  public static final ClientSettingsFile DEFAULTS =
      from(GlideSettings.DEFAULTS, ClientPreferences.DEFAULTS);

  public static ClientSettingsFile from(GlideSettings settings, ClientPreferences preferences) {
    return new ClientSettingsFile(
        CURRENT_SCHEMA_VERSION,
        FlightPreset.matching(settings),
        settings.horizontalMultiplier(),
        settings.verticalMultiplier(),
        settings.sprintMultiplier(),
        settings.accelerationSeconds(),
        settings.noclipEnabled(),
        null,
        settings.leaveMode(),
        settings.controlScheme(),
        null,
        settings.hangBoatWithClick(),
        settings.buildThroughGhast(),
        settings.mineAtNormalSpeed(),
        settings.passThroughEntities(),
        preferences.ghastFirstPerson(),
        preferences.cargoFirstPerson(),
        settings.callDistance(),
        settings.callWithHorn(),
        settings.speedFromPotions(),
        settings.beaconCountsForSpeed(),
        settings.removeTankControls(),
        settings.ignoreNaturalForces(),
        settings.passThroughBlocksWhenCalled());
  }

  /**
   * Schema 1 files lack {@code accelerationSeconds}; it reads as 0 and sanitizes to default. A
   * missing or unknown {@code preset} (Gson reads both as null) keeps the stored speeds.
   */
  public GlideSettings toSettings() {
    GlideSettings stored =
        new GlideSettings(
                horizontalMultiplier,
                verticalMultiplier,
                sprintMultiplier,
                accelerationSeconds,
                noclipEnabled,
                storedLeaveMode(),
                controlScheme,
                hangBoatWithClick == null
                    ? GlideSettings.DEFAULTS.hangBoatWithClick()
                    : hangBoatWithClick,
                buildThroughGhast == null
                    ? GlideSettings.DEFAULTS.buildThroughGhast()
                    : buildThroughGhast,
                mineAtNormalSpeed == null
                    ? GlideSettings.DEFAULTS.mineAtNormalSpeed()
                    : mineAtNormalSpeed,
                passThroughEntities == null
                    ? GlideSettings.DEFAULTS.passThroughEntities()
                    : passThroughEntities,
                callDistance == null ? GlideSettings.DEFAULTS.callDistance() : callDistance,
                callWithHorn == null ? GlideSettings.DEFAULTS.callWithHorn() : callWithHorn,
                speedFromPotions == null
                    ? GlideSettings.DEFAULTS.speedFromPotions()
                    : speedFromPotions,
                beaconCountsForSpeed == null
                    ? GlideSettings.DEFAULTS.beaconCountsForSpeed()
                    : beaconCountsForSpeed,
                removeTankControls == null
                    ? GlideSettings.DEFAULTS.removeTankControls()
                    : removeTankControls,
                ignoreNaturalForces == null
                    ? GlideSettings.DEFAULTS.ignoreNaturalForces()
                    : ignoreNaturalForces,
                passThroughBlocksWhenCalled == null
                    ? GlideSettings.DEFAULTS.passThroughBlocksWhenCalled()
                    : passThroughBlocksWhenCalled)
            .sanitized();
    if (schemaVersion < PRESET_SCHEMA_VERSION || preset == null) {
      return stored;
    }
    return preset.applyTo(stored);
  }

  private LeaveMode storedLeaveMode() {
    if (schemaVersion == IDLE_DRIFT_SCHEMA_VERSION && idleDriftEnabled != null) {
      return LeaveMode.fromIdleDrift(idleDriftEnabled);
    }
    if (schemaVersion > IDLE_DRIFT_SCHEMA_VERSION && leaveMode != null) {
      return leaveMode;
    }
    return LeaveMode.DEFAULT;
  }

  public ClientPreferences toPreferences() {
    if (schemaVersion < VISIBILITY_SCHEMA_VERSION) {
      FirstPersonVisibility legacy =
          Boolean.TRUE.equals(hideGhastInFirstPerson)
              ? FirstPersonVisibility.HIDDEN
              : FirstPersonVisibility.DEFAULT;
      return new ClientPreferences(legacy, legacy);
    }
    return new ClientPreferences(orDefault(ghastFirstPerson), orDefault(cargoFirstPerson));
  }

  private static FirstPersonVisibility orDefault(@Nullable FirstPersonVisibility visibility) {
    return visibility == null ? FirstPersonVisibility.DEFAULT : visibility;
  }
}
