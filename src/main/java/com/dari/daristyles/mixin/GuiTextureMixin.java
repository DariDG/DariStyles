package com.dari.daristyles.mixin;

import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tauscht GUI-Grafiken aus (1.21.11 – 26.2 hat eine eigene Variante, dort heißt die Klasse GuiGraphicsExtractor):
 * <ul>
 *   <li>normale Texturen (blit) → Inventar-Hintergrund</li>
 *   <li>Sprites (blitSprite) → Hotbar</li>
 * </ul>
 */
@Mixin(GuiGraphics.class)
public abstract class GuiTextureMixin {

	/** Alle blit(...)-Varianten mit Identifier laufen durch innerBlit – dort einmal tauschen reicht. */
	@ModifyVariable(
			method = "innerBlit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V",
			at = @At("HEAD"), argsOnly = true)
	private Identifier daristyles$swapTexture(Identifier texture) {
		return StyleRouter.guiTexture(texture);
	}

	/** Sprite-Name tauschen, bevor er im GUI-Atlas nachgeschlagen wird (die zwei blitSprite-Varianten mit Identifier, die den Atlas fragen). */
	@ModifyArg(
			method = {
					"blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
					"blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIIII)V"
			},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureAtlas;getSprite(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
	private Identifier daristyles$swapSprite(Identifier sprite) {
		return StyleRouter.guiSprite(sprite);
	}
}
