package com.einsteinmods.ghastglide.config;

import com.einsteinmods.ghastglide.core.ServerPolicy;
import org.jspecify.annotations.Nullable;

/**
 * On-disk shape of {@code config/ghastglide-server.json} (every server; never applied to the
 * singleplayer/LAN host).
 *
 * <p>{@code maxCallDistance} needs no schema bump: older files lack it and Gson reads the boxed
 * value as null, which loads as the dedicated default (100 blocks, the distance before it was
 * configurable).
 */
public record ServerPolicyFile(
    int schemaVersion,
    boolean allowNoclip,
    double maxSpeedMultiplier,
    @Nullable Double maxCallDistance) {
  public static final int CURRENT_SCHEMA_VERSION = 1;
  public static final String FILE_NAME = "ghastglide-server.json";

  public static final ServerPolicyFile DEFAULTS = from(ServerPolicy.DEDICATED_DEFAULTS);

  public static ServerPolicyFile from(ServerPolicy policy) {
    return new ServerPolicyFile(
        CURRENT_SCHEMA_VERSION,
        policy.allowNoclip(),
        policy.maxSpeedMultiplier(),
        policy.maxCallDistance());
  }

  public ServerPolicy toPolicy() {
    return new ServerPolicy(
            allowNoclip,
            maxSpeedMultiplier,
            maxCallDistance == null
                ? ServerPolicy.DEDICATED_DEFAULTS.maxCallDistance()
                : maxCallDistance)
        .sanitized();
  }
}
