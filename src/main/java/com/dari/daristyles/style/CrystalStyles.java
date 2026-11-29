package com.dari.daristyles.style;

import com.dari.daristyles.config.DariConfig;

import java.util.List;

/**
 * Alle verfügbaren Kristall-Styles.
 *
 * Neuen Style hinzufügen:
 * 1. Textur nach {@code assets/daristyles/textures/entity/crystal/<id>.png} legen (64x32, Vanilla-Layout)
 * 2. Hier eine Zeile {@code CrystalStyle.of("<id>", 0xFFRRGGBB)} ergänzen
 * 3. Namen + Beschreibung in {@code en_us.json} und {@code de_de.json} eintragen
 */
public final class CrystalStyles {

	public static final CrystalStyle VANILLA = new CrystalStyle("vanilla", null, 0xFFB57EDC);

	private static final List<CrystalStyle> BUILTIN = List.of(
			VANILLA,
			CrystalStyle.of("amethyst", 0xFFA45EE5),
			CrystalStyle.of("bloodmoon", 0xFFE0303A),
			CrystalStyle.of("frost", 0xFF7FD8FF),
			CrystalStyle.of("toxic", 0xFF7CFF4F),
			CrystalStyle.of("royal", 0xFFFFC93C),
			CrystalStyle.of("void", 0xFF5A3D8A),
			CrystalStyle.of("sakura", 0xFFFF9CC8),

			// --- Aus Texturepacks (Herkunft nur lokal: tools/pack_credits.local.txt) ---
			CrystalStyle.of("lavender", 0xFF9C83FB),
			CrystalStyle.of("ocean", 0xFF386DAC),
			CrystalStyle.of("shadow", 0xFF727272),
			CrystalStyle.of("magenta", 0xFFDE6CEE),
			CrystalStyle.of("sky", 0xFF8DCAD9),
			CrystalStyle.of("starglass", 0xFFFC81F2),
			CrystalStyle.of("mint", 0xFF98F18C),
			CrystalStyle.of("turquoise", 0xFF60E9E1),
			CrystalStyle.of("rose", 0xFFFF7FB1),
			CrystalStyle.of("sage", 0xFF98CDCB),
			CrystalStyle.of("silver", 0xFFB3B3B3),
			CrystalStyle.of("ruby", 0xFFD31243),
			CrystalStyle.of("petrol", 0xFF4B9C99),
			CrystalStyle.of("snow", 0xFFE8E8F0),
			CrystalStyle.of("nightlilac", 0xFF654A9A),
			CrystalStyle.of("iceblue", 0xFF8993F5),
			CrystalStyle.of("orange", 0xFFF2A84A),
			CrystalStyle.of("nebula", 0xFF674A9A),
			CrystalStyle.of("xmasred", 0xFFDB7272),
			CrystalStyle.of("halloween", 0xFFDF6907),
			CrystalStyle.of("peach", 0xFFD9A7A5),
			CrystalStyle.of("violet", 0xFF714EDF),
			CrystalStyle.of("lilacnoise", 0xFF8030D3),
			CrystalStyle.of("lilactiles", 0xFF8B48CC),
			CrystalStyle.of("butterfly", 0xFFB0A8D5),
			CrystalStyle.of("obsidian", 0xFF4A6FD8),
			CrystalStyle.of("cherry", 0xFFF38B8D)
	);

	/** Alle Kristall-Styles: eingebaute + automatisch aus Packs importierte (PackStyles "crystal"). */
	public static final List<CrystalStyle> ALL = build();

	private static List<CrystalStyle> build() {
		List<CrystalStyle> list = new java.util.ArrayList<>(BUILTIN);
		for (PackStyle p : PackStyles.get("crystal")) {
			list.add(new CrystalStyle(p.id(), com.dari.daristyles.DariStylesClient.id("textures/entity/crystal/pack/" + p.id() + ".png"), p.accent()));
		}
		return List.copyOf(list);
	}

	private CrystalStyles() {
	}

	/** Findet einen Style per ID, sonst Vanilla. */
	public static CrystalStyle byId(String id) {
		if (CrystalMix.ID.equals(id)) {
			return CrystalMix.style(); // Kristall aus Teilen (Mixer)
		}
		for (CrystalStyle style : ALL) {
			if (style.id().equals(id)) {
				return style;
			}
		}
		return VANILLA;
	}

	/** Der aktuell in der Config gewählte Style. */
	public static CrystalStyle selected() {
		return byId(DariConfig.get().crystalStyle);
	}
}
