package com.dari.daristyles.gui;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.gui.StyleEntry.Tex;
import com.dari.daristyles.gui.widget.DariSlider;
import com.dari.daristyles.gui.widget.DariToggle;
import com.dari.daristyles.style.CrystalMix;
import com.dari.daristyles.style.CrystalStyle;
import com.dari.daristyles.style.CrystalStyles;
import com.dari.daristyles.style.PackStyle;
import com.dari.daristyles.style.PackStyles;
import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Der Mixer-Tab: eigene Kombinationen bauen.
 * <ul>
 *   <li><b>Werkzeuge</b> – jedes Schwert / jede Axt / Spitzhacke pro Material aus einem anderen Style</li>
 *   <li><b>Kristall</b> – Glas, Kern und Sockel aus verschiedenen Kristall-Styles</li>
 *   <li><b>Hotbar</b> – Leiste, Auswahlrahmen und Zweite-Hand-Felder einzeln</li>
 *   <li><b>Farbe</b> – eine eigene Farbe über Kristall oder Items legen</li>
 * </ul>
 * Aufbau: oben Abschnitts-Knöpfe, darunter Plätze (Kacheln). Klick auf einen Platz → Auswahl-Liste.
 */
final class MixerPanel {

	private enum Section { TOOLS, CRYSTAL, HOTBAR, COLOR }

	/** Ein Platz (Übersicht) oder eine Auswahl-Option (Liste). */
	private record Tile(String id, Component name, Component sub, int accent, Tex icon) {
	}

	private static final String[] TOOLS = {"sword", "axe", "pickaxe"};
	private static final String[] MATERIALS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
	private static final String[] HOTBAR_PARTS = {"hotbar", "hotbar_selection", "hotbar_offhand_left", "hotbar_offhand_right"};
	private static final int[][] HOTBAR_SIZES = {{182, 22}, {24, 23}, {29, 24}, {29, 24}};
	/** Kategorien, die eingefärbt werden können (Items mit flacher Textur + Kristall). */
	private static final String[] COLOR_TARGETS = {"crystal", "totem", "pearl", "wind_charge", "gap", "sword", "axe", "pickaxe", "mace", "cobweb"};
	private static final String STANDARD = "standard";

	private static final int TILE_H = 28, GAP = 4, CHIP_H = 16, ICON_CELL = 40;

	private final IntSupplier accent;
	private final CrystalPreview crystalPreview = new CrystalPreview();
	private final ItemPreview itemPreview = new ItemPreview();
	private final long openedAt = Util.getMillis();

	private Section section = Section.TOOLS;
	/** Gerade bearbeiteter Platz ("sword/diamond", "core", "hotbar_selection") oder null = Übersicht. */
	private @Nullable String slot;
	private String colorTarget = "crystal";
	private int hue, saturation = 70, brightness = 100;

	private int gx, gy, gw, gh, px, py, pw, ph;
	private double scroll;
	private List<Tile> tiles = List.of();
	private @Nullable Tile hovered;

	private DariSlider hueSlider, satSlider, briSlider;
	private DariToggle colorToggle;
	private @Nullable AbstractWidget activeWidget;

