package com.dari.daristyles.mixin;

import com.dari.daristyles.VersionHooks;
import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Items: Modell gegen den gewählten Style tauschen und – falls im Mixer eingestellt – einfärben.
 *
 * In {@code appendItemLayers} wird zuerst die Modell-ID aus dem Item gelesen und in einer lokalen
 * Variable gespeichert – genau diese ersetzen wir. Wirkt sofort, ohne Ressourcen neu zu laden.
 */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {

	@ModifyVariable(method = "appendItemLayers", at = @At("STORE"), ordinal = 0)
	private Identifier daristyles$swapItemModel(Identifier modelId) {
		return modelId == null ? null : StyleRouter.itemModel(modelId);
	}

	/** Danach: eigene Farbe aus dem Mixer auf alle Ebenen legen (wirkt auf Quads mit tintindex 0 = normale Items). */
	@Inject(method = "appendItemLayers", at = @At("TAIL"))
	private void daristyles$tint(ItemStackRenderState output, ItemStack stack, ItemDisplayContext context,
								 @Nullable Level level, @Nullable ItemOwner owner, int seed, CallbackInfo ci) {
		Identifier model = stack.get(DataComponents.ITEM_MODEL);
		Integer tint = model == null ? null : StyleRouter.tint(StyleRouter.categoryOf(model));
		if (tint == null) {
			return;
		}
		ItemStackRenderStateAccessor access = (ItemStackRenderStateAccessor) output;
		ItemStackRenderState.LayerRenderState[] layers = access.daristyles$layers();
		for (int i = 0; i < access.daristyles$activeLayerCount() && i < layers.length; i++) {
			VersionHooks.applyTint(layers[i], tint);
		}
	}
}
