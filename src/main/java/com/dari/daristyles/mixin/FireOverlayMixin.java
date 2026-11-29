package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extras → "Feuer niedriger": schiebt das Feuer vor dem Bildschirm nach unten (1.21.11; 26.2 eigene Datei). */
@Mixin(ScreenEffectRenderer.class)
public abstract class FireOverlayMixin {

	@Inject(method = "renderFire", at = @At("HEAD"))
	private static void daristyles$lowerFire(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.pushPose();
		poseStack.translate(0.0F, -DariConfig.get().lowFire / 100.0F * 0.5F, 0.0F);
	}

	@Inject(method = "renderFire", at = @At("RETURN"))
	private static void daristyles$restore(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.popPose();
	}
}