	MixerPanel(IntSupplier accent) {
		this.accent = accent;
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	// ------------------------------------------------------------------ Layout

	void layout(int gridX, int gridY, int gridW, int gridH, int prevX, int prevY, int prevW, int prevH) {
		gx = gridX;
		gy = gridY;
		gw = gridW;
		gh = gridH;
		px = prevX;
		py = prevY;
		pw = prevW;
		ph = prevH;
		int wx = px + 6, ww = pw - 12, bottom = py + ph;
		briSlider = new DariSlider(wx, bottom - 22, ww, Component.translatable("gui.daristyles.mixer.brightness"), 10, 100,
				() -> brightness, v -> { brightness = v; applyColor(); }, accent, "%", 5);
		satSlider = new DariSlider(wx, bottom - 46, ww, Component.translatable("gui.daristyles.mixer.saturation"), 0, 100,
				() -> saturation, v -> { saturation = v; applyColor(); }, accent, "%", 5);
		hueSlider = new DariSlider(wx, bottom - 70, ww, Component.translatable("gui.daristyles.mixer.hue"), 0, 360,
				() -> hue, v -> { hue = v; applyColor(); }, accent, "°", 5);
		colorToggle = new DariToggle(wx, bottom - 86, ww, Component.translatable("gui.daristyles.mixer.color_on"),
				DariConfig.get().tints.containsKey(colorTarget), on -> {
					if (on) {
						applyColor();
					} else {
						DariConfig.get().tints.remove(colorTarget);
					}
				}, accent);
		loadColor();
		rebuild();
	}

	private int contentY() {
		return gy + CHIP_H + 6 + (slot != null ? 16 : 0);
	}

	private int contentH() {
		return gy + gh - contentY();
	}

	/** Auswahl-Liste eines Platzes: nur Vorschaubilder, keine Namen. */
	private boolean iconMode() {
		return slot != null;
	}

	private int columns() {
		return iconMode() ? Math.max(1, (gw - 6 + GAP) / (ICON_CELL + GAP)) : gw >= 280 ? 2 : 1;
	}

	private int tileW() {
		return iconMode() ? ICON_CELL : (gw - 6 - (columns() - 1) * GAP) / columns();
	}

	private int tileH() {
		return iconMode() ? ICON_CELL : TILE_H;
	}

	// ------------------------------------------------------------------ Kacheln je Abschnitt

	private void rebuild() {
		List<Tile> list = new ArrayList<>();
		DariConfig cfg = DariConfig.get();
		switch (section) {
			case TOOLS -> {
				if (slot == null) {
					for (String tool : TOOLS) {
						for (String mat : MATERIALS) {
							String key = tool + "/" + mat;
							PackStyle style = StyleRouter.tool(tool, mat);
							list.add(new Tile(key, toolName(tool, mat), choiceName(cfg.toolMix.get(key), tool),
									style != null ? style.accent() : DariUi.BRAND, Tex.frame(toolTexture(tool, mat, style), style != null ? style.frames() : 1)));
						}
					}
				} else {
					String tool = slot.substring(0, slot.indexOf('/')), mat = slot.substring(slot.indexOf('/') + 1);
					list.add(standardTile(Tex.frame(toolTexture(tool, mat, StyleRouter.find(tool, cfg.style(tool))), 1)));
					list.add(vanillaTile(Tex.frame(toolTexture(tool, mat, null), 1)));
					for (PackStyle s : PackStyles.get(tool)) {
						if (s.has(mat)) {
							list.add(new Tile(s.id(), s.displayName(), Component.empty(), s.accent(), Tex.frame(toolTexture(tool, mat, s), s.frames())));
						}
					}
				}
			}
			case CRYSTAL -> {
				if (slot == null) {
					boolean active = CrystalMix.ID.equals(cfg.crystalStyle);
					list.add(new Tile("toggle", Component.translatable("gui.daristyles.mixer.use_mix"),
							Component.translatable(active ? "gui.daristyles.mixer.on" : "gui.daristyles.mixer.off"),
							active ? 0xFF4ADE80 : DariUi.TEXT_DISABLED, crystalIcon(CrystalMix.part("core"), "core")));
					for (String part : CrystalMix.PARTS) {
						CrystalStyle s = CrystalStyles.byId(CrystalMix.part(part));
						list.add(new Tile(part, Component.translatable("gui.daristyles.mixer.part." + part),
								Component.translatable("vanilla".equals(s.id()) ? "gui.daristyles.vanilla" : "gui.daristyles.mixer.custom"), s.accent(), crystalIcon(s.id(), part)));
					}
				} else {
					for (CrystalStyle s : CrystalStyles.ALL) {
						list.add(new Tile(s.id(), s.displayName(), Component.empty(), s.accent(), crystalIcon(s.id(), slot)));
					}
				}
			}
			case HOTBAR -> {
				if (slot == null) {
					for (int i = 0; i < HOTBAR_PARTS.length; i++) {
						String part = HOTBAR_PARTS[i];
						PackStyle s = StyleRouter.hotbarPart(part);
						list.add(new Tile(part, Component.translatable("gui.daristyles.mixer.part." + part), choiceName(cfg.hotbarMix.get(part), "hotbar"),
								s != null ? s.accent() : DariUi.BRAND, hotbarTex(part, s, i)));
					}
				} else {
					int i = indexOf(HOTBAR_PARTS, slot);
					list.add(standardTile(hotbarTex(slot, StyleRouter.find("hotbar", cfg.style("hotbar")), i)));
					list.add(vanillaTile(hotbarTex(slot, null, i)));
					for (PackStyle s : PackStyles.get("hotbar")) {
						if (s.has(slot)) {
							list.add(new Tile(s.id(), s.displayName(), Component.empty(), s.accent(), hotbarTex(slot, s, i)));
						}
					}
				}
			}
			case COLOR -> {
				for (String target : COLOR_TARGETS) {
					Integer tint = cfg.tints.get(target);
					list.add(new Tile(target, Component.translatable("gui.daristyles.category." + target),
							Component.translatable(tint != null ? "gui.daristyles.mixer.on" : "gui.daristyles.mixer.off"),
							tint != null ? 0xFF000000 | tint : DariUi.TEXT_DISABLED, targetIcon(target)));
				}
			}
		}
		tiles = list;
		scroll = Mth.clamp(scroll, 0, maxScroll());
	}

	private Tile standardTile(Tex icon) {
		return new Tile(STANDARD, Component.translatable("gui.daristyles.mixer.default"),
				Component.translatable("gui.daristyles.mixer.default.desc"), DariUi.TEXT_MUTED, icon);
	}

	private Tile vanillaTile(Tex icon) {
		return new Tile("vanilla", Component.translatable("gui.daristyles.vanilla"), Component.empty(), DariUi.BRAND, icon);
	}

	private static Component toolName(String tool, String mat) {
		return Component.translatable("gui.daristyles.material." + mat).append(" ").append(Component.translatable("gui.daristyles.tool." + tool));
	}

	/** Anzeige der Mixer-Auswahl eines Platzes: "Standard", "Vanilla" oder "Eigener Style" (keine Namen). */
	private static Component choiceName(@Nullable String id, String category) {
		if (id == null) {
			return Component.translatable("gui.daristyles.mixer.default");
		}
		PackStyle s = StyleRouter.find(category, id);
		return Component.translatable(s == null ? "gui.daristyles.vanilla" : "gui.daristyles.mixer.custom");
	}

	private static Identifier toolTexture(String tool, String mat, @Nullable PackStyle style) {
		if (style != null && style.has(mat)) {
			return DariStylesClient.id("textures/item/" + tool + "/" + style.id() + "/" + mat + ".png");
		}
		return Identifier.withDefaultNamespace("textures/item/" + mat + "_" + tool + ".png");
	}

	/** Ausschnitt des Kristall-Teils (Glas-Vorderseite / Kern-Vorderseite / Sockel-Vorderseite) als Symbol. */
	private static Tex crystalIcon(String styleId, String part) {
		CrystalStyle s = CrystalStyles.byId(styleId);
		Identifier tex = s.texture() != null && !CrystalMix.ID.equals(s.id()) ? s.texture()
				: Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
		return switch (part) {
			case "glass" -> new Tex(tex, 8, 8, 8, 8, 64, 32);
			case "base" -> new Tex(tex, 12, 28, 12, 4, 64, 32);
			default -> new Tex(tex, 40, 8, 8, 8, 64, 32);
		};
	}

	private static Tex hotbarTex(String part, @Nullable PackStyle style, int index) {
		int[] size = HOTBAR_SIZES[Math.max(0, index)];
		Identifier id = style != null && style.has(part)
				? DariStylesClient.id("textures/gui/sprites/hotbar/" + style.id() + "/" + part + ".png")
				: Identifier.withDefaultNamespace("textures/gui/sprites/hud/" + part + ".png");
		return Tex.full(id, size[0], size[1]);
	}

	private static Tex targetIcon(String target) {
		String path = switch (target) {
			case "crystal" -> "textures/item/end_crystal.png";
			case "totem" -> "textures/item/totem_of_undying.png";
			case "pearl" -> "textures/item/ender_pearl.png";
			case "wind_charge" -> "textures/item/wind_charge.png";
			case "gap" -> "textures/item/golden_apple.png";
			case "sword" -> "textures/item/diamond_sword.png";
			case "axe" -> "textures/item/diamond_axe.png";
			case "pickaxe" -> "textures/item/diamond_pickaxe.png";
			case "mace" -> "textures/item/mace.png";
			default -> "textures/block/cobweb.png";
		};
		return new Tex(Identifier.withDefaultNamespace(path), 0, 0, 16, 16, 16, 16);
	}

	private static int indexOf(String[] arr, String v) {
		for (int i = 0; i < arr.length; i++) {
			if (arr[i].equals(v)) {
				return i;
			}
		}
		return 0;
	}

	// ------------------------------------------------------------------ Farbe

	private void loadColor() {
		Integer rgb = DariConfig.get().tints.get(colorTarget);
		if (rgb != null) {
			float[] hsv = rgbToHsv(rgb);
			hue = Math.round(hsv[0] * 360);
			saturation = Math.round(hsv[1] * 100);
			brightness = Math.max(10, Math.round(hsv[2] * 100));
		} else {
			hue = 0;
			saturation = 70;
			brightness = 100;
		}
		if (hueSlider != null) {
			hueSlider.setIntValue(hue);
			satSlider.setIntValue(saturation);
			briSlider.setIntValue(brightness);
		}
	}

	private void applyColor() {
		DariConfig.get().tints.put(colorTarget, hsvToRgb(hue / 360.0F, saturation / 100.0F, brightness / 100.0F));
		rebuild();
	}

	static int hsvToRgb(float h, float s, float v) {
		float r, g, b;
		int i = (int) Math.floor(h * 6) % 6;
		float f = h * 6 - (float) Math.floor(h * 6), p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
	}

	static float[] rgbToHsv(int rgb) {
		float r = (rgb >> 16 & 255) / 255.0F, g = (rgb >> 8 & 255) / 255.0F, b = (rgb & 255) / 255.0F;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h = 0;
		if (d > 0) {
			if (max == r) {
				h = ((g - b) / d) % 6;
			} else if (max == g) {
				h = (b - r) / d + 2;
			} else {
				h = (r - g) / d + 4;
			}
			h /= 6;
			if (h < 0) {
				h += 1;
			}
		}
		return new float[]{h, max == 0 ? 0 : d / max, max};
	}

	// ------------------------------------------------------------------ Zeichnen

	void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Font font = font();
		// Abschnitts-Knöpfe
		int x = gx;
		for (Section s : Section.values()) {
			Component label = Component.translatable("gui.daristyles.mixer." + s.name().toLowerCase(java.util.Locale.ROOT));
			int w = font.width(label) + 14;
			boolean sel = s == section;
			boolean hover = DariUi.inside(mouseX, mouseY, x, gy, w, CHIP_H);
			DariUi.roundRect(g, x, gy, w, CHIP_H, sel ? DariUi.PANEL_HOVER : hover ? DariUi.PANEL_LIGHT : DariUi.withAlpha(DariUi.PANEL_LIGHT, 0x90),
					sel ? accent.getAsInt() : 0);
			g.text(font, label, x + 7, gy + 4, sel ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
			x += w + 4;
		}
		if (slot != null) {
			Component back = Component.translatable("gui.daristyles.mixer.back");
			boolean hover = DariUi.inside(mouseX, mouseY, gx, gy + CHIP_H + 4, font.width(back) + 4, 12);
			g.text(font, back, gx + 2, gy + CHIP_H + 6, hover ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
			Component title = slotTitle();
			g.text(font, title, gx + gw - 6 - font.width(title), gy + CHIP_H + 6, accent.getAsInt(), false);
		}

		// Kacheln
		hovered = null;
		int cy = contentY(), ch = contentH(), tw = tileW(), th = tileH(), cols = columns();
		String current = currentChoice();
		g.enableScissor(gx, cy, gx + gw, cy + ch);
		for (int i = 0; i < tiles.size(); i++) {
			Tile t = tiles.get(i);
			int tx = gx + (i % cols) * (tw + GAP);
			int ty = cy + (i / cols) * (th + GAP) - (int) scroll;
			if (ty + th < cy || ty > cy + ch) {
				continue;
			}
			boolean hover = DariUi.inside(mouseX, mouseY, tx, ty, tw, th) && mouseY >= cy && mouseY < cy + ch;
			if (hover) {
				hovered = t;
			}
			boolean selected = current != null && current.equals(t.id());
			if (iconMode()) {
				DariUi.roundRect(g, tx, ty, tw, th, hover ? DariUi.PANEL_HOVER : DariUi.PANEL_LIGHT,
						selected ? t.accent() : hover ? DariUi.lerpColor(DariUi.BORDER, t.accent(), 0.5F) : 0);
				if (t.id().equals(STANDARD)) {
					// "Standard" = wie in der Kategorie: kleines "S" in der Ecke, damit man es erkennt
					g.text(font, "S", tx + 3, ty + 2, DariUi.TEXT_MUTED, false);
				}
				StylesScreen.drawFit(g, t.icon(), tx + 4, ty + 4, tw - 8, th - 8);
				if (selected) {
					DariUi.roundRect(g, tx + tw - 8, ty + 3, 5, 5, t.accent(), 0);
				}
				continue;
			}
			DariUi.roundRect(g, tx, ty, tw, TILE_H, hover || selected ? DariUi.PANEL_HOVER : DariUi.PANEL_LIGHT,
					selected ? t.accent() : hover ? DariUi.BORDER : 0);
			DariUi.roundRect(g, tx + 5, ty + 5, 18, 18, DariUi.withAlpha(t.accent(), 0x40), 0);
			StylesScreen.drawFit(g, t.icon(), tx + 6, ty + 6, 16, 16);
			int maxText = tw - 34;
			g.text(font, cut(font, t.name().getString(), maxText), tx + 28, ty + 5, selected ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
			g.text(font, cut(font, t.sub().getString(), maxText), tx + 28, ty + 16, DariUi.withAlpha(DariUi.TEXT_MUTED, 0xB0), false);
		}
		g.disableScissor();
		int content = rowsHeight();
		if (content > ch) {
			int barH = Math.max(16, ch * ch / content);
			int barY = cy + (int) ((ch - barH) * (scroll / Math.max(1, content - ch)));
			g.fill(gx + gw - 3, barY, gx + gw - 1, barY + barH, DariUi.BORDER);
		}

		renderPreview(g, mouseX, mouseY, delta);
	}

	private static String cut(Font font, String s, int max) {
		return font.width(s) <= max ? s : font.plainSubstrByWidth(s, max - font.width("…")) + "…";
	}

	private Component slotTitle() {
		return switch (section) {
			case TOOLS -> toolName(slot.substring(0, slot.indexOf('/')), slot.substring(slot.indexOf('/') + 1));
			default -> Component.translatable("gui.daristyles.mixer.part." + slot);
		};
	}

	/** Welche Kachel als "gewählt" markiert wird. */
	private @Nullable String currentChoice() {
		DariConfig cfg = DariConfig.get();
		if (section == Section.COLOR) {
			return colorTarget;
		}
		if (slot == null) {
			return null;
		}
		return switch (section) {
			case TOOLS -> cfg.toolMix.getOrDefault(slot, STANDARD);
			case HOTBAR -> cfg.hotbarMix.getOrDefault(slot, STANDARD);
			case CRYSTAL -> CrystalMix.part(slot);
			default -> null;
		};
	}

	private void renderPreview(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int boxH = section == Section.COLOR ? ph - 92 : ph;
		DariUi.roundRect(g, px, py, pw, boxH, DariUi.PANEL_LIGHT, DariUi.BORDER);
		int acc = accent.getAsInt();
		g.fillGradient(px + 2, py + boxH / 2, px + pw - 2, py + boxH - 2, DariUi.withAlpha(acc, 0), DariUi.withAlpha(acc, 0x38));
		float age = (Util.getMillis() - openedAt) / 50.0F;
		int x0 = px + 2, y0 = py + 2, x1 = px + pw - 2, y1 = py + boxH - 2;

		switch (section) {
			case TOOLS -> {
				String key = slot != null ? slot : hovered != null ? hovered.id() : "sword/diamond";
				String tool = key.substring(0, key.indexOf('/')), mat = key.substring(key.indexOf('/') + 1);
				String overrideId = slot != null && hovered != null
						? (hovered.id().equals(STANDARD) ? DariConfig.get().style(tool) : hovered.id())
						: null;
				if (!itemPreview.render(g, x0, y0, x1, y1, ItemPreview.item(mat + "_" + tool), age, overrideId != null ? key : null, overrideId)) {
					StylesScreen.drawFit(g, Tex.frame(toolTexture(tool, mat, StyleRouter.tool(tool, mat)), 1), x0 + 8, y0 + 8, x1 - x0 - 16, y1 - y0 - 16);
				}
			}
			case CRYSTAL -> {
				// Vorschau beim Drüberfahren: Teil vorübergehend tauschen und Mix neu bauen
				String part = slot, hoverId = slot != null && hovered != null ? hovered.id() : null;
				if (hoverId != null && !hoverId.equals(CrystalMix.part(part))) {
					String old = DariConfig.get().crystalMix.get(part);
					DariConfig.get().crystalMix.put(part, hoverId);
					CrystalMix.markDirty();
					CrystalMix.texture(); // sofort mit Hover-Teil bauen
					DariConfig.get().crystalMix.put(part, old == null ? "vanilla" : old);
					previewDirtyAfterHover = true;
				} else if (previewDirtyAfterHover) {
					previewDirtyAfterHover = false;
					CrystalMix.markDirty();
				}
				crystalPreview.render(g, x0, y0, x1, y1, age, false, CrystalMix.ID);
			}
			case HOTBAR -> renderHotbarPreview(g, x0, y0, x1, y1);
			case COLOR -> {
				if (colorTarget.equals("crystal")) {
					crystalPreview.render(g, x0, y0, x1, y1, age, false);
				} else {
					String item = switch (colorTarget) {
						case "totem" -> "totem_of_undying";
						case "pearl" -> "ender_pearl";
						case "gap" -> "golden_apple";
						case "sword", "axe", "pickaxe" -> "diamond_" + colorTarget;
						default -> colorTarget;
					};
					itemPreview.render(g, x0, y0, x1, y1, ItemPreview.item(item), age);
				}
				colorToggle.extractRenderState(g, mouseX, mouseY, delta);
				hueSlider.extractRenderState(g, mouseX, mouseY, delta);
				satSlider.extractRenderState(g, mouseX, mouseY, delta);
				briSlider.extractRenderState(g, mouseX, mouseY, delta);
			}
		}
	}

	/** Setzt die Hotbar aus den (ggf. überfahrenen) Teilen zusammen. */
	private void renderHotbarPreview(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		Tex[] parts = new Tex[HOTBAR_PARTS.length];
		for (int i = 0; i < HOTBAR_PARTS.length; i++) {
			String part = HOTBAR_PARTS[i];
			PackStyle style = StyleRouter.hotbarPart(part);
			if (slot != null && slot.equals(part) && hovered != null) {
				style = hovered.id().equals(STANDARD) ? StyleRouter.find("hotbar", DariConfig.get().style("hotbar"))
						: StyleRouter.find("hotbar", hovered.id());
				if (style != null && !style.has(part)) {
					style = null;
				}
			}
			parts[i] = hotbarTex(part, style, i);
		}
		int w = x1 - x0 - 10;
		float s = w / 182.0F;
		int bx = x0 + 5, by = (y0 + y1) / 2 - Math.round(11 * s);
		StylesScreen.drawFitExact(g, parts[0], bx, by, Math.round(182 * s), Math.round(22 * s));
		StylesScreen.drawFitExact(g, parts[1], bx - Math.round(s), by - Math.round(s), Math.round(24 * s), Math.round(23 * s));
		int oy = by + Math.round(30 * s);
		StylesScreen.drawFitExact(g, parts[2], bx, oy, Math.round(29 * s), Math.round(24 * s));
		StylesScreen.drawFitExact(g, parts[3], bx + w - Math.round(29 * s), oy, Math.round(29 * s), Math.round(24 * s));
	}

	private boolean previewDirtyAfterHover;

	private int rowsHeight() {
		int rows = (tiles.size() + columns() - 1) / columns();
		return rows * (tileH() + GAP) - GAP;
	}

	private int maxScroll() {
		return Math.max(0, rowsHeight() - contentH());
	}

	// ------------------------------------------------------------------ Eingabe

	boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		Font font = font();
		if (section == Section.COLOR) {
			for (AbstractWidget w : new AbstractWidget[]{colorToggle, hueSlider, satSlider, briSlider}) {
				if (w.mouseClicked(event, doubleClick)) {
					activeWidget = w;
					rebuild();
					return true;
				}
			}
		}
		// Abschnitte
		int x = gx;
		for (Section s : Section.values()) {
			int w = font.width(Component.translatable("gui.daristyles.mixer." + s.name().toLowerCase(java.util.Locale.ROOT))) + 14;
			if (DariUi.inside(mx, my, x, gy, w, CHIP_H)) {
				section = s;
				slot = null;
				scroll = 0;
				rebuild();
				click();
				return true;
			}
			x += w + 4;
		}
		if (slot != null && DariUi.inside(mx, my, gx, gy + CHIP_H + 4, font.width(Component.translatable("gui.daristyles.mixer.back")) + 4, 12)) {
			slot = null;
			scroll = 0;
			rebuild();
			click();
			return true;
		}
		if (hovered != null) {
			onTile(hovered.id());
			click();
			return true;
		}
		return false;
	}

	private void onTile(String id) {
		DariConfig cfg = DariConfig.get();
		switch (section) {
			case TOOLS, HOTBAR -> {
				if (slot == null) {
					slot = id;
					scroll = 0;
				} else {
					var map = section == Section.TOOLS ? cfg.toolMix : cfg.hotbarMix;
					if (id.equals(STANDARD)) {
						map.remove(slot);
					} else {
						map.put(slot, id);
					}
				}
			}
			case CRYSTAL -> {
				if (slot == null) {
					if (id.equals("toggle")) {
						cfg.crystalStyle = CrystalMix.ID.equals(cfg.crystalStyle) ? "vanilla" : CrystalMix.ID;
					} else {
						slot = id;
						scroll = 0;
					}
				} else {
					cfg.crystalMix.put(slot, id);
					cfg.crystalStyle = CrystalMix.ID; // ein Teil gewählt → Mix einschalten
					CrystalMix.markDirty();
				}
			}
			case COLOR -> {
				colorTarget = id;
				loadColor();
				colorToggle = new DariToggle(colorToggle.getX(), colorToggle.getY(), colorToggle.getWidth(),
						Component.translatable("gui.daristyles.mixer.color_on"), cfg.tints.containsKey(colorTarget), on -> {
							if (on) {
								applyColor();
							} else {
								DariConfig.get().tints.remove(colorTarget);
								rebuild();
							}
						}, accent);
			}
		}
		DariConfig.save();
		rebuild();
	}

	private static void click() {
		AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
	}

	boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return activeWidget != null && activeWidget.mouseDragged(event, dx, dy);
	}

	boolean mouseReleased(MouseButtonEvent event) {
		if (activeWidget != null) {
			activeWidget.mouseReleased(event);
			activeWidget = null;
			DariConfig.save();
			return true;
		}
		return false;
	}

	boolean mouseScrolled(double mx, double my, double scrollY) {
		if (DariUi.inside(mx, my, gx, contentY(), gw, contentH())) {
			scroll = Mth.clamp(scroll - scrollY * 18, 0, maxScroll());
			return true;
		}
		return false;
	}
}
