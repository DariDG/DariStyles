package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;

/**
 * Kristall aus Teilen: Glas, Kern und Sockel können aus drei verschiedenen Styles kommen.
 *
 * Die drei Texturen werden auf der CPU zu einer neuen 128x64-Textur zusammengesetzt
 * (Vanilla-Layout: Glas = Box bei UV 0,0; Kern = Box bei UV 32,0; Sockel = Box bei UV 0,16)
 * und als eigene Textur "daristyles:dynamic/crystal_mix" registriert.
 */
public final class CrystalMix {

	public static final String ID = "mix";
	public static final String[] PARTS = {"glass", "core", "base"};
	private static final Identifier TEXTURE = DariStylesClient.id("dynamic/crystal_mix");
	private static final Identifier VANILLA = Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
	private static final int W = 128, H = 64; // 2 Pixel pro Modell-Einheit

	private static boolean dirty = true;

	private CrystalMix() {
	}

	/** Nach jeder Änderung am Mixer aufrufen – die Textur wird beim nächsten Zeichnen neu gebaut. */
	public static void markDirty() {
		dirty = true;
	}

	public static String part(String part) {
		return DariConfig.get().crystalMix.getOrDefault(part, "vanilla");
	}

	/** Der Misch-Kristall als normaler Style (Akzentfarbe vom Kern). */
	public static CrystalStyle style() {
		CrystalStyle core = CrystalStyles.byId(part("core"));
		return new CrystalStyle(ID, TEXTURE, core.accent());
	}

	/** Liefert die Textur – baut sie vorher neu, falls sich etwas geändert hat. Nur im Render-Thread aufrufen. */
	public static Identifier texture() {
		if (dirty) {
			dirty = false;
			rebuild();
		}
		return TEXTURE;
	}

	private static void rebuild() {
		NativeImage glass = load(part("glass"));
		NativeImage core = load(part("core"));
		NativeImage base = load(part("base"));
		NativeImage out = new NativeImage(W, H, true);
		try {
			for (int y = 0; y < H; y++) {
				for (int x = 0; x < W; x++) {
					int ux = x / 2, uy = y / 2; // Modell-Einheiten (64x32)
					NativeImage src;
					if (uy < 16) {
						src = ux < 32 ? glass : core;
					} else {
						src = ux < 48 ? base : null;
					}
					if (src == null) {
						continue;
					}
					int sx = Math.min(src.getWidth() - 1, x * src.getWidth() / W);
					int sy = Math.min(src.getHeight() - 1, y * src.getHeight() / H);
					out.setPixel(x, y, src.getPixel(sx, sy));
				}
			}
			Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(() -> "DariStyles crystal mix", out));
		} catch (RuntimeException e) {
			out.close();
			DariStylesClient.LOGGER.warn("Kristall-Mix konnte nicht gebaut werden", e);
		} finally {
			closeQuietly(glass);
			closeQuietly(core);
			closeQuietly(base);
		}
	}

	/** Lädt die Textur eines Kristall-Styles (Vanilla, eigener oder Pack-Style). */
	private static NativeImage load(String styleId) {
		CrystalStyle style = CrystalStyles.byId(styleId);
		Identifier id = style.texture() != null && !style.id().equals(ID) ? style.texture() : VANILLA;
		NativeImage image = read(id);
		return image != null ? image : read(VANILLA);
	}

	private static @Nullable NativeImage read(Identifier id) {
		try {
			var resource = Minecraft.getInstance().getResourceManager().getResource(id);
			if (resource.isEmpty()) {
				return null;
			}
			try (InputStream in = resource.get().open()) {
				return NativeImage.read(in);
			}
		} catch (Exception e) {
			DariStylesClient.LOGGER.warn("Textur {} nicht lesbar", id, e);
			return null;
		}
	}

	private static void closeQuietly(@Nullable NativeImage image) {
		if (image != null) {
			image.close();
		}
	}
}
