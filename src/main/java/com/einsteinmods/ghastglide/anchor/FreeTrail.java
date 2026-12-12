package com.einsteinmods.ghastglide.anchor;

import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.phys.Vec3;

/**
 * The last free spot ({@link FreeSpots#isFree}) a call through blocks passed on its way: where it
 * goes back to when no spot near the caller is free. Mutable and owned by one call (every copy of
 * its {@link GhastCall} shares it), so recording allocates nothing; the box is only checked when
 * the ghast enters a new block.
 */
public final class FreeTrail {
  /** {@code BlockPos#asLong} of x = -2^25, beyond the world border: no ghast is ever there. */
  private static final long NO_BLOCK = Long.MIN_VALUE;

  private long lastBlock = NO_BLOCK;
  private boolean recorded;
  private double x;
  private double y;
  private double z;

  /** Records the ghast's position if it entered a new block and its box is free there. */
  void update(HappyGhast ghast) {
    long block = ghast.blockPosition().asLong();
    if (block == lastBlock) {
      return;
    }
    lastBlock = block;
    if (FreeSpots.isFree(ghast, ghast.getBoundingBox())) {
      recorded = true;
      x = ghast.getX();
      y = ghast.getY();
      z = ghast.getZ();
    }
  }

  boolean isRecorded() {
    return recorded;
  }

  /** The last free spot passed; only meaningful when {@link #isRecorded}. */
  Vec3 position() {
    return new Vec3(x, y, z);
  }
}
