package com.dari.daristyles.mixin;

import com.dari.daristyles.config.DariConfig;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Steuert Drehung und Hüpfen des End-Kristalls.
 *
 * In {@code EndCrystalModel.setupAnim} gibt es zwei lokale float-Variablen:
 * ordinal 0 = Drehwinkel (ageInTicks * 3), ordinal 1 = Höhe (Hüpfen).
 */
@Mixin(EndCrystalModel.class)
public abstract class EndCrystalModelMixin {

	/** Höhe, auf der ein nicht hüpfender Kristall schwebt (= Vanilla-Höhe bei Alter 0). */
	@Unique
	private static final float DARISTYLES_STILL_HEIGHT = EndCrystalRenderer.getY(0.0F) * 16.0F;

	@ModifyVariable(method = "setupAnim", at = @At("STORE"), ordinal = 0)
	private float daristyles$spin(float angle) {
		return angle * (DariConfig.get().crystalSpin / 100.0F);
	}

	@ModifyVariable(method = "setupAnim", at = @At("STORE"), ordinal = 1)
	private float daristyles$bounce(float height) {
		return DariConfig.get().crystalBounce ? height : DARISTYLES_STILL_HEIGHT;
	}
}
