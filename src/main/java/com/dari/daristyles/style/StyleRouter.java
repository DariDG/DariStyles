package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Entscheidet, welche Modelle / Texturen / Sprites statt der Vanilla-Versionen benutzt werden.
 *
 * Reihenfolge bei Werkzeugen: Vorschau-Override → Mixer (pro Material) → Style der Kategorie → Vanilla.
 * Wird sehr oft aufgerufen (jedes Item, jede GUI-Grafik), deshalb zuerst billige Prüfungen.
 * Alles mit eigenem Namespace (z. B. Server-Items mit eigenem Modell) bleibt unangetastet.
 */
public final class StyleRouter {

	/** Vanilla-Item-Name → Kategorie für Items mit genau einer Textur. */
	private static final Map<String, String> SINGLE_ITEMS = Map.ofEntries(
			Map.entry("totem_of_undying", "totem"),
			Map.entry("ender_pearl", "pearl"),
			Map.entry("wind_charge", "wind_charge"),
			Map.entry("respawn_anchor", "anchor"),
			Map.entry("cobweb", "cobweb"),
			Map.entry("golden_apple", "gap"),
			Map.entry("enchanted_golden_apple", "egap"),
			Map.entry("experience_bottle", "xp_bottle"),
			Map.entry("obsidian", "obsidian"),
			Map.entry("mace", "mace"),
			Map.entry("elytra", "elytra")
	);


	private static final String[] ARMOR_PIECES = {"_helmet", "_chestplate", "_leggings", "_boots"};

	/** Werkzeug-Endung → Kategorie. */
	private static final String[][] TOOLS = {{"_pickaxe", "pickaxe"}, {"_sword", "sword"}, {"_axe", "axe"}};

	private static final Identifier INVENTORY = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");

	/**
	 * Vorschau-Override fürs Menü (Maus über einer Kachel): Schlüssel ist eine Kategorie ("totem")
	 * oder ein Mixer-Platz ("sword/diamond", "hotbar_selection"). Nur während die Vorschau gezeichnet wird.
	 */
	private static @Nullable String overrideKey, overrideId;

	private StyleRouter() {
	}

	/** Für die Dauer von {@code action} so tun, als wäre für {@code key} der Style {@code id} gewählt. */
	public static void withOverride(@Nullable String key, @Nullable String id, Runnable action) {
		String oldKey = overrideKey, oldId = overrideId;
		overrideKey = key;
		overrideId = id;
		try {
			action.run();
		} finally {
			overrideKey = oldKey;
			overrideId = oldId;
		}
	}

	public static @Nullable PackStyle find(String category, @Nullable String id) {
		if (id == null || id.equals("vanilla")) {
			return null;
		}
		for (PackStyle style : PackStyles.get(category)) {
			if (style.id().equals(id)) {
				return style;
			}
		}
		return null;
	}

	/** Der gewählte Style einer Kategorie, oder {@code null} = Vanilla. */
	public static @Nullable PackStyle selected(String category) {
		if (category.equals(overrideKey)) {
			return find(category, overrideId);
		}
		return find(category, DariConfig.get().style(category));
	}

	/** Style für ein Werkzeug-Material: Mixer-Eintrag, sonst Kategorie. Null = Vanilla. */
	public static @Nullable PackStyle tool(String category, String material) {
		String slot = category + "/" + material;
		String id;
		if (slot.equals(overrideKey)) {
			id = overrideId;
		} else if (category.equals(overrideKey)) {
			id = overrideId;
		} else {
			id = DariConfig.get().toolMix.get(slot);
			if (id == null) {
				id = DariConfig.get().style(category);
			}
		}
		PackStyle style = find(category, id);
		return style != null && style.has(material) ? style : null;
	}

	/** Kategorie eines Vanilla-Items ("totem", "sword", ...) oder null. */
	public static @Nullable String categoryOf(Identifier itemModel) {
		if (!itemModel.getNamespace().equals("minecraft")) {
			return null;
		}
		String path = itemModel.getPath();
		String single = SINGLE_ITEMS.get(path);
		if (single != null) {
			return single;
		}
		for (String piece : ARMOR_PIECES) {
			if (path.endsWith(piece)) {
				return "armor";
			}
		}
		for (String[] tool : TOOLS) {
			if (path.endsWith(tool[0])) {
				return tool[1];
			}
		}
		return null;
	}

