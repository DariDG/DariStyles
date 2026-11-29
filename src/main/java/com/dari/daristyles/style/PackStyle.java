package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * Ein Style aus einem Texturepack. Der Name des Quell-Packs wird bewusst NICHT angezeigt –
 * stattdessen ein neutraler Name aus Farbe + Nummer (z. B. "Lila 3").
 *
 * @param category Kategorie-Schlüssel ("totem", "sword", "hotbar", ...)
 * @param id       neutrale ID, wird in der Config gespeichert (z. B. "totem_07")
 * @param color    Farb-Schlüssel für den Namen (Sprachdatei: gui.daristyles.color.&lt;color&gt;)
 * @param number   laufende Nummer innerhalb dieser Farbe und Kategorie
 * @param accent   Akzentfarbe (ARGB) für Menü-Kachel und Vorschau
 * @param frames   Animations-Bilder der Haupttextur (1 = nicht animiert)
 * @param extra    kategorie-spezifisch: Werkzeuge = vorhandene Materialien ("wooden,diamond,...");
 *                 Anker = Vorschau-Textur ("side4"); Hotbar = vorhandene Sprites
 * @param previewW Breite des Vorschaubilds in Pixeln
 * @param previewH Höhe des Vorschaubilds in Pixeln
 */
public record PackStyle(String category, String id, String color, int number, int accent, int frames, String extra,
						int previewW, int previewH) {

	private static final String[] TOOLS = {"sword", "axe", "pickaxe"};

	public Component displayName() {
		return Component.translatable("gui.daristyles.color." + color).append(" " + number);
	}

	/** Kurze Beschreibung: enthaltene Materialien (Werkzeuge) oder "Animiert". */
	public Component description() {
		for (String tool : TOOLS) {
			if (tool.equals(category)) {
				MutableComponent list = Component.empty();
				String[] mats = extra.split(",");
				for (int i = 0; i < mats.length; i++) {
					if (i > 0) {
						list.append(", ");
					}
					list.append(Component.translatable("gui.daristyles.material." + mats[i]));
				}
				return Component.translatable("gui.daristyles.desc.contains", list);
			}
		}
		if (GeneratedPack.handles(category)) {
			return Component.translatable("gui.daristyles.desc.files", extra);
		}
		return frames > 1 ? Component.translatable("gui.daristyles.desc.animated") : Component.empty();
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
