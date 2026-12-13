package com.einsteinmods.ghastglide.anchor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Where a ghast's box fits: no collision block and no water surface above its bottom (the rule
 * {@link DismountUnstuck} frees ghasts by), and the nearest such spot to a call's stop point
 * ({@link #nearStop}). Server only; every check reads blocks, so callers keep them off the per-tick
 * path.
 */
final class FreeSpots {
  /**
   * Whole-block horizontal offsets from the stop point tried on each layer by {@link #nearStop}.
   */
  static final int NEAR_STOP_HORIZONTAL_RADIUS = 3;

  /**
   * Layers above the stop point tried by {@link #nearStop} once its own layer has no free spot.
   * With {@link #NEAR_STOP_HORIZONTAL_RADIUS} the farthest candidate is {@code sqrt(3² + 3² + 4²) ≈
   * 5.8} blocks from the stop point.
   */
  static final int NEAR_STOP_MAX_RISE = 4;

  /** Horizontal offsets of {@link #nearStop}'s candidates, nearest to the stop point first. */
  private static final int[] OFFSET_X;

  private static final int[] OFFSET_Z;

  static {
    List<int[]> offsets = new ArrayList<>();
    for (int dx = -NEAR_STOP_HORIZONTAL_RADIUS; dx <= NEAR_STOP_HORIZONTAL_RADIUS; dx++) {
      for (int dz = -NEAR_STOP_HORIZONTAL_RADIUS; dz <= NEAR_STOP_HORIZONTAL_RADIUS; dz++) {
        offsets.add(new int[] {dx, dz});
      }
    }
    offsets.sort(Comparator.comparingInt(offset -> offset[0] * offset[0] + offset[1] * offset[1]));
    OFFSET_X = new int[offsets.size()];
    OFFSET_Z = new int[offsets.size()];
    for (int index = 0; index < offsets.size(); index++) {
      OFFSET_X[index] = offsets.get(index)[0];
      OFFSET_Z[index] = offsets.get(index)[1];
    }
  }

  private FreeSpots() {}

  /** True when {@code box} overlaps no collision block and no water above its bottom. */
  static boolean isFree(HappyGhast ghast, AABB box) {
    return ghast.level().noBlockCollision(ghast, box) && waterTop(ghast.level(), box) <= box.minY;
  }

  /**
   * The free spot (feet position) for a ghast nearest to {@code stop}: on the stop point's layer
   * within {@link #NEAR_STOP_HORIZONTAL_RADIUS} whole blocks, nearest first, else the same on each
   * layer above it up to {@link #NEAR_STOP_MAX_RISE}. A spot only counts when the ghast would see
   * {@code caller} from it (eye to eye through collision shapes, as vanilla {@code
   * LivingEntity#hasLineOfSight}), so it never picks the far side of a wall or the top of the roof
   * the caller stands under. Null when there is none (the caller is in a narrow tunnel).
   *
   * <p>Cost: up to 245 box checks, each ending at the first block or water found, plus one ray per
   * free candidate until one sees the caller. Calls run it only near the end of the flight and when
   * the caller changes block.
   */
  static @Nullable Vec3 nearStop(HappyGhast ghast, Vec3 stop, Player caller) {
    AABB box = ghast.getBoundingBox();
    double eyeHeight = ghast.getEyeY() - ghast.getY();
    Vec3 callerEye = caller.getEyePosition();
    for (int rise = 0; rise <= NEAR_STOP_MAX_RISE; rise++) {
      double y = stop.y + rise;
      for (int index = 0; index < OFFSET_X.length; index++) {
        double x = stop.x + OFFSET_X[index];
        double z = stop.z + OFFSET_Z[index];
        AABB candidate = box.move(x - ghast.getX(), y - ghast.getY(), z - ghast.getZ());
        if (isFree(ghast, candidate) && sees(ghast, new Vec3(x, y + eyeHeight, z), callerEye)) {
          return new Vec3(x, y, z);
        }
      }
    }
    return null;
  }

  private static boolean sees(HappyGhast ghast, Vec3 from, Vec3 to) {
    ClipContext context =
        new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ghast);
    return ghast.level().clip(context).getType() == HitResult.Type.MISS;
  }

  /**
   * Highest water surface inside {@code box}, or {@code box.minY} when none lies above its bottom
   * (water whose surface is at or below the bottom does not count).
   */
  static double waterTop(Level level, AABB box) {
    double top = box.minY;
    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    for (int y = Mth.floor(box.minY); y < box.maxY; y++) {
      for (int x = Mth.floor(box.minX); x < box.maxX; x++) {
        for (int z = Mth.floor(box.minZ); z < box.maxZ; z++) {
          FluidState fluid = level.getFluidState(pos.set(x, y, z));
          if (fluid.is(Fluids.WATER)) {
            top = Math.max(top, y + fluid.getHeight(level, pos));
          }
        }
      }
    }
    return top;
  }

  /** Collision blocks overlapping {@code box}. */
  static int blockOverlap(HappyGhast ghast, AABB box) {
    int count = 0;
    for (VoxelShape shape : ghast.level().getBlockCollisions(ghast, box)) {
      if (!shape.isEmpty()) {
        count++;
      }
    }
    return count;
  }

  /** Water blocks inside {@code box} whose surface lies above its bottom. */
  static int waterOverlap(Level level, AABB box) {
    int count = 0;
    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    for (int y = Mth.floor(box.minY); y < box.maxY; y++) {
      for (int x = Mth.floor(box.minX); x < box.maxX; x++) {
        for (int z = Mth.floor(box.minZ); z < box.maxZ; z++) {
          FluidState fluid = level.getFluidState(pos.set(x, y, z));
          if (fluid.is(Fluids.WATER) && y + fluid.getHeight(level, pos) > box.minY) {
            count++;
          }
        }
      }
    }
    return count;
  }
}
