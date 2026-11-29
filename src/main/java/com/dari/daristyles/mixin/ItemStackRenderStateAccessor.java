package com.dari.daristyles.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Zugriff auf die (privaten) Ebenen eines gezeichneten Items – nötig, um sie einzufärben. */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {

	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] daristyles$layers();

	@Accessor("activeLayerCount")
	int daristyles$activeLayerCount();
}
