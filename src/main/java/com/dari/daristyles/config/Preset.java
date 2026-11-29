package com.dari.daristyles.config;

import java.util.HashMap;
import java.util.Map;

/**
 * Ein gespeichertes Gesamt-Setup: alle gewählten Styles, Mixer-Einstellungen, Farben und Kristall-Optionen.
 * Wird in config/daristyles.json unter "presets" gespeichert.
 */
public class Preset {

	public String crystalStyle = "vanilla";
	public String skyStyle = "vanilla";
	public int crystalScale = 100;
	public int crystalSpin = 100;
	public boolean crystalBounce = true;
	public Map<String, String> styles = new HashMap<>();
	public Map<String, String> toolMix = new HashMap<>();
	public Map<String, String> hotbarMix = new HashMap<>();
	public Map<String, String> crystalMix = new HashMap<>();
	public Map<String, Integer> tints = new HashMap<>();
	public int lowFire = 0, totemPopScale = 100, totemHandScale = 100, shieldLower = 0;
	public boolean hurtCam = true;

	/** Momentaufnahme der aktuellen Einstellungen. */
	public static Preset capture(DariConfig c) {
		Preset p = new Preset();
		p.crystalStyle = c.crystalStyle;
		p.skyStyle = c.skyStyle;
		p.crystalScale = c.crystalScale;
		p.crystalSpin = c.crystalSpin;
		p.crystalBounce = c.crystalBounce;
		p.styles = new HashMap<>(c.styles);
		p.toolMix = new HashMap<>(c.toolMix);
		p.hotbarMix = new HashMap<>(c.hotbarMix);
		p.crystalMix = new HashMap<>(c.crystalMix);
		p.tints = new HashMap<>(c.tints);
		p.lowFire = c.lowFire;
		p.totemPopScale = c.totemPopScale;
		p.totemHandScale = c.totemHandScale;
		p.shieldLower = c.shieldLower;
		p.hurtCam = c.hurtCam;
		return p;
	}

	/** Überträgt dieses Preset in die aktuellen Einstellungen. */
	public void applyTo(DariConfig c) {
		c.crystalStyle = crystalStyle == null ? "vanilla" : crystalStyle;
		c.skyStyle = skyStyle == null ? "vanilla" : skyStyle;
		c.crystalScale = crystalScale;
		c.crystalSpin = crystalSpin;
		c.crystalBounce = crystalBounce;
		c.styles = new HashMap<>(styles == null ? Map.of() : styles);
		c.toolMix = new HashMap<>(toolMix == null ? Map.of() : toolMix);
		c.hotbarMix = new HashMap<>(hotbarMix == null ? Map.of() : hotbarMix);
		c.crystalMix = new HashMap<>(crystalMix == null ? Map.of() : crystalMix);
		c.tints = new HashMap<>(tints == null ? Map.of() : tints);
		c.lowFire = lowFire;
		c.totemPopScale = totemPopScale;
		c.totemHandScale = Math.max(20, totemHandScale);
		c.shieldLower = shieldLower;
		c.hurtCam = hurtCam;
	}

	/** Wie viele Dinge dieses Preset ändert (für die Anzeige). */
	public int size() {
		int n = styles.size() + toolMix.size() + hotbarMix.size() + tints.size();
		if (!"vanilla".equals(crystalStyle)) {
			n++;
		}
		if (!"vanilla".equals(skyStyle)) {
			n++;
		}
		return n;
	}
}
