package com.dari.daristyles.gui;

import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * Render-State nur für die Menü-Vorschau: trägt den Style mit, der gezeigt werden soll
 * (z. B. die Kachel unter der Maus), ohne die Config zu ändern.
 */
public class PreviewCrystalState extends EndCrystalRenderState {

	/** Zu zeigender Kristall-Style, oder null = der gewählte. */
	public @Nullable String styleId;
}
