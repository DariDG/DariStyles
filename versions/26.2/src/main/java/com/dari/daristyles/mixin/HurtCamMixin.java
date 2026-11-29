package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extras → "Hurtcam": schaltet das Wackeln der Kamera bei Schaden aus (26.2-Variante). */
@Mixin(GameRenderer.class)
public abstract class HurtCamMixin {

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void daristyles$noHurtCam(CameraRenderState camera, PoseStack poseStack, CallbackInfo ci) {
		if (!DariConfig.get().hurtCam) {
			ci.cancel();
		}
	}
}
