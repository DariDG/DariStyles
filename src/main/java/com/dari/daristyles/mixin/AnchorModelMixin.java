package com.dari.daristyles.mixin;

import com.dari.daristyles.style.BlockStyleModels;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.21.11: Gibt für Respawn-Anker und Spinnennetze das Blockmodell des gewählten Styles zurück.
 * (26.2 hat eine eigene Variante dieser Datei, weil Mojang die Klasse dort umgebaut hat.)
 */
@Mixin(BlockModelShaper.class)
public abstract class AnchorModelMixin {

	@Inject(method = "getBlockModel", at = @At("HEAD"), cancellable = true)
	private void daristyles$anchorModel(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
		Object model = BlockStyleModels.modelFor(state);
		if (model != null) {
			cir.setReturnValue((BlockStateModel) model);
		}
	}
}
