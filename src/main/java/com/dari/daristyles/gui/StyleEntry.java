package com.dari.daristyles.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Eine Kachel im Menü – egal ob Kristall, Item, Block, GUI oder Himmel.
 *
 * @param icon    kleines Bild auf der Kachel
 * @param preview großes Bild rechts in der Vorschau (bei Kristallen ungenutzt – dort gibt es 3D)
 */
public record StyleEntry(String id, Component name, Component description, int accent, Tex icon, Tex preview) {

	/**
	 * Ausschnitt einer Textur: (u, v, w, h) in einer Textur der "logischen" Größe texW x texH.
	 * So passen auch HD-Texturen und animierte Streifen (es wird nur das erste Bild gezeigt).
	 */
	public record Tex(Identifier id, float u, float v, int w, int h, int texW, int texH) {

		/** Ganzes Bild der Größe w x h. */
		public static Tex full(Identifier id, int w, int h) {
			return new Tex(id, 0, 0, w, h, w, h);
		}

		/** Erstes Bild einer quadratischen 16er-Textur mit {@code frames} Animationsbildern untereinander. */
		public static Tex frame(Identifier id, int frames) {
			return new Tex(id, 0, 0, 16, 16, 16, 16 * Math.max(1, frames));
		}
	}
}
