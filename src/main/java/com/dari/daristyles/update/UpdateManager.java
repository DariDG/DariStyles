package com.dari.daristyles.update;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModOrigin;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Update über GitHub-Releases – mit Knopf und Signatur-Prüfung.
 *
 * Ablauf:
 * <ol>
 *   <li>Beim Start fragt die Mod einmal {@code api.github.com} nach dem neuesten Release (nur lesen, keine Daten über dich).</li>
 *   <li>Gibt es eine neuere Version, erscheint im Menü ein Update-Knopf und einmal ein Hinweis im Chat.</li>
 *   <li>Klick → Jar + Signatur (.sig) werden geladen. Die Signatur wird mit dem in der Mod eingebauten
 *       öffentlichen Schlüssel geprüft. Passt sie nicht, wird die Datei gelöscht – nichts wird installiert.</li>
 *   <li>Beim Beenden des Spiels wird die alte Jar durch die neue ersetzt. Unter Windows geht das erst,
 *       wenn Minecraft wirklich zu ist (Windows sperrt laufende Dateien) – dafür wartet ein kurzer,
 *       versteckter PowerShell-Befehl auf das Spielende, löscht die alte Jar und benennt die neue um.</li>
 * </ol>
 * Abschaltbar in config/daristyles.json mit {@code "updateCheck": false}.
 */
public final class UpdateManager {

	/** Öffentlicher Ed25519-Schlüssel. Nur Jars, die mit dem passenden privaten Schlüssel signiert sind, werden installiert. */
	private static final String PUBLIC_KEY = "MCowBQYDK2VwAyEA7jI7pfyAQyeKhtIUfLMI3GB7gR11AQjwfTaRIDVUnlk=";
	private static final long MAX_JAR_BYTES = 150L * 1024 * 1024;

