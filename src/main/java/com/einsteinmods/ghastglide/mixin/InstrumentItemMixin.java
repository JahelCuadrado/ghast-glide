package com.einsteinmods.ghastglide.mixin;

import com.einsteinmods.ghastglide.anchor.GhastCalls;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A goat horn that really played ({@code InstrumentItem#use}, only item using it) may call the
 * player's ghast; the horn's sound, use and cooldown stay vanilla's. Hooked here rather than on
 * Fabric's {@code UseItemCallback}, which fires for every item and also during the cooldown that
 * {@code ServerPlayerGameMode#useItem} checks before calling {@code use}. Cost: nothing for other
 * items, one map lookup per horn played.
 */
@Mixin(InstrumentItem.class)
abstract class InstrumentItemMixin {
  @Inject(method = "use", at = @At("RETURN"))
  private void ghastglide$callWithHorn(
      Level level,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResult> cir) {
    if (level instanceof ServerLevel serverLevel
        && cir.getReturnValue() == InteractionResult.CONSUME) {
      GhastCalls.onHornPlayed(player, serverLevel);
    }
  }
}
