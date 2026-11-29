package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Entscheidet, welche Modelle / Texturen / Sprites statt der Vanilla-Versionen benutzt werden.
 *
 * Wird sehr oft aufgerufen (jedes Item, jede GUI-Grafik), deshalb: zuerst billige Prüfungen
 * (Namespace "minecraft", bekannter Name), erst dann die Config ansehen.
 * Alles mit eigenem Namespace (z. B. Server-Items mit eigenem Modell) bleibt unangetastet.
 */
public final class StyleRouter {

	/** Vanilla-Item-Name → Kategorie für Items mit genau einer Textur. */
	private static final Map<String, String> SINGLE_ITEMS = Map.of(
			"totem_of_undying", "totem",
			"ender_pearl", "pearl",
			"wind_charge", "wind_charge",
			"respawn_anchor", "anchor",
			"cobweb", "cobweb"
	);

	/** Werkzeug-Endung → Kategorie. */
	private static final String[][] TOOLS = {{"_sword", "sword"}, {"_axe", "axe"}, {"_pickaxe", "pickaxe"}};

	private static final Identifier INVENTORY = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");

	private StyleRouter() {
	}

	/** Der gewählte Style einer Kategorie, oder {@code null} = Vanilla. */
	public static @Nullable PackStyle selected(String category) {
		String id = DariConfig.get().style(category);
		if (id.equals("vanilla")) {
			return null;
		}
		for (PackStyle style : PackStyles.get(category)) {
			if (style.id().equals(id)) {
				return style;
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
			return style == null ? original : DariStylesClient.id(single + "/" + style.id());
		}
		for (String[] tool : TOOLS) {
			// "_axe" darf nicht auf "_pickaxe" passen
			if (path.endsWith(tool[0]) && !(tool[1].equals("axe") && path.endsWith("_pickaxe"))) {
				String material = path.substring(0, path.length() - tool[0].length());
				PackStyle style = selected(tool[1]);
				if (style != null && style.has(material)) {
					return DariStylesClient.id(tool[1] + "/" + style.id() + "/" + material);
				}
				return original;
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

	/** GUI-Sprite (blitSprite) austauschen – aktuell die Hotbar. */
	public static Identifier guiSprite(Identifier original) {
		if (original.getNamespace().equals("minecraft") && original.getPath().startsWith("hud/hotbar")) {
			String part = original.getPath().substring("hud/".length());
			PackStyle style = selected("hotbar");
			if (style != null && style.has(part)) {
				return DariStylesClient.id("hotbar/" + style.id() + "/" + part);
			}
		}
		return original;
	}
}
