package com.einsteinmods.ghastglide.mixin;

import com.einsteinmods.ghastglide.glide.GlideRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * "Unaffected by the elements": a ghast flown with the setting on ignores the world's pushes and
 * slowdowns. The methods are added to {@link HappyGhast} as overrides (neither it nor its
 * superclasses up to {@code Entity} declare them), so every other entity keeps the vanilla methods
 * and pays nothing.
 *
 * <ul>
 *   <li>{@code Entity#isPushedByFluid}: {@code Entity#updateFluidInteraction} adds water and lava
 *       currents only when it is true (and passes {@code ignoreCurrent} to {@code
 *       EntityFluidInteraction#update}, which then skips the flow sums). Asked twice every tick of
 *       every ghast, in fluids or not: an unridden ghast pays one passenger-list test (about 1 ns
 *       per call, the same as the bare test), a flown one a settings lookup too (a field on the
 *       client; a map lookup on the server, measured at 17-20 ns per call).
 *   <li>{@code Entity#onAboveBubbleColumn} / {@code Entity#onInsideBubbleColumn}: called by {@code
 *       BubbleColumnBlock#entityInside}; the vertical push is skipped, the surface particles stay.
 *   <li>{@code Entity#pushFromExplosion}: the knockback of {@code ServerExplosion#hurtEntities}
 *       (explosions and wind charges). Damage comes before it and stays; {@code
 *       Entity#ignoreExplosion} is not touched because it would skip the damage too.
 *   <li>{@code Entity#makeStuckInBlock}: the speed multiplier of cobwebs ({@code
 *       WebBlock#entityInside}), powder snow and sweet berry bushes, applied by {@code Entity#move}
 *       on the next move. Fall distance is still reset, as vanilla does.
 * </ul>
 *
 * <p>The last three run only while one of those blocks or explosions reaches the ghast. No
 * allocation in any of them.
 */
@Mixin(HappyGhast.class)
abstract class HappyGhastNaturalForcesMixin extends Animal {
  protected HappyGhastNaturalForcesMixin(EntityType<? extends Animal> type, Level level) {
    super(type, level);
  }

  @Override
  public boolean isPushedByFluid() {
    return super.isPushedByFluid() && !ghastglide$ignoresNaturalForces();
  }

  @Override
  public void onAboveBubbleColumn(boolean dragDown, BlockPos pos) {
    if (ghastglide$ignoresNaturalForces()) {
      sendBubbleColumnParticles(level(), pos);
    } else {
      super.onAboveBubbleColumn(dragDown, pos);
    }
  }

  @Override
  public void onInsideBubbleColumn(boolean dragDown) {
    if (!ghastglide$ignoresNaturalForces()) {
      super.onInsideBubbleColumn(dragDown);
    }
  }

  @Override
  public void pushFromExplosion(Vec3 impulse) {
    if (!ghastglide$ignoresNaturalForces()) {
      super.pushFromExplosion(impulse);
    }
  }

  @Override
  public void makeStuckInBlock(BlockState blockState, Vec3 speedMultiplier) {
    if (ghastglide$ignoresNaturalForces()) {
      resetFallDistance();
    } else {
      super.makeStuckInBlock(blockState, speedMultiplier);
    }
  }

  @Unique
  private boolean ghastglide$ignoresNaturalForces() {
    return GlideRules.ignoresNaturalForces((HappyGhast) (Object) this);
  }
}
