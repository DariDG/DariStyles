package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Ein Style aus einem Texturepack.
 *
 * @param category Kategorie-Schlüssel ("totem", "sword", "hotbar", ...)
 * @param id       eindeutige ID, wird in der Config gespeichert
 * @param name     Anzeigename (= Name des Quell-Packs)
 * @param accent   Akzentfarbe (ARGB) für Menü-Kachel und Vorschau
 * @param frames   Animations-Bilder der Haupttextur (1 = nicht animiert)
 * @param extra    kategorie-spezifisch: Werkzeuge = vorhandene Materialien ("wooden,diamond,...");
 *                 Anker = Vorschau-Textur ("side4"); Hotbar = vorhandene Sprites
 * @param previewW Breite des Vorschaubilds in Pixeln
 * @param previewH Höhe des Vorschaubilds in Pixeln
 */
public record PackStyle(String category, String id, String name, int accent, int frames, String extra,
						int previewW, int previewH) {

	public Component displayName() {
		return Component.literal(name);
	}

	public Component description() {
		return Component.translatable("gui.daristyles.from_pack", name);
	}

	/** Vorschaubild unter {@code textures/preview/<kategorie>/<id>.png} (erstes Animationsbild). */
	public Identifier preview() {
		return DariStylesClient.id("textures/preview/" + category + "/" + id + ".png");
	}

	/** Ob ein Eintrag (Material / Sprite-Name) in {@link #extra} enthalten ist. */
	public boolean has(String part) {
		for (String m : extra.split(",")) {
			if (m.equals(part)) {
				return true;
			}
		}
		return false;
	}
}
