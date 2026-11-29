import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/**
 * Signiert DariStyles-Release-Jars mit Ed25519.
 *
 * Der PRIVATE Schlüssel liegt nur auf deinem PC unter %USERPROFILE%\.daristyles\signing-key.pk8
 * (nicht im Projekt, nicht auf GitHub!). Die Mod enthält nur den öffentlichen Schlüssel und
 * installiert ein Update nur, wenn die Signatur dazu passt. So kann selbst jemand, der dein
 * GitHub-Konto übernimmt, deinen Freunden kein gefälschtes Update unterschieben.
 *
 * Benutzung (im Projektordner):
 *   java tools/SignTool.java genkey          einmalig: Schlüssel erzeugen, gibt den öffentlichen Schlüssel aus
 *   java tools/SignTool.java pubkey          öffentlichen Schlüssel erneut anzeigen
 *   java tools/SignTool.java sign <datei>    erzeugt <datei>.sig
 *
 * WICHTIG: Sichere signing-key.pk8 (z. B. USB-Stick). Ohne sie kannst du keine Updates mehr
 * veröffentlichen, die bei deinen Freunden installiert werden.
 */
public class SignTool {

	private static final Path KEY = Path.of(System.getProperty("user.home"), ".daristyles", "signing-key.pk8");
	private static final Path PUB = Path.of(System.getProperty("user.home"), ".daristyles", "signing-key.pub");

	public static void main(String[] args) throws Exception {
		if (args.length == 0) {
			System.out.println("Benutzung: genkey | pubkey | sign <datei>");
			return;
		}
		switch (args[0]) {
			case "genkey" -> genkey();
			case "pubkey" -> System.out.println(Files.readString(PUB).trim());
			case "sign" -> sign(Path.of(args[1]));
			default -> System.out.println("Unbekannter Befehl: " + args[0]);
		}
	}

	private static void genkey() throws Exception {
		if (Files.exists(KEY)) {
			System.out.println("Schlüssel existiert schon: " + KEY + " – wird NICHT überschrieben.");
			System.out.println("Öffentlicher Schlüssel: " + Files.readString(PUB).trim());
			return;
		}
		KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
		Files.createDirectories(KEY.getParent());
		Files.write(KEY, pair.getPrivate().getEncoded());
		String pub = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
		Files.writeString(PUB, pub + System.lineSeparator());
		System.out.println("Privater Schlüssel gespeichert: " + KEY);
		System.out.println("Öffentlicher Schlüssel (kommt in die Mod): " + pub);
	}

	private static void sign(Path file) throws Exception {
		PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(KEY)));
		Signature sig = Signature.getInstance("Ed25519");
		sig.initSign(key);
		sig.update(Files.readAllBytes(file));
		Path out = Path.of(file + ".sig");
		Files.writeString(out, Base64.getEncoder().encodeToString(sig.sign()));
		System.out.println("Signiert: " + out);
	}
}
