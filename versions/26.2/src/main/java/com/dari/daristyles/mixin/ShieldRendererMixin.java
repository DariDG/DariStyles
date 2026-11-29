package com.dari.daristyles.mixin;

import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Schild: tauscht die Grundtextur (Material im Schild-Atlas) gegen den gewählten Style.
 * 26.2-Variante: der Typ heißt hier SpriteId.
 */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldRendererMixin {

	@ModifyVariable(method = "submit", at = @At("STORE"), ordinal = 0)
	private SpriteId daristyles$swapShield(SpriteId original) {
		boolean patterned = !original.texture().getPath().endsWith("_nopattern");
		Identifier texture = StyleRouter.shieldTexture(patterned);
		return texture == null ? original : new SpriteId(original.atlasLocation(), texture);
	}
}
