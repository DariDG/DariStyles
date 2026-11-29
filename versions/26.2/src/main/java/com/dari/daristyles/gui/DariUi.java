package com.dari.daristyles.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Farben und Zeichen-Helfer für das DariStyles-Design (dunkel, abgerundet, Akzentfarbe).
 *
 * Wichtig ab 1.21.6: Farben sind ARGB – ohne Alpha (0xFF......) ist Text/Fläche unsichtbar.
 */
public final class DariUi {

	public static final int BACKDROP = 0xB0000000;
	public static final int PANEL = 0xF2121219;
	public static final int PANEL_LIGHT = 0xFF1B1B26;
	public static final int PANEL_HOVER = 0xFF242433;
	public static final int BORDER = 0xFF2C2C3E;
	public static final int TEXT = 0xFFF0F0F7;
	public static final int TEXT_MUTED = 0xFF8D8DA6;
	public static final int TEXT_DISABLED = 0xFF55556A;
	public static final int BRAND = 0xFFB57EDC;

	private DariUi() {
	}

	/** Gefülltes Rechteck mit abgerundeten Ecken (1 Pixel) und optionalem Rahmen (border = 0 → keiner). */
	public static void roundRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
		if (border != 0) {
			g.fill(x + 1, y, x + w - 1, y + h, border);
			g.fill(x, y + 1, x + w, y + h - 1, border);
			g.fill(x + 2, y + 1, x + w - 2, y + h - 1, fill);
			g.fill(x + 1, y + 2, x + w - 1, y + h - 2, fill);
		} else {
			g.fill(x + 1, y, x + w - 1, y + h, fill);
			g.fill(x, y + 1, x + w, y + h - 1, fill);
		}
	}

	/** Waagerechter Farbverlauf (von links nach rechts), aus senkrechten 1-px-Streifen gezeichnet. */
	public static void hGradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int from, int to) {
		for (int i = 0; i < w; i++) {
			g.fill(x + i, y, x + i + 1, y + h, lerpColor(from, to, w <= 1 ? 0 : (float) i / (w - 1)));
		}
	}

	/** Mischt zwei ARGB-Farben, t = 0 → a, t = 1 → b. */
	public static int lerpColor(int a, int b, float t) {
		int aa = a >>> 24, ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
		int ba = b >>> 24, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
		return (int) (aa + (ba - aa) * t) << 24
				| (int) (ar + (br - ar) * t) << 16
				| (int) (ag + (bg - ag) * t) << 8
				| (int) (ab + (bb - ab) * t);
	}

	/** Gibt dieselbe Farbe mit neuem Alpha (0–255) zurück. */
	public static int withAlpha(int color, int alpha) {
		return (alpha & 0xFF) << 24 | (color & 0xFFFFFF);
	}

	public static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