	/** Item-Modell, das statt {@code original} benutzt werden soll. */
	public static Identifier itemModel(Identifier original) {
		if (!original.getNamespace().equals("minecraft")) {
			return original;
		}
		String path = original.getPath();
		String single = SINGLE_ITEMS.get(path);
		if (single != null) {
			PackStyle style = selected(single);
			if (style == null || (single.equals("elytra") && !style.has("item"))) {
				return original; // Elytra-Styles ohne eigenes Item-Bild ändern nur den Rücken
			}
			return DariStylesClient.id(single + "/" + style.id());
		}
		for (String piece : ARMOR_PIECES) {
			if (path.endsWith(piece)) {
				PackStyle style = selected("armor");
				return style != null && style.has(path) ? DariStylesClient.id("armor/" + style.id() + "/" + path) : original;
			}
		}
		for (String[] tool : TOOLS) { // "_pickaxe" steht vor "_axe", damit Spitzhacken nicht als Äxte gelten
			if (path.endsWith(tool[0])) {
				String material = path.substring(0, path.length() - tool[0].length());
				PackStyle style = tool(tool[1], material);
				return style == null ? original : DariStylesClient.id(tool[1] + "/" + style.id() + "/" + material);
			}
		}
		return original;
	}

	/** Eigene Farbe (RGB) einer Kategorie aus dem Mixer, oder null = keine. */
	public static @Nullable Integer tint(@Nullable String category) {
		return category == null ? null : DariConfig.get().tints.get(category);
	}

	/**
	 * Schild-Grundtextur (im Schild-Atlas) für den gewählten Style, oder null = Vanilla.
	 * @param patterned true = Schild mit Banner-Muster (braucht die Grundplatte "base")
	 */
	public static @Nullable Identifier shieldTexture(boolean patterned) {
		PackStyle style = selected("shield");
		if (style == null) {
			return null;
		}
		String part = patterned && style.has("base") ? "base" : "nopattern";
		if (patterned && !style.has("base")) {
			return null; // kein passendes Muster-Bild im Pack → Vanilla, damit Banner-Muster richtig aussehen
		}
		return DariStylesClient.id("entity/shield/dari_" + style.id() + "_" + part);
	}

	private static final Identifier ELYTRA_WINGS = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");

	/** Ausrüstungs-Textur (auf dem Körper getragen) austauschen – Rüstung und Elytra-Flügel. */
	public static Identifier equipmentTexture(Identifier original) {
		// Rüstung am Körper: textures/entity/equipment/humanoid[_leggings]/<material>.png
		if (original.getNamespace().equals("minecraft") && original.getPath().startsWith("textures/entity/equipment/humanoid")) {
			String path = original.getPath();
			String mat = path.substring(path.lastIndexOf('/') + 1, path.length() - ".png".length());
			String part = mat + (path.contains("humanoid_leggings/") ? "_leggings" : "_humanoid");
			PackStyle style = selected("armor");
			if (style != null && style.has(part)) {
				return DariStylesClient.id("textures/entity/armor/" + style.id() + "/" + part + ".png");
			}
			return original;
		}
		if (original.equals(ELYTRA_WINGS)) {
			PackStyle style = selected("elytra");
			if (style != null) {
				return DariStylesClient.id("textures/entity/elytra/" + style.id() + ".png");
			}
		}
		return original;
	}

	/** Normale GUI-Textur (blit) austauschen – aktuell das Inventar. */
	public static Identifier guiTexture(Identifier original) {
		if (original.equals(INVENTORY)) {
			PackStyle style = selected("inventory");
			if (style != null) {
				return DariStylesClient.id("textures/gui/inventory/" + style.id() + ".png");
			}
		}
		return original;
	}

	/** GUI-Sprite (blitSprite) austauschen – aktuell die Hotbar (mit Mixer pro Teil). */
	public static Identifier guiSprite(Identifier original) {
		if (original.getNamespace().equals("minecraft") && original.getPath().startsWith("hud/hotbar")) {
			String part = original.getPath().substring("hud/".length());
			PackStyle style = hotbarPart(part);
			if (style != null) {
				return DariStylesClient.id("hotbar/" + style.id() + "/" + part);
			}
		}
		return original;
	}

	/** Style für ein Hotbar-Teil: Mixer-Eintrag, sonst Hotbar-Style. Null = Vanilla. */
	public static @Nullable PackStyle hotbarPart(String part) {
		String id;
		if (part.equals(overrideKey)) {
			id = overrideId;
		} else if ("hotbar".equals(overrideKey)) {
			id = overrideId;
		} else {
			id = DariConfig.get().hotbarMix.get(part);
			if (id == null) {
				id = DariConfig.get().style("hotbar");
			}
		}
		PackStyle style = find("hotbar", id);
		return style != null && style.has(part) ? style : null;
	}
}
