package com.dari.daristyles.mixin;

import com.dari.daristyles.style.BlockStyleModels;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.2: Gibt für Respawn-Anker und Spinnennetze das Blockmodell des gewählten Styles zurück.
 * In 26.2 holt der Chunk-Bau die Modelle aus {@link BlockStateModelSet#get(BlockState)}.
 */
@Mixin(BlockStateModelSet.class)
public abstract class AnchorModelMixin {

	@Inject(method = "get", at = @At("HEAD"), cancellable = true)
	private void daristyles$anchorModel(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
		Object model = BlockStyleModels.modelFor(state);
		if (model != null) {
			cir.setReturnValue((BlockStateModel) model);
		}
	}
}