	public enum State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED, DISABLED }

	private static volatile State state = State.IDLE;
	private static volatile @Nullable String latestVersion;
	private static volatile @Nullable String error;
	private static volatile String jarUrl, sigUrl, assetName;
	private static volatile Path staged, finalJar;
	private static boolean hookRegistered;

	private static final HttpClient HTTP = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL) // GitHub leitet Downloads auf seine Datei-Server um
			.build();

	private UpdateManager() {
	}

	public static State state() {
		return state;
	}

	public static @Nullable String latestVersion() {
		return latestVersion;
	}

	public static @Nullable String error() {
		return error;
	}

	// ------------------------------------------------------------------ Infos über die laufende Mod

	private static ModContainer mod() {
		return FabricLoader.getInstance().getModContainer(DariStylesClient.MOD_ID).orElseThrow();
	}

	/** z. B. "0.1.0" (ohne "+26.2"). */
	public static String currentVersion() {
		String v = mod().getMetadata().getVersion().getFriendlyString();
		int plus = v.indexOf('+');
		return plus >= 0 ? v.substring(0, plus) : v;
	}

	/** z. B. "26.2" oder "1.21.11". */
	private static String minecraftVersion() {
		return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
				.getMetadata().getVersion().getFriendlyString();
	}

	/** GitHub-Repo "besitzer/name" aus fabric.mod.json (custom → daristyles → repo). */
	private static @Nullable String repo() {
		CustomValue custom = mod().getMetadata().getCustomValue("daristyles");
		if (custom == null || custom.getType() != CustomValue.CvType.OBJECT) {
			return null;
		}
		CustomValue repo = custom.getAsObject().get("repo");
		String r = repo == null ? null : repo.getAsString();
		return r != null && r.matches("[A-Za-z0-9-]+/[A-Za-z0-9._-]+") ? r : null;
	}

	/** Die Jar, aus der die Mod gerade läuft – oder null (z. B. in der Entwicklungsumgebung). */
	private static @Nullable Path ownJar() {
		ModOrigin origin = mod().getOrigin();
		if (origin.getKind() != ModOrigin.Kind.PATH) {
			return null;
		}
		for (Path p : origin.getPaths()) {
			if (Files.isRegularFile(p) && p.getFileName().toString().endsWith(".jar")) {
				return p;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ Prüfen

	/** Einmal beim Start aufrufen. Läuft im Hintergrund, blockiert das Spiel nicht. */
	public static void startup() {
		cleanupLeftovers();
		if (state == State.READY) {
			return; // fertiges Update liegt schon bereit
		}
		if (!DariConfig.get().updateCheck || repo() == null) {
			state = State.DISABLED;
			return;
		}
		Thread t = new Thread(UpdateManager::check, "DariStyles-UpdateCheck");
		t.setDaemon(true);
		t.start();
	}

	private static void check() {
		state = State.CHECKING;
		try {
			HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + repo() + "/releases/latest"))
					.timeout(Duration.ofSeconds(10))
					.header("Accept", "application/vnd.github+json")
					.header("User-Agent", "DariStyles-Updater")
					.GET().build();
			HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
			if (res.statusCode() == 404) {
				state = State.UP_TO_DATE; // noch kein Release veröffentlicht
				return;
			}
			if (res.statusCode() != 200) {
				throw new IOException("GitHub antwortet mit " + res.statusCode());
			}
			JsonObject release = JsonParser.parseString(res.body()).getAsJsonObject();
			String tag = release.get("tag_name").getAsString();
			String version = tag.startsWith("v") ? tag.substring(1) : tag;
			if (compare(version, currentVersion()) <= 0) {
				state = State.UP_TO_DATE;
				return;
			}

			// passende Jar für DIESE Minecraft-Version suchen: daristyles-<version>+<mc>.jar
			String wanted = "daristyles-" + version + "+" + minecraftVersion() + ".jar";
			String jar = null, sig = null;
			for (JsonElement el : release.getAsJsonArray("assets")) {
				JsonObject asset = el.getAsJsonObject();
				String name = asset.get("name").getAsString();
				String url = asset.get("browser_download_url").getAsString();
				if (name.equals(wanted)) {
					jar = url;
				} else if (name.equals(wanted + ".sig")) {
					sig = url;
				}
			}
			if (jar == null || sig == null) {
				DariStylesClient.LOGGER.info("Release {} hat keine signierte Jar für Minecraft {}", version, minecraftVersion());
				state = State.UP_TO_DATE;
				return;
			}
			latestVersion = version;
			jarUrl = jar;
			sigUrl = sig;
			assetName = wanted;
			state = State.AVAILABLE;
			DariStylesClient.LOGGER.info("DariStyles-Update verfügbar: {} → {}", currentVersion(), version);
		} catch (Exception e) {
			error = e.getMessage();
			state = State.FAILED;
			DariStylesClient.LOGGER.warn("Update-Prüfung fehlgeschlagen: {}", e.toString());
		}
	}

	/** Vergleicht Versionen wie "0.10.2" und "0.9.0" Zahl für Zahl. */
	static int compare(String a, String b) {
		String[] pa = a.split("[.-]"), pb = b.split("[.-]");
		for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
			int x = i < pa.length ? parse(pa[i]) : 0;
			int y = i < pb.length ? parse(pb[i]) : 0;
			if (x != y) {
				return Integer.compare(x, y);
			}
		}
		return 0;
	}

	private static int parse(String s) {
		try {
			return Integer.parseInt(s.replaceAll("\\D", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	// ------------------------------------------------------------------ Installieren

	/** Vom Update-Knopf aufgerufen. Lädt im Hintergrund, prüft die Signatur und bereitet den Austausch vor. */
	public static void installAsync() {
		if (state != State.AVAILABLE) {
			return;
		}
		state = State.DOWNLOADING;
		Thread t = new Thread(UpdateManager::install, "DariStyles-Update");
		t.setDaemon(true);
		t.start();
	}

	private static void install() {
		Path part = null;
		try {
			Path own = ownJar();
			if (own == null) {
				throw new IOException("Mod läuft nicht aus einer Jar (Entwicklungsmodus) – Update nur im echten Spiel");
			}
			Path modsDir = own.getParent();
			finalJar = modsDir.resolve(assetName);
			part = modsDir.resolve(assetName + ".part");
			staged = modsDir.resolve(assetName + ".update"); // ".update" statt ".jar" → Fabric lädt sie noch nicht

			byte[] signature = Base64.getDecoder().decode(download(sigUrl, 4096).trim());
			download(jarUrl, part);

			if (!verify(Files.readAllBytes(part), signature)) {
				throw new SecurityException("Signatur ungültig – Update wurde NICHT installiert");
			}
			checkJarContent(part, latestVersion + "+" + minecraftVersion());

			Files.move(part, staged, StandardCopyOption.REPLACE_EXISTING);
			registerShutdownHook(own);
			state = State.READY;
			DariStylesClient.LOGGER.info("Update {} geprüft und bereit – wird beim Beenden installiert", latestVersion);
		} catch (Exception e) {
			error = e.getMessage();
			state = State.FAILED;
			DariStylesClient.LOGGER.warn("Update fehlgeschlagen: {}", e.toString());
			try {
				if (part != null) {
					Files.deleteIfExists(part);
				}
			} catch (IOException ignored) {
			}
		}
	}

	private static void checkUrl(String url) throws IOException {
		URI uri = URI.create(url);
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		if (!"https".equals(uri.getScheme()) || !(host.equals("github.com") || host.endsWith(".githubusercontent.com"))) {
			throw new IOException("Unerwartete Download-Adresse: " + url);
		}
	}

	private static String download(String url, int maxBytes) throws Exception {
		checkUrl(url);
		HttpResponse<InputStream> res = HTTP.send(request(url), HttpResponse.BodyHandlers.ofInputStream());
		if (res.statusCode() != 200) {
			throw new IOException("Download fehlgeschlagen (" + res.statusCode() + ")");
		}
		try (InputStream in = res.body()) {
			byte[] data = in.readNBytes(maxBytes + 1);
			if (data.length > maxBytes) {
				throw new IOException("Datei zu groß");
			}
			return new String(data, StandardCharsets.US_ASCII);
		}
	}

	private static void download(String url, Path target) throws Exception {
		checkUrl(url);
		HttpResponse<InputStream> res = HTTP.send(request(url), HttpResponse.BodyHandlers.ofInputStream());
		if (res.statusCode() != 200) {
			throw new IOException("Download fehlgeschlagen (" + res.statusCode() + ")");
		}
		try (InputStream in = res.body(); var out = Files.newOutputStream(target)) {
			byte[] buf = new byte[64 * 1024];
			long total = 0;
			int n;
			while ((n = in.read(buf)) > 0) {
				total += n;
				if (total > MAX_JAR_BYTES) {
					throw new IOException("Datei zu groß");
				}
				out.write(buf, 0, n);
			}
		}
	}

	private static HttpRequest request(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(3))
				.header("User-Agent", "DariStyles-Updater").GET().build();
	}

	static boolean verify(byte[] data, byte[] signature) throws Exception {
		PublicKey key = KeyFactory.getInstance("Ed25519")
				.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)));
		Signature sig = Signature.getInstance("Ed25519");
		sig.initVerify(key);
		sig.update(data);
		return sig.verify(signature);
	}

	/** Zusätzlich: Ist es wirklich DariStyles in der erwarteten Version? */
	private static void checkJarContent(Path jar, String expectedVersion) throws IOException {
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			ZipEntry entry = zip.getEntry("fabric.mod.json");
			if (entry == null) {
				throw new IOException("Keine Fabric-Mod");
			}
			try (InputStream in = zip.getInputStream(entry)) {
				JsonObject meta = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
				if (!DariStylesClient.MOD_ID.equals(meta.get("id").getAsString())
						|| !expectedVersion.equals(meta.get("version").getAsString())) {
					throw new IOException("Jar passt nicht zur erwarteten Version " + expectedVersion);
				}
			}
		}
	}

	// ------------------------------------------------------------------ Austauschen beim Beenden

	private static synchronized void registerShutdownHook(Path own) {
		if (hookRegistered) {
			return;
		}
		hookRegistered = true;
		Runtime.getRuntime().addShutdownHook(new Thread(() -> apply(own), "DariStyles-ApplyUpdate"));
	}

	private static void apply(Path own) {
		Path stagedJar = staged, target = finalJar;
		if (stagedJar == null || target == null || !Files.exists(stagedJar)) {
			return;
		}
		try {
			if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
				// Windows sperrt die laufende Jar → warten bis Minecraft beendet ist, dann tauschen.
				String script = "try { Wait-Process -Id " + ProcessHandle.current().pid() + " -Timeout 120 -ErrorAction SilentlyContinue } catch {}; "
						+ "Start-Sleep -Milliseconds 700; "
						+ "Remove-Item -LiteralPath " + ps(own) + " -Force -ErrorAction SilentlyContinue; "
						+ "Move-Item -LiteralPath " + ps(stagedJar) + " -Destination " + ps(target) + " -Force";
				new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", script)
						.redirectOutput(ProcessBuilder.Redirect.DISCARD)
						.redirectError(ProcessBuilder.Redirect.DISCARD)
						.start();
			} else {
				// macOS/Linux: laufende Dateien dürfen ersetzt werden.
				if (!own.equals(target)) {
					Files.deleteIfExists(own);
				}
				Files.move(stagedJar, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			DariStylesClient.LOGGER.warn("Update konnte nicht eingespielt werden", e);
		}
	}

	/** Pfad als PowerShell-String in einfachen Anführungszeichen (' wird verdoppelt). */
	private static String ps(Path p) {
		return "'" + p.toAbsolutePath().toString().replace("'", "''") + "'";
	}

	/**
	 * Beim Start aufräumen: halbe Downloads löschen. Liegt noch ein fertiges Update herum
	 * (z. B. Spiel wurde hart beendet), wird es beim nächsten Beenden eingespielt.
	 */
	private static void cleanupLeftovers() {
		Path own = ownJar();
		if (own == null) {
			return;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(own.getParent(), "daristyles-*")) {
			for (Path f : files) {
				String name = f.getFileName().toString();
				if (name.endsWith(".jar.part")) {
					Files.deleteIfExists(f);
				} else if (name.endsWith(".jar.update")) {
					String version = name.substring("daristyles-".length(), name.indexOf('+') > 0 ? name.indexOf('+') : name.length());
					if (compare(version, currentVersion()) > 0) {
						staged = f;
						finalJar = f.resolveSibling(name.substring(0, name.length() - ".update".length()));
						latestVersion = version;
						state = State.READY;
						registerShutdownHook(own);
					} else {
						Files.deleteIfExists(f); // veraltet
					}
				}
			}
		} catch (IOException e) {
			DariStylesClient.LOGGER.warn("Aufräumen alter Update-Dateien fehlgeschlagen", e);
		}
	}
}
