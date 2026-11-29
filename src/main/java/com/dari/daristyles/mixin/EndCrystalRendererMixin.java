package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.style.CrystalStyle;
import com.dari.daristyles.style.CrystalStyles;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tauscht beim Zeichnen des End-Kristalls die Textur gegen den gewählten Style
 * und wendet die Größen-Einstellung an.
 *
 * Gilt für Kristalle in der Welt UND für die 3D-Vorschau im Menü.
 */
@Mixin(EndCrystalRenderer.class)
public abstract class EndCrystalRendererMixin {

	/** Ersetzt den RenderType (enthält die Textur) beim Aufruf von submitModel(...). */
	@ModifyArg(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),
			index = 3
	)
	private RenderType daristyles$swapTexture(RenderType original) {
		CrystalStyle style = CrystalStyles.selected();
		if (style.texture() == null) {
			return original; // Vanilla-Style
		}
		// RenderTypes cached intern pro Textur → kein neues Objekt pro Frame.
		return RenderTypes.entityCutoutNoCull(style.texture());
	}

	/** Direkt nach dem Vanilla-Scale(2,2,2) zusätzlich mit der eingestellten Größe skalieren. */
	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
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
