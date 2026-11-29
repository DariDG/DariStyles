package com.dari.daristyles;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Kleine Helfer, die sich zwischen Minecraft-Versionen unterscheiden – Variante für 26.2.
 */
public final class VersionHooks {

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
}
