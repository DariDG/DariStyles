package com.dari.daristyles.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Zeichnet einen sich drehenden 3D-Block (oder gekreuzte Flächen wie bei Feuer) direkt mit Texturen –
 * ohne Welt und ohne dass der Style schon aktiv sein muss. So zeigt die Vorschau beim Drüberfahren
 * auch Styles, die erst beim Schließen des Menüs per Resourcepack geladen werden.
 *
 * Technik: Bei paralleler Projektion wird jede Würfelseite zu einem Parallelogramm. Das ist eine affine
 * Abbildung des Textur-Quadrats – die lässt sich als 2D-Matrix auf den GUI-Stapel legen und dann
 * ganz normal "blitten".
 */
public final class CubePreview {

	/** Texturen der sechs Seiten (null = Seite weglassen) und optionale Färbung pro Seite. */
	public record Faces(Identifier top, Identifier bottom, Identifier side, @Nullable Identifier sideOverlay,
						int topTint, int sideOverlayTint) {
		public static Faces all(Identifier tex) {
			return new Faces(tex, tex, tex, null, -1, -1);
		}
	}

	private static final Map<Identifier, int[]> SIZES = new HashMap<>();

	private CubePreview() {
	}

	/** Breite/Höhe einer Textur (für animierte Streifen: erstes Bild). Einmal gelesen, dann gemerkt. */
	private static int[] size(Identifier id) {
		return SIZES.computeIfAbsent(id, key -> {
			try {
				var res = Minecraft.getInstance().getResourceManager().getResource(key);
				if (res.isPresent()) {
					try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
						return new int[]{img.getWidth(), img.getHeight()};
					}
				}
			} catch (Exception ignored) {
			}
			return new int[]{16, 16};
		});
	}

	/** Gibt es diese Textur? (Styles enthalten nicht immer alle Seiten → sonst Vanilla nehmen.) */
	public static boolean exists(Identifier id) {
		return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
	}

	/** Drehender Würfel, Mittelpunkt (cx, cy), Kantenlänge in Pixeln. */
	public static void cube(GuiGraphicsExtractor g, Faces faces, int cx, int cy, float edge, float yawDeg, float pitchDeg) {
		float yaw = yawDeg * Mth.DEG_TO_RAD, pitch = pitchDeg * Mth.DEG_TO_RAD;
		// Seiten: Mitte, Normale, "oben"-Richtung der Textur
		Vector3f up = new Vector3f(0, 1, 0);
		Vector3f[] normals = {new Vector3f(0, 0, 1), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), new Vector3f(-1, 0, 0)};
		int shadeA = 0xFFC8C8C8, shadeB = 0xFF9A9A9A;
		for (int i = 0; i < normals.length; i++) {
			Vector3f n = normals[i];
			Vector3f right = new Vector3f(up).cross(n);
			Vector3f topLeft = new Vector3f(n).mul(0.5F).add(new Vector3f(up).mul(0.5F)).sub(new Vector3f(right).mul(0.5F));
			int shade = (i % 2 == 0) ? shadeA : shadeB;
			face(g, faces.side(), topLeft, right, new Vector3f(up).negate(), n, cx, cy, edge, yaw, pitch, shade);
			if (faces.sideOverlay() != null) {
				face(g, faces.sideOverlay(), topLeft, right, new Vector3f(up).negate(), n, cx, cy, edge, yaw, pitch,
						multiply(faces.sideOverlayTint(), shade));
			}
		}
		// Oben (Textur-"unten" zeigt nach Süden) und unten
		face(g, faces.top(), new Vector3f(-0.5F, 0.5F, -0.5F), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1),
				new Vector3f(0, 1, 0), cx, cy, edge, yaw, pitch, faces.topTint());
		face(g, faces.bottom(), new Vector3f(-0.5F, -0.5F, 0.5F), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1),
				new Vector3f(0, -1, 0), cx, cy, edge, yaw, pitch, 0xFF707070);
	}

	/** Zwei gekreuzte, beidseitige Flächen (wie Feuer/Spinnennetz in der Welt), animiert. */
	public static void cross(GuiGraphicsExtractor g, Identifier tex, int cx, int cy, float edge, float yawDeg, float pitchDeg, int frame) {
		float yaw = yawDeg * Mth.DEG_TO_RAD, pitch = pitchDeg * Mth.DEG_TO_RAD;
		for (int i = 0; i < 2; i++) {
			float a = (i * 90 + 45) * Mth.DEG_TO_RAD;
			Vector3f right = new Vector3f(Mth.cos(a), 0, Mth.sin(a));
			Vector3f topLeft = new Vector3f(right).mul(-0.5F).add(0, 0.5F, 0);
			faceFrame(g, tex, topLeft, right, new Vector3f(0, -1, 0), cx, cy, edge, yaw, pitch, -1, frame);
		}
	}

	private static void face(GuiGraphicsExtractor g, Identifier tex, Vector3f topLeft, Vector3f right, Vector3f down, Vector3f normal,
							 int cx, int cy, float edge, float yaw, float pitch, int color) {
		if (rotate(new Vector3f(normal), yaw, pitch).z <= 0.001F) {
			return; // zeigt vom Betrachter weg
		}
		faceFrame(g, tex, topLeft, right, down, cx, cy, edge, yaw, pitch, color, 0);
	}

	private static void faceFrame(GuiGraphicsExtractor g, Identifier tex, Vector3f topLeft, Vector3f right, Vector3f down,
								  int cx, int cy, float edge, float yaw, float pitch, int color, int frame) {
		Vector3f o = rotate(new Vector3f(topLeft), yaw, pitch);
		Vector3f a = rotate(new Vector3f(right), yaw, pitch);
		Vector3f b = rotate(new Vector3f(down), yaw, pitch);
		// Bildschirm: x nach rechts, y nach unten → y spiegeln. Textur wird als 16x16 geblittet → durch 16 teilen.
		Matrix3x2f m = new Matrix3x2f(
				a.x * edge / 16F, -a.y * edge / 16F,
				b.x * edge / 16F, -b.y * edge / 16F,
				cx + o.x * edge, cy - o.y * edge);
		int[] s = size(tex);
		int frames = s[1] > s[0] && s[1] % s[0] == 0 ? s[1] / s[0] : 1;
		int f = Math.floorMod(frame, frames);
		g.pose().pushMatrix();
		g.pose().mul(m);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0, 16F * f, 16, 16, 16, 16, 16, 16 * frames, color);
		g.pose().popMatrix();
	}

	private static Vector3f rotate(Vector3f v, float yaw, float pitch) {
		v.rotateY(yaw);
		v.rotateX(pitch);
		return v;
	}

	private static int multiply(int a, int b) {
		int r = ((a >> 16 & 255) * (b >> 16 & 255)) / 255;
		int g = ((a >> 8 & 255) * (b >> 8 & 255)) / 255;
		int bl = ((a & 255) * (b & 255)) / 255;
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}
}
