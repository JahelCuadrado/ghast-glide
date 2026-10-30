package com.einsteinmods.ghastglide.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.einsteinmods.ghastglide.core.ServerPolicy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class ServerPolicyPayloadTest {
  private static final double LONG_CALL_DISTANCE = 250.0;

  private static ServerPolicy roundTrip(ServerPolicy policy) {
    RegistryFriendlyByteBuf buffer =
        new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    ServerPolicyPayload.CODEC.encode(buffer, new ServerPolicyPayload(policy));
    return ServerPolicyPayload.CODEC.decode(buffer).policy();
  }

  @Test
  void roundTripKeepsEveryLimit() {
    for (ServerPolicy policy :
        new ServerPolicy[] {
          ServerPolicy.UNRESTRICTED,
          ServerPolicy.DEDICATED_DEFAULTS,
          new ServerPolicy(false, 4.0, LONG_CALL_DISTANCE)
        }) {
      assertEquals(policy, roundTrip(policy));
    }
  }
}
