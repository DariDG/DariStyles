package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extras für Items in der eigenen Hand (Ego-Perspektive):
 * "Schild niedriger" schiebt den Schild nach unten, "Totem in der Hand" macht Totems kleiner.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class HandItemMixin {

	@org.spongepowered.asm.mixin.Unique
	private static final String RENDER_ITEM = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V";

	@Inject(method = RENDER_ITEM, at = @At("HEAD"))
	private void daristyles$before(LivingEntity entity, ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
								   SubmitNodeCollector collector, int light, CallbackInfo ci) {
		poseStack.pushPose(); // immer – wird am Ende wieder entfernt
		if (!context.firstPerson()) {
			return;
		}
		DariConfig cfg = DariConfig.get();
		if (stack.is(Items.SHIELD) && cfg.shieldLower > 0) {
			poseStack.translate(0.0F, -cfg.shieldLower / 100.0F * 0.5F, 0.0F);
		} else if (stack.is(Items.TOTEM_OF_UNDYING) && cfg.totemHandScale != 100) {
			float s = cfg.totemHandScale / 100.0F;
			poseStack.scale(s, s, s);
		}
	}

	@Inject(method = RENDER_ITEM, at = @At("RETURN"))
	private void daristyles$after(LivingEntity entity, ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
								  SubmitNodeCollector collector, int light, CallbackInfo ci) {
		poseStack.popPose();
	}
}
