package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.VersionHooks;
import com.dari.daristyles.config.DariConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Für alles, was sich nicht beim Zeichnen tauschen lässt (Blöcke wie Stein/Gras/TNT, Feuer, Partikel,
 * Effekt-Symbole, Herzen, Hunger, XP-Leiste, Dreizack): DariStyles baut daraus ein normales Resourcepack
 * im Ordner {@code .minecraft/resourcepacks/DariStyles-Auto}, legt es ganz nach oben und lädt neu.
 *
 * Die Dateien kommen aus der Mod selbst ({@code assets/daristyles/rp/<kategorie>/<style>/...}) –
 * es wird nichts heruntergeladen. Neu geladen wird erst beim Schließen des Menüs, nicht bei jedem Klick.
 */
public final class GeneratedPack {

	public static final Set<String> CATEGORIES = Set.of(
			"trident", "fire", "tnt", "stone", "grass", "effects", "particles", "hearts", "hunger", "xp_bar");
	private static final String FOLDER = "DariStyles-Auto";
	private static final String PACK_ID = "file/" + FOLDER;

	private static boolean dirty;

	private GeneratedPack() {
	}

	public static boolean handles(String category) {
		return CATEGORIES.contains(category);
	}

	public static void markDirty() {
		dirty = true;
	}

	/** Beim Schließen des Menüs aufrufen: baut das Pack neu und lädt Ressourcen, falls sich etwas geändert hat. */
	public static void applyIfDirty() {
		if (dirty) {
			dirty = false;
			apply();
		}
	}

	private static void apply() {
		Minecraft mc = Minecraft.getInstance();
		Path dir = mc.getResourcePackDirectory().resolve(FOLDER);
		boolean any = false;
		try {
			deleteTree(dir);
			for (String category : CATEGORIES) {
				String id = DariConfig.get().style(category);
				if (!id.equals("vanilla")) {
					any |= copyStyle(category, id, dir.resolve("assets/minecraft"));
				}
			}
			if (any) {
				Files.writeString(dir.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"DariStyles (automatisch erzeugt)\","
						+ "\"min_format\":" + VersionHooks.RESOURCE_PACK_FORMAT + ",\"max_format\":" + VersionHooks.RESOURCE_PACK_FORMAT + "}}",
						StandardCharsets.UTF_8);
				FabricLoader.getInstance().getModContainer(DariStylesClient.MOD_ID)
						.flatMap(m -> m.findPath("assets/daristyles/icon.png"))
						.ifPresent(icon -> copyQuietly(icon, dir.resolve("pack.png")));
			}
		} catch (IOException e) {
			DariStylesClient.LOGGER.warn("Konnte das DariStyles-Resourcepack nicht schreiben", e);
			return;
		}

		PackRepository repo = mc.getResourcePackRepository();
		repo.reload();
		List<String> selected = new ArrayList<>(repo.getSelectedIds());
		selected.remove(PACK_ID);
		if (any && repo.isAvailable(PACK_ID)) {
			selected.add(PACK_ID); // ganz oben = höchste Priorität
		}
		List<String> before = new ArrayList<>(mc.options.resourcePacks);
		repo.setSelected(selected);
		mc.options.updateResourcePacks(repo); // speichert die Auswahl, lädt neu wenn sie sich geändert hat
		if (before.equals(mc.options.resourcePacks)) {
			mc.reloadResourcePacks(); // Auswahl gleich, aber Inhalt neu → selbst neu laden
		}
	}

	/** Kopiert assets/daristyles/rp/<kategorie>/<id>/** aus der Mod nach {@code target}. */
	private static boolean copyStyle(String category, String id, Path target) throws IOException {
		var source = FabricLoader.getInstance().getModContainer(DariStylesClient.MOD_ID)
				.flatMap(m -> m.findPath("assets/daristyles/rp/" + category + "/" + id));
		if (source.isEmpty() || !Files.isDirectory(source.get())) {
			return false;
		}
		Path root = source.get();
		try (Stream<Path> files = Files.walk(root)) {
			for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
				Path dst = target.resolve(root.relativize(file).toString().replace('\\', '/'));
				Files.createDirectories(dst.getParent());
				Files.copy(file, dst, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		return true;
	}

	private static void copyQuietly(Path from, Path to) {
		try {
			Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException ignored) {
		}
	}

	private static void deleteTree(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) {
				Files.delete(p);
			}
		}
	}
}
