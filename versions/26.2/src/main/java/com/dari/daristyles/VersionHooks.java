package com.dari.daristyles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.ARGB;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.chat.Component;

/**
 * Kleine Helfer, die sich zwischen Minecraft-Versionen unterscheiden – Variante für 26.2.
 */
public final class VersionHooks {

	/** Resourcepack-Format dieser Minecraft-Version (für das erzeugte DariStyles-Pack). */
	public static final int RESOURCE_PACK_FORMAT = 88;

	private VersionHooks() {
	}

	/** Lässt alle Chunks neu bauen (z. B. nach einem Anker-Style-Wechsel), wie F3+A. */
	public static void reloadChunks() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			mc.levelExtractor.allChanged();
		}
	}

	/** Zeigt eine Nachricht nur für dich im Chat (wird nicht an den Server gesendet). */
	public static void chat(Component message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendSystemMessage(message);
		}
	}

	/** Färbt eine Item-Ebene ein (Mixer-Farbe). Wirkt auf Quads mit tintindex 0 – das sind normale flache Items. */
	public static void applyTint(ItemStackRenderState.LayerRenderState layer, int rgb) {
		IntList tints = layer.tintLayers();
		if (tints.isEmpty()) {
			tints.add(ARGB.opaque(rgb));
		} else {
			tints.set(0, ARGB.opaque(rgb));
		}
	}
}
