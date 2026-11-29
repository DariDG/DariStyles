package com.dari.daristyles.mixin;

import com.dari.daristyles.sky.SkyboxRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeichnet den gewählten Himmel-Style – direkt bevor Vanilla Sonne, Mond und Sterne zeichnet
 * (an derselben Stelle wie OptiFine, damit sich Packs gleich verhalten).
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {

	@Inject(method = "renderSunMoonAndStars", at = @At("HEAD"))
	private void daristyles$customSky(PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
									  MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci) {
		SkyboxRenderer.render(poseStack, sunAngle, rainBrightness);
	}
}
