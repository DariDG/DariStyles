package com.dari.daristyles.config;

import com.dari.daristyles.DariStylesClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Einstellungen von DariStyles.
 *
 * Wird als JSON unter {@code .minecraft/config/daristyles.json} gespeichert.
 * Rein lokal: diese Klasse (und die ganze Mod) baut keine Netzwerkverbindung auf.
 */
public final class DariConfig {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("daristyles.json");

	private static DariConfig instance = new DariConfig();

	// ---------- gespeicherte Werte (Feldnamen = JSON-Schlüssel) ----------

	/** ID des gewählten Kristall-Styles, siehe {@link com.dari.daristyles.style.CrystalStyles}. */
	public String crystalStyle = "vanilla";

	/** Größe des End-Kristalls in Prozent (50 – 150). */
	public int crystalScale = 100;

	/** Drehgeschwindigkeit des Kristalls in Prozent (0 = steht still, 300 = dreifach). */
	public int crystalSpin = 100;

	/** Ob der Kristall auf und ab hüpft (Vanilla: ja). */
	public boolean crystalBounce = true;

	// ---------- Extras (PvP-Tweaks) ----------

	/** Feuer vor dem Bildschirm nach unten schieben, in Prozent (0 = Vanilla). */
	public int lowFire = 0;
	/** Größe der Totem-Animation beim Auslösen, in Prozent (0 = aus). */
	public int totemPopScale = 100;
	/** Größe von Totems in der eigenen Hand, in Prozent. */
	public int totemHandScale = 100;
	/** Schild in der eigenen Hand nach unten schieben, in Prozent. */
	public int shieldLower = 0;
	/** Kamera wackelt bei Schaden (Vanilla: an). */
	public boolean hurtCam = true;

	/** Beim Start auf GitHub nach Updates suchen (nur lesen; Installation nur per Knopf). */
	public boolean updateCheck = true;

	/** Gewählter Himmel (ID aus skies.json), "vanilla" = aus. */
	public String skyStyle = "vanilla";

	/** Gewählte Pack-Styles je Kategorie ("totem" → ID aus PackStyles). Fehlt ein Eintrag = Vanilla. */
	public Map<String, String> styles = new HashMap<>();

	// ---------- Mixer ----------

	/** Werkzeuge pro Material: "sword/diamond" → Style-ID. Fehlt ein Eintrag, gilt der Style der Kategorie. */
	public Map<String, String> toolMix = new HashMap<>();

	/** Hotbar aus Teilen: "hotbar_selection" → Style-ID. Fehlt ein Eintrag, gilt der Hotbar-Style. */
	public Map<String, String> hotbarMix = new HashMap<>();

	/** Kristall aus Teilen ("glass", "core", "base" → Kristall-Style-ID). Aktiv, wenn crystalStyle = "mix". */
	public Map<String, String> crystalMix = new HashMap<>();

	/** Gespeicherte Presets: Name → Gesamt-Setup (Reihenfolge bleibt erhalten). */
	public Map<String, Preset> presets = new java.util.LinkedHashMap<>();

	/** Eigene Farbe je Kategorie ("crystal", "totem", ...) als RGB, wird über die Textur gelegt. */
	public Map<String, Integer> tints = new HashMap<>();

	/** Alte Einzelfelder aus Version 0.1 – werden beim Laden in {@link #styles} übernommen. */
	public String totemStyle, swordStyle, anchorStyle;

	// ---------------------------------------------------------------------

	private DariConfig() {
	}

	public static DariConfig get() {
		return instance;
	}

	/** Lädt die Datei. Fehlt sie oder ist sie kaputt, werden Standardwerte genutzt. */
	public static void load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				DariConfig loaded = GSON.fromJson(reader, DariConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (IOException | JsonParseException e) {
				DariStylesClient.LOGGER.warn("Konnte {} nicht lesen, nutze Standardwerte", FILE, e);
			}
		}
		instance.clamp();
		save();
	}

	/** Speichert atomar (erst in eine Temp-Datei, dann umbenennen), damit nie eine halbe Datei entsteht. */
	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, writer);
			}
			Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			DariStylesClient.LOGGER.warn("Konnte {} nicht speichern", FILE, e);
		}
	}

	/** Gewählter Style einer Pack-Kategorie, "vanilla" wenn keiner. */
	public String style(String category) {
		return styles.getOrDefault(category, "vanilla");
	}

	public void setStyle(String category, String id) {
		if (id == null || id.equals("vanilla")) {
			styles.remove(category);
		} else {
			styles.put(category, id);
		}
	}

	private void migrate(String category, String old) {
		if (old != null && !old.equals("vanilla") && !styles.containsKey(category)) {
			styles.put(category, old);
		}
	}

	/** Hält alle Werte in gültigen Grenzen (z. B. falls jemand die JSON von Hand bearbeitet). */
	private void clamp() {
		if (crystalStyle == null || crystalStyle.isBlank()) {
			crystalStyle = "vanilla";
		}
		if (skyStyle == null) skyStyle = "vanilla";
		if (styles == null) styles = new HashMap<>();
		if (toolMix == null) toolMix = new HashMap<>();
		if (hotbarMix == null) hotbarMix = new HashMap<>();
		if (crystalMix == null) crystalMix = new HashMap<>();
		if (tints == null) tints = new HashMap<>();
		if (presets == null) presets = new java.util.LinkedHashMap<>();
		migrate("totem", totemStyle);
		migrate("sword", swordStyle);
		migrate("anchor", anchorStyle);
		totemStyle = swordStyle = anchorStyle = null; // null-Felder schreibt Gson nicht mehr
		crystalScale = Math.clamp(crystalScale, 50, 150);
		crystalSpin = Math.clamp(crystalSpin, 0, 300);
		lowFire = Math.clamp(lowFire, 0, 100);
		totemPopScale = Math.clamp(totemPopScale, 0, 100);
		totemHandScale = Math.clamp(totemHandScale, 20, 100);
		shieldLower = Math.clamp(shieldLower, 0, 100);
	}
}
