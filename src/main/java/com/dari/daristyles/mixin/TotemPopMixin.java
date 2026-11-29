package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extras → "Totem-Animation": Größe der Totem-Animation beim Auslösen (0 % = ausgeblendet). */
@Mixin(ScreenEffectRenderer.class)
public abstract class TotemPopMixin {

	@Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
	private void daristyles$hidePop(PoseStack poseStack, float partialTicks, SubmitNodeCollector collector, CallbackInfo ci) {
		if (DariConfig.get().totemPopScale <= 0) {
			ci.cancel();
		}
	}

	@Inject(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
	private void daristyles$scalePop(PoseStack poseStack, float partialTicks, SubmitNodeCollector collector, CallbackInfo ci) {
		float s = DariConfig.get().totemPopScale / 100.0F;
		if (s != 1.0F) {
			poseStack.scale(s, s, s);
		}
	}
}
