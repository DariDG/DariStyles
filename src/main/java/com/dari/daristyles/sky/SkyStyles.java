package com.dari.daristyles.sky;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alle Himmel-Styles. Werden beim Start aus {@code assets/daristyles/skies.json} (in der Mod-Jar) gelesen.
 * Die Datei erzeugt tools/import_sky.py aus OptiFine-Himmeln der Texturepacks.
 */
public final class SkyStyles {

	/** Ein kompletter Himmel. Name = Farbe + Nummer (der Name des Quell-Packs wird nicht angezeigt). */
	public record SkyStyle(String id, String color, int number, int accent, Identifier preview, List<SkyLayer> layers) {
		public Component displayName() {
			return Component.translatable("gui.daristyles.color." + color).append(" " + number);
		}

		public Component description() {
			return Component.translatable("gui.daristyles.desc.layers", layers.size());
		}
	}

	private static List<SkyStyle> all = List.of();

	private SkyStyles() {
	}

	public static List<SkyStyle> all() {
		return all;
	}

	public static @Nullable SkyStyle selected() {
		String id = DariConfig.get().skyStyle;
		if (id == null || id.equals("vanilla")) {
			return null;
		}
		for (SkyStyle s : all) {
			if (s.id().equals(id)) {
				return s;
			}
		}
		return null;
	}

	public static void load() {
		Path file = FabricLoader.getInstance().getModContainer(DariStylesClient.MOD_ID)
				.flatMap(mod -> mod.findPath("assets/daristyles/skies.json"))
				.orElse(null);
		if (file == null) {
			DariStylesClient.LOGGER.warn("skies.json nicht gefunden – keine Himmel-Styles");
			return;
		}
		List<SkyStyle> result = new ArrayList<>();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			for (JsonElement el : JsonParser.parseReader(reader).getAsJsonArray()) {
				JsonObject o = el.getAsJsonObject();
				List<SkyLayer> layers = new ArrayList<>();
				for (JsonElement le : o.getAsJsonArray("layers")) {
					layers.add(parseLayer(le.getAsJsonObject()));
				}
				result.add(new SkyStyle(
						o.get("id").getAsString(),
						o.get("color").getAsString(),
						o.get("number").getAsInt(),
						(int) o.get("accent").getAsLong(),
						Identifier.parse(o.get("preview").getAsString()),
						List.copyOf(layers)));
			}
		} catch (Exception e) {
			DariStylesClient.LOGGER.error("Konnte skies.json nicht lesen", e);
		}
		all = List.copyOf(result);
		DariStylesClient.LOGGER.info("{} Himmel-Styles geladen", all.size());
	}

	private static SkyLayer parseLayer(JsonObject o) {
		JsonArray ax = o.getAsJsonArray("axis");
		Vector3f axis = new Vector3f(ax.get(0).getAsFloat(), ax.get(1).getAsFloat(), ax.get(2).getAsFloat());
		if (axis.lengthSquared() < 1.0E-6F) {
			axis.set(0, 0, 1);
		}
		axis.normalize();

		int[] fade = null;
		if (o.has("fade") && o.get("fade").isJsonArray()) {
			JsonArray f = o.getAsJsonArray("fade");
			fade = new int[]{f.get(0).getAsInt(), f.get(1).getAsInt(), f.get(2).getAsInt(), f.get(3).getAsInt()};
		}

		boolean clear = false, rain = false;
		for (JsonElement w : o.getAsJsonArray("weather")) {
			String s = w.getAsString();
			clear |= s.equals("clear");
			rain |= s.equals("rain") || s.equals("thunder");
		}

		SkyLayer.Blend blend;
		try {
			blend = SkyLayer.Blend.valueOf(o.get("blend").getAsString().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			blend = SkyLayer.Blend.ADD;
		}

		return new SkyLayer(Identifier.parse(o.get("texture").getAsString()), blend,
				o.get("rotate").getAsBoolean(), o.get("speed").getAsFloat(), axis, fade, clear, rain);
	}

	/** Tageszeit in Ticks (0 = 6:00 Uhr) aus dem Sonnenwinkel, den Vanilla an den Himmel-Renderer gibt. */
	public static int dayTicksFromSunAngle(float sunAngle) {
		float celestial = sunAngle / Mth.TWO_PI; // 0 = Mittag
		return Math.floorMod((int) ((celestial + 0.25F) * 24000.0F), 24000);
	}
}
