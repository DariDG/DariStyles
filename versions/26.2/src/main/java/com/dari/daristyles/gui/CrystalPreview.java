package com.dari.daristyles.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Zeichnet einen echten End-Kristall als 3D-Modell in ein Rechteck des Menüs.
 *
 * Dafür wird ein "Render-State" von Hand gefüllt – es braucht also keine Welt und kein Entity.
 * Weil der normale Kristall-Renderer benutzt wird, greifen automatisch alle Styles
 * und Einstellungen (Größe, Drehung, Hüpfen) aus den Mixins.
 */
public final class CrystalPreview {

	private float yaw = 25.0F;
	private float pitch = -12.0F;

	/** Mit der Maus gezogen → Ansicht drehen. */
	public void drag(double dx, double dy) {
		yaw += (float) dx * 1.4F;
		pitch = Mth.clamp(pitch - (float) dy * 1.0F, -60.0F, 60.0F);
	}

	/**
	 * @param ageInTicks Animationszeit (steuert Drehen/Hüpfen des Kristalls)
	 * @param showBase   ob die Bedrock-Platte darunter gezeigt wird (von Spielern gesetzte Kristalle haben keine)
	 */
	public void render(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float ageInTicks, boolean showBase) {
		render(g, x0, y0, x1, y1, ageInTicks, showBase, null);
	}

	/** Wie oben, zeigt aber den Kristall-Style {@code styleId} statt des gewählten (Vorschau beim Drüberfahren). */
	public void render(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float ageInTicks, boolean showBase, @Nullable String styleId) {
		// Jedes Bild einen neuen State: der Bild-im-Bild-Renderer vergleicht States, ein wiederverwendetes
		// Objekt könnte als "unverändert" gelten und ein altes Bild zeigen.
		PreviewCrystalState state = new PreviewCrystalState();
		state.styleId = styleId;
		state.entityType = EntityTypes.END_CRYSTAL;
		state.ageInTicks = ageInTicks;
		state.showsBottom = showBase;
		state.beamOffset = null;
		state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		state.outlineColor = 0;

		// Wie bei der Spieler-Vorschau im Inventar: um Z drehen (GUI-Y zeigt nach unten), dann neigen und drehen.
		Quaternionf rotation = new Quaternionf()
				.rotateZ(Mth.PI)
				.rotateX(pitch * Mth.DEG_TO_RAD)
				.rotateY(yaw * Mth.DEG_TO_RAD);

		// Pixel pro Block: so gewählt, dass ein Kristall in 150 % Größe noch hineinpasst.
		float scale = Math.min(x1 - x0, y1 - y0) / 4.6F;
		Vector3f translation = new Vector3f(0.0F, 1.1F, 0.0F);

		g.entity(state, scale, translation, rotation, null, x0, y0, x1, y1);
	}
}
