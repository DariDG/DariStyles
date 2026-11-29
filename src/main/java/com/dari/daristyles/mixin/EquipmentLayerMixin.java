package com.dari.daristyles.mixin;

import com.dari.daristyles.style.StyleRouter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Function;

/**
 * Elytra-Flügel: tauscht die Textur, die für eine getragene Ausrüstungs-Ebene nachgeschlagen wird.
 * Mit {@code @WrapOperation} statt {@code @Redirect}, damit andere Mods (z. B. Kosmetik-Clients)
 * dieselbe Stelle ebenfalls verändern können, ohne dass es kracht.
 */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentLayerMixin {

	@WrapOperation(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V", at = @At(value = "INVOKE", target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object daristyles$swapEquipmentTexture(Function<Object, Object> lookup, Object key, Operation<Object> original) {
		Object result = original.call(lookup, key);
		return result instanceof Identifier id ? StyleRouter.equipmentTexture(id) : result;
	}
}
