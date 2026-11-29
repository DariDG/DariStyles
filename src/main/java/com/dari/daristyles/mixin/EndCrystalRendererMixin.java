package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.gui.PreviewCrystalState;
import com.dari.daristyles.style.CrystalMix;
import com.dari.daristyles.style.CrystalStyle;
import com.dari.daristyles.style.CrystalStyles;
import com.dari.daristyles.style.StyleRouter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeichnet den End-Kristall mit gewähltem Style, eigener Farbe (Mixer) und Größe.
 * Gilt für Kristalle in der Welt UND für die 3D-Vorschau im Menü.
 * (1.21.11-Variante – 26.2 hat eine eigene Datei, weil Vanilla dort eine Textur statt eines RenderTypes übergibt.)
 */
@Mixin(EndCrystalRenderer.class)
public abstract class EndCrystalRendererMixin {

	@Unique
	private static EndCrystalRenderState daristyles$current;

	@Unique
	private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V";

	/** Merkt sich den State, damit das Vorschau-Menü einen anderen Style zeigen kann als den gewählten. */
	@Inject(method = SUBMIT, at = @At("HEAD"))
	private void daristyles$remember(EndCrystalRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
									 CameraRenderState camera, CallbackInfo ci) {
		daristyles$current = state;
	}

	/** Ersetzt den Zeichenaufruf: andere Textur (Style) + Färbung (Mixer-Farbe). */
	@Redirect(method = SUBMIT, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
	private <S> void daristyles$submit(SubmitNodeCollector collector, Model<? super S> model, S state, PoseStack poseStack,
									   RenderType renderType, int light, int overlay, int outline,
									   ModelFeatureRenderer.CrumblingOverlay crumbling) {
		CrystalStyle style = daristyles$current instanceof PreviewCrystalState p && p.styleId != null
				? CrystalStyles.byId(p.styleId)
				: CrystalStyles.selected();
		Identifier texture = CrystalMix.ID.equals(style.id()) ? CrystalMix.texture() : style.texture();
		RenderType type = texture == null ? renderType : RenderTypes.entityCutoutNoCull(texture);
		Integer tint = StyleRouter.tint("crystal");
		int color = tint == null ? -1 : ARGB.opaque(tint);
		collector.submitModel(model, state, poseStack, type, light, overlay, color, null, outline, crumbling);
	}

	/** Direkt nach dem Vanilla-Scale(2,2,2) zusätzlich mit der eingestellten Größe skalieren. */
	@Inject(method = SUBMIT, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
	private void daristyles$applyScale(EndCrystalRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
									   CameraRenderState camera, CallbackInfo ci) {
		int scale = DariConfig.get().crystalScale;
		if (scale != 100) {
			float s = scale / 100.0F;
			poseStack.scale(s, s, s);
		}
	}
}
