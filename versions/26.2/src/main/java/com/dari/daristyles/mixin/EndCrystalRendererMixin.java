package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.style.CrystalStyle;
import com.dari.daristyles.style.CrystalStyles;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.2-Variante: Hier übergibt Vanilla die Textur direkt (Identifier) statt eines RenderTypes.
 *
 * Tauscht beim Zeichnen des End-Kristalls die Textur gegen den gewählten Style
 * und wendet die Größen-Einstellung an – in der Welt UND in der Menü-Vorschau.
 */
@Mixin(EndCrystalRenderer.class)
public abstract class EndCrystalRendererMixin {

	@ModifyArg(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/Identifier;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),
			index = 3
	)
	private Identifier daristyles$swapTexture(Identifier original) {
		CrystalStyle style = CrystalStyles.selected();
		return style.texture() != null ? style.texture() : original;
	}

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER)
	)
	private void daristyles$applyScale(EndCrystalRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
									   CameraRenderState camera, CallbackInfo ci) {
		int scale = DariConfig.get().crystalScale;
		if (scale != 100) {
			float s = scale / 100.0F;
			poseStack.scale(s, s, s);
		}
	}
}
