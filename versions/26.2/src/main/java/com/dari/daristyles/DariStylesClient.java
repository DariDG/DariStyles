package com.dari.daristyles;

import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.gui.StylesScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Einstiegspunkt von DariStyles (nur Client).
 *
 * Sicherheit: Einziger Netzwerkzugriff ist der Update-Check bei GitHub (abschaltbar mit
 * "updateCheck": false). Updates werden nur per Knopf installiert und nur mit gültiger Signatur.
 */
public final class DariStylesClient implements ClientModInitializer {

	public static final String MOD_ID = "daristyles";
	public static final Logger LOGGER = LoggerFactory.getLogger("DariStyles");

	/** Eigene Kategorie in Optionen → Steuerung. Name kommt aus "key.category.daristyles.main". */
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(id("main"));

	/** Hotkey zum Öffnen des Menüs. Standard: B (in den Steuerungs-Optionen änderbar). */
	public static KeyMapping openMenuKey;

	private static boolean updateNotified;

	@Override
	public void onInitializeClient() {
		DariConfig.load();
		com.dari.daristyles.style.BlockStyleModels.register();
		com.dari.daristyles.sky.SkyStyles.load();
		com.dari.daristyles.update.UpdateManager.startup();

		openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.daristyles.open_menu",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_B,
				CATEGORY
		));

		// Jeden Tick prüfen, ob der Hotkey gedrückt wurde (nur wenn gerade kein anderes Menü offen ist).
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// Einmal pro Spielstart im Chat auf ein Update hinweisen, sobald man in einer Welt ist.
			if (!updateNotified && client.player != null
					&& com.dari.daristyles.update.UpdateManager.state() == com.dari.daristyles.update.UpdateManager.State.AVAILABLE) {
				updateNotified = true;
				com.dari.daristyles.VersionHooks.chat(net.minecraft.network.chat.Component.translatable(
						"chat.daristyles.update", com.dari.daristyles.update.UpdateManager.latestVersion())
						.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
			}
			while (openMenuKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new StylesScreen());
				}
			}
		});

		LOGGER.info("DariStyles geladen – einziger Netzwerkzugriff: Update-Check bei GitHub (abschaltbar).");
	}

	/** Kurzform für eine Identifier im Namespace "daristyles". */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
