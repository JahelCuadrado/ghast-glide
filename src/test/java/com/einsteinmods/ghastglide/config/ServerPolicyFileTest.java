package com.einsteinmods.ghastglide.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.ServerPolicy;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerPolicyFileTest {
  /** A file written before the call distance existed. */
  private static final String WITHOUT_CALL_DISTANCE_JSON =
      """
      { "schemaVersion": 1, "allowNoclip": false, "maxSpeedMultiplier": 8.0 }
      """;

  private static final double LONG_CALL_DISTANCE = 250.0;

  private static JsonConfigFile<ServerPolicyFile> file(Path directory) {
    return new JsonConfigFile<>(
        directory.resolve(ServerPolicyFile.FILE_NAME),
        ServerPolicyFile.class,
        ServerPolicyFile.DEFAULTS);
  }

  @Test
  void missingFileLoadsDedicatedDefaults(@TempDir Path directory) {
    assertEquals(ServerPolicy.DEDICATED_DEFAULTS, file(directory).load().toPolicy());
  }

  @Test
  void fileWithoutCallDistanceLoadsTheFormerFixedDistance(@TempDir Path directory)
      throws IOException {
    Files.writeString(
        directory.resolve(ServerPolicyFile.FILE_NAME),
        WITHOUT_CALL_DISTANCE_JSON,
        StandardCharsets.UTF_8);

    ServerPolicy policy = file(directory).load().toPolicy();

    assertEquals(new ServerPolicy(false, 8.0, GlideSettings.DEFAULT_CALL_DISTANCE), policy);
  }

  @Test
  void roundTripKeepsCallDistance(@TempDir Path directory) {
    JsonConfigFile<ServerPolicyFile> file = file(directory);
    ServerPolicy saved = new ServerPolicy(true, 15.0, LONG_CALL_DISTANCE);

    file.save(ServerPolicyFile.from(saved));

    assertEquals(saved, file.load().toPolicy());
  }
}
