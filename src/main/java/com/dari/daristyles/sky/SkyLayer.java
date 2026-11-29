package com.dari.daristyles.sky;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Eine Ebene eines Himmels (entspricht einer skyN.properties im OptiFine-Format).
 *
 * @param texture Skybox-Textur im 3x2-Layout (unten, oben, ... – wie OptiFine)
 * @param blend   wie die Ebene mit dem Himmel darunter gemischt wird
 * @param rotate  ob sich die Ebene mit Sonne/Mond mitdreht
 * @param speed   Dreh-Geschwindigkeit (1 = wie die Sonne)
 * @param axis    Drehachse
 * @param fade    [startFadeIn, endFadeIn, startFadeOut, endFadeOut] in Welt-Ticks, oder null = immer sichtbar
 * @param clear   sichtbar bei klarem Wetter
 * @param rain    sichtbar bei Regen/Gewitter
 */
public record SkyLayer(Identifier texture, Blend blend, boolean rotate, float speed, Vector3f axis,
					   int @Nullable [] fade, boolean clear, boolean rain) {

	/** Mischmodi aus dem OptiFine-Format. {@code rgbFade}: Ausblenden über die Farbe statt über Alpha. */
	public enum Blend {
		ADD(false), ALPHA(false), REPLACE(false), MULTIPLY(false),
		SCREEN(true), DODGE(true), BURN(true), SUBTRACT(true), OVERLAY(true);

		public final boolean rgbFade;

		Blend(boolean rgbFade) {
			this.rgbFade = rgbFade;
		}
	}

	/**
	 * Sichtbarkeit 0..1 für eine Tageszeit (0–23999 Ticks, 0 = Sonnenaufgang 6:00) und Regenstärke 0..1.
	 * Nachgebaut nach der OptiFine-Logik: einblenden, voll sichtbar, ausblenden, unsichtbar.
	 */
	public float brightness(int dayTicks, float rainLevel) {
		float weather = (clear ? 1.0F - rainLevel : 0.0F) + (rain ? rainLevel : 0.0F);
		if (weather <= 0.0F) {
			return 0.0F;
		}
		if (fade == null) {
			return Math.min(1.0F, weather);
		}
		int rel = dist(fade[0], dayTicks);
		int fadeIn = dist(fade[0], fade[1]);
		int full = dist(fade[0], fade[2]);
		int fadeOut = dist(fade[0], fade[3]);
		float b;
		if (rel < fadeIn) {
			b = fadeIn == 0 ? 1.0F : rel / (float) fadeIn;
		} else if (rel < full) {
			b = 1.0F;
		} else if (rel < fadeOut) {
			b = 1.0F - (rel - full) / (float) Math.max(1, fadeOut - full);
		} else {
			b = 0.0F;
		}
		return Math.min(1.0F, b * weather);
	}

	/** Abstand von a nach b auf der 24000-Tick-Uhr (immer vorwärts). */
	private static int dist(int a, int b) {
		return Math.floorMod(b - a, 24000);
	}
}
