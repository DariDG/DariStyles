package com.dari.daristyles.mixin;

import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Schild: tauscht die Grundtextur (Material im Schild-Atlas) gegen den gewählten Style.
 * 1.21.11-Variante – in 26.2 heißt der Typ SpriteId statt Material (eigene Datei).
 */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldRendererMixin {

	@ModifyVariable(method = "submit", at = @At("STORE"), ordinal = 0)
	private Material daristyles$swapShield(Material original) {
		boolean patterned = !original.texture().getPath().endsWith("_nopattern");
		Identifier texture = StyleRouter.shieldTexture(patterned);
		return texture == null ? original : new Material(original.atlasLocation(), texture);
	}
}
