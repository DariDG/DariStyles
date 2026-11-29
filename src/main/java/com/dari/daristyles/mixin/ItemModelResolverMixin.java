package com.dari.daristyles.mixin;

import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tauscht das Item-Modell von Totem, Schwertern und Respawn-Anker gegen den gewählten Style.
 *
 * In {@code appendItemLayers} wird zuerst die Modell-ID aus dem Item gelesen
 * ({@code stack.get(DataComponents.ITEM_MODEL)}) und in einer lokalen Variable gespeichert –
 * genau diese Variable ersetzen wir. Wirkt sofort, ohne Ressourcen neu zu laden.
 */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {

	@ModifyVariable(method = "appendItemLayers", at = @At("STORE"), ordinal = 0)
	private Identifier daristyles$swapItemModel(Identifier modelId) {
		return modelId == null ? null : StyleRouter.itemModel(modelId);
	}
}
