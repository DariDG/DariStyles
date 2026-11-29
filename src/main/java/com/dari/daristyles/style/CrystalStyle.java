package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Ein Style für den End-Kristall.
 *
 * @param id      eindeutige ID, wird in der Config gespeichert (z. B. "frost")
 * @param texture Textur im Vanilla-Layout (64x32), oder {@code null} für die Original-Textur
 * @param accent  Akzentfarbe (ARGB) für die Kachel im Menü
 */
public record CrystalStyle(String id, @Nullable Identifier texture, int accent) {

	/** Erstellt einen Style mit Textur unter {@code assets/daristyles/textures/entity/crystal/<id>.png}. */
	public static CrystalStyle of(String id, int accent) {
		return new CrystalStyle(id, DariStylesClient.id("textures/entity/crystal/" + id + ".png"), accent);
	}

	/** Anzeigename aus der Sprachdatei, Schlüssel {@code style.daristyles.crystal.<id>}. */
	public Component displayName() {
		PackStyle pack = StyleRouter.find("crystal", id); // automatisch importierter Kristall → Farbname
		return pack != null ? pack.displayName() : Component.translatable("style.daristyles.crystal." + id);
	}

	/** Kurzbeschreibung aus der Sprachdatei, Schlüssel {@code style.daristyles.crystal.<id>.desc}. */
	public Component description() {
		return StyleRouter.find("crystal", id) != null
				? Component.translatable("gui.daristyles.desc.crystal")
				: Component.translatable("style.daristyles.crystal." + id + ".desc");
	}
}
