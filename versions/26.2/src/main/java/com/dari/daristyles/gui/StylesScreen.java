package com.dari.daristyles.gui;

import com.dari.daristyles.DariStylesClient;
import com.dari.daristyles.VersionHooks;
import com.dari.daristyles.config.DariConfig;
import com.dari.daristyles.gui.StyleEntry.Tex;
import com.dari.daristyles.gui.widget.DariSlider;
import com.dari.daristyles.gui.widget.DariToggle;
import com.dari.daristyles.sky.SkyStyles;
import com.dari.daristyles.style.CrystalStyle;
import com.dari.daristyles.style.CrystalStyles;
import com.dari.daristyles.style.PackStyle;
import com.dari.daristyles.style.PackStyles;
import com.dari.daristyles.style.StyleRouter;
import com.dari.daristyles.update.UpdateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Das DariStyles-Menü (Hotkey B).
 *
 * <pre>
 * ┌───────────────────────────────────────────────────────────┐
 * │ DariStyles  PvP Styles                          ● Offline │  Kopfzeile
 * │ [◆][T][●][~][/][⚒][⛏][▣][#][▤][▭][☁]  Kategorie-Name     │  Kategorie-Tabs
 * ├──────────────────────────────────────┬────────────────────┤
 * │ Style-Kacheln (scrollbar)            │  Vorschau          │
 * │                                      │  Name / Text       │
 * └──────────────────────────────────────┴────────────────────┘
 * </pre>
 */
public class StylesScreen extends Screen {

	/** Wie die Vorschau einer Kategorie aussieht. */
	private enum Kind { CRYSTAL, ITEM, TOOL, GUI, SKY }

	/** Alle Kategorien – Reihenfolge = Reihenfolge der Tabs. */
	private enum Category {
		CRYSTAL("crystal", Kind.CRYSTAL, "textures/item/end_crystal.png"),
		TOTEM("totem", Kind.ITEM, "textures/item/totem_of_undying.png"),
		PEARL("pearl", Kind.ITEM, "textures/item/ender_pearl.png"),
		WIND_CHARGE("wind_charge", Kind.ITEM, "textures/item/wind_charge.png"),
		SWORD("sword", Kind.TOOL, "textures/item/diamond_sword.png"),
		AXE("axe", Kind.TOOL, "textures/item/diamond_axe.png"),
		PICKAXE("pickaxe", Kind.TOOL, "textures/item/diamond_pickaxe.png"),
		ANCHOR("anchor", Kind.ITEM, "textures/block/respawn_anchor_side4.png"),
		COBWEB("cobweb", Kind.ITEM, "textures/block/cobweb.png"),
		INVENTORY("inventory", Kind.GUI, "textures/item/bundle.png"),
		HOTBAR("hotbar", Kind.GUI, "textures/gui/sprites/hud/hotbar_selection.png"),
		SKY("sky", Kind.SKY, "textures/block/daylight_detector_top.png");

		final String key;
		final Kind kind;
		final Tex icon;

		Category(String key, Kind kind, String iconPath) {
			this.key = key;
			this.kind = kind;
			Identifier id = Identifier.withDefaultNamespace(iconPath);
			// Hotbar-Auswahl ist 24x23, alles andere 16x16 (erstes Bild)
			this.icon = key.equals("hotbar") ? Tex.full(id, 24, 23) : new Tex(id, 0, 0, 16, 16, 16, 16);
		}

		Component title() {
			return Component.translatable("gui.daristyles.category." + key);
		}
	}

	private static final String[] TOOL_MATERIALS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
	private static final Identifier VANILLA_CRYSTAL = Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");

	private static final int HEADER = 30;
	private static final int TAB = 22;
	private static final int TAB_GAP = 3;
	private static final int PAD = 8;
	private static final int PREVIEW_W = 150;
	private static final int TILE_H = 32;
	private static final int TILE_GAP = 4;

	/** Zuletzt offene Kategorie – bleibt beim Schließen und Wieder-Öffnen erhalten. */
	private static Category lastCategory = Category.CRYSTAL;

	private final CrystalPreview preview = new CrystalPreview();
	private final long openedAt = Util.getMillis();
	private final List<AbstractWidget> crystalWidgets = new ArrayList<>();

	private Category category = lastCategory;
	private List<StyleEntry> entries = List.of();

	// Layout (in init() berechnet, damit es bei jeder Fenstergröße passt)
	private int px, py, pw, ph;
	private int tabsY;
	private int gridX, gridY, gridW, gridH, columns;
	private int prevX, prevY, prevH;
	private int infoY;

	private int updateX, updateY, updateW;
	private int lastMouseX, lastMouseY;

	private double scroll;
	private boolean draggingPreview;
	/** Akzentfarbe gleitet weich zur Farbe des gewählten Styles. */
	private int accent = DariUi.BRAND;

	public StylesScreen() {
		super(Component.translatable("gui.daristyles.title"));
	}

	// ------------------------------------------------------------------ Daten je Kategorie

	private static List<StyleEntry> buildEntries(Category cat) {
		List<StyleEntry> list = new ArrayList<>();
		Component vName = Component.translatable("gui.daristyles.vanilla");
		Component vDesc = Component.translatable("gui.daristyles.vanilla.desc");
		switch (cat.kind) {
			case CRYSTAL -> {
				for (CrystalStyle s : CrystalStyles.ALL) {
					Identifier tex = s.texture() != null ? s.texture() : VANILLA_CRYSTAL;
					// Vorderseite des Kristall-Kerns: UV 40,8 – 8x8 in einer 64x32-Textur
					Tex icon = new Tex(tex, 40, 8, 8, 8, 64, 32);
					list.add(new StyleEntry(s.id(), s.displayName(), s.description(), s.accent(), icon, icon));
				}
			}
			case SKY -> {
				list.add(new StyleEntry("vanilla", vName, vDesc, 0xFF78A7FF, cat.icon, cat.icon));
				for (SkyStyles.SkyStyle s : SkyStyles.all()) {
					Tex p = Tex.full(s.preview(), 64, 64);
					list.add(new StyleEntry(s.id(), s.displayName(), s.description(), s.accent(), p, p));
				}
			}
			default -> {
				list.add(new StyleEntry("vanilla", vName, vDesc, DariUi.BRAND, cat.icon, vanillaPreview(cat)));
				for (PackStyle s : PackStyles.get(cat.key)) {
					Tex p = Tex.full(s.preview(), s.previewW(), s.previewH());
					list.add(new StyleEntry(s.id(), s.displayName(), s.description(), s.accent(), p, p));
				}
			}
		}
		return list;
	}

	private static Tex vanillaPreview(Category cat) {
		return switch (cat) {
			case INVENTORY -> new Tex(Identifier.withDefaultNamespace("textures/gui/container/inventory.png"), 0, 0, 176, 166, 256, 256);
			case HOTBAR -> Tex.full(Identifier.withDefaultNamespace("textures/gui/sprites/hud/hotbar.png"), 182, 22);
			default -> cat.icon;
		};
	}

	private static Identifier toolTexture(String category, PackStyle style, String material) {
		if (style != null && style.has(material)) {
			return DariStylesClient.id("textures/item/" + category + "/" + style.id() + "/" + material + ".png");
		}
		return Identifier.withDefaultNamespace("textures/item/" + material + "_" + category + ".png");
	}

	private static String selectedId(Category cat) {
		DariConfig cfg = DariConfig.get();
		return switch (cat.kind) {
			case CRYSTAL -> cfg.crystalStyle;
			case SKY -> cfg.skyStyle;
			default -> cfg.style(cat.key);
		};
	}

	private static void select(Category cat, String id) {
		DariConfig cfg = DariConfig.get();
		switch (cat.kind) {
			case CRYSTAL -> cfg.crystalStyle = id;
			case SKY -> cfg.skyStyle = id;
			default -> cfg.setStyle(cat.key, id);
		}
		if (cat == Category.ANCHOR || cat == Category.COBWEB) {
			VersionHooks.reloadChunks(); // Blöcke stecken in Chunk-Meshes → neu bauen lassen
		}
	}

	private StyleEntry selectedEntry() {
		String id = selectedId(category);
		for (StyleEntry e : entries) {
			if (e.id().equals(id)) {
				return e;
			}
		}
		return entries.isEmpty() ? null : entries.get(0);
	}

	private void switchCategory(Category cat) {
		category = cat;
		lastCategory = cat;
		entries = buildEntries(cat);
		scroll = 0;
		boolean crystals = cat.kind == Kind.CRYSTAL;
		for (AbstractWidget w : crystalWidgets) {
			w.visible = crystals;
			w.active = crystals;
		}
		clampScroll();
	}

	// ------------------------------------------------------------------ Layout

	@Override
	protected void init() {
		pw = Math.min(width - 16, 480);
		ph = Math.min(height - 16, 290);
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		tabsY = py + HEADER + 6;
		int contentY = tabsY + TAB + PAD;
		int contentH = py + ph - PAD - contentY;

		prevX = px + pw - PAD - PREVIEW_W;
		gridX = px + PAD;
		gridY = contentY;
		gridW = prevX - PAD - gridX;
		gridH = contentH;
		columns = gridW >= 290 ? 2 : 1;

		// Rechte Spalte (nur Kristalle): von unten nach oben Schalter, 2 Regler, Info-Text, Rest = 3D-Vorschau
		int bottom = py + ph - PAD;
		int toggleY = bottom - 12;
		int spinY = toggleY - 26;
		int sizeY = spinY - 24;
		infoY = sizeY - 30;
		prevY = contentY;
		prevH = Math.max(40, infoY - 4 - prevY);

		DariConfig cfg = DariConfig.get();
		int wx = prevX + 6;
		int ww = PREVIEW_W - 12;
		crystalWidgets.clear();
		crystalWidgets.add(addRenderableWidget(new DariSlider(wx, sizeY, ww, Component.translatable("gui.daristyles.option.size"),
				50, 150, () -> cfg.crystalScale, v -> cfg.crystalScale = v, () -> accent)));
		crystalWidgets.add(addRenderableWidget(new DariSlider(wx, spinY, ww, Component.translatable("gui.daristyles.option.spin"),
				0, 300, () -> cfg.crystalSpin, v -> cfg.crystalSpin = v, () -> accent)));
		crystalWidgets.add(addRenderableWidget(new DariToggle(wx, toggleY, ww, Component.translatable("gui.daristyles.option.bounce"),
				cfg.crystalBounce, v -> cfg.crystalBounce = v, () -> accent)));

		switchCategory(category);
		StyleEntry sel = selectedEntry();
		if (sel != null) {
			accent = sel.accent();
		}
	}

	private int tabX(int index) {
		return px + PAD + index * (TAB + TAB_GAP);
	}

	private Category tabAt(double mx, double my) {
		for (Category cat : Category.values()) {
			if (DariUi.inside(mx, my, tabX(cat.ordinal()), tabsY, TAB, TAB)) {
				return cat;
			}
		}
		return null;
	}

	private int rows() {
		return (entries.size() + columns - 1) / columns;
	}

	private int contentHeight() {
		return rows() * (TILE_H + TILE_GAP) - TILE_GAP;
	}

	private void clampScroll() {
		scroll = Mth.clamp(scroll, 0, Math.max(0, contentHeight() - gridH));
	}

	private int tileW() {
		return (gridW - 6 - (columns - 1) * TILE_GAP) / columns; // 6 px Platz für den Scrollbalken
	}

	/** Index der Kachel unter der Maus, oder -1. */
	private int tileAt(double mx, double my) {
		if (!DariUi.inside(mx, my, gridX, gridY, gridW, gridH)) {
			return -1;
		}
		int tw = tileW();
		int col = (int) ((mx - gridX) / (tw + TILE_GAP));
		int row = (int) ((my - gridY + scroll) / (TILE_H + TILE_GAP));
		if (col >= columns) {
			return -1;
		}
		if ((mx - gridX) - col * (tw + TILE_GAP) > tw || (my - gridY + scroll) - row * (TILE_H + TILE_GAP) > TILE_H) {
			return -1; // Lücke zwischen zwei Kacheln
		}
		int index = row * columns + col;
		return index < entries.size() ? index : -1;
	}

	// ------------------------------------------------------------------ Zeichnen

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		StyleEntry sel = selectedEntry();
		accent = DariUi.lerpColor(accent, sel != null ? sel.accent() : DariUi.BRAND, 0.15F);

		DariUi.roundRect(g, px, py, pw, ph, DariUi.PANEL, DariUi.BORDER);
		renderHeader(g);
		renderTabs(g, mouseX, mouseY);
		renderGrid(g, mouseX, mouseY);
		renderPreviewColumn(g, sel);

		super.extractRenderState(g, mouseX, mouseY, delta); // Regler & Schalter
	}

	private void renderHeader(GuiGraphicsExtractor g) {
		int ty = py + 11;
		Component dari = Component.literal("Dari").withStyle(ChatFormatting.BOLD);
		Component styles = Component.literal("Styles").withStyle(ChatFormatting.BOLD);
		g.text(font, dari, px + PAD + 2, ty, DariUi.TEXT, true);
		int dariW = font.width(dari);
		g.text(font, styles, px + PAD + 2 + dariW, ty, accent, true);
		g.text(font, Component.translatable("gui.daristyles.subtitle"),
				px + PAD + 2 + dariW + font.width(styles) + 10, ty, DariUi.TEXT_MUTED, false);

		// Netzwerk-Abzeichen: "Offline" oder "Nur Update-Check" – zeigt ehrlich, was die Mod tut
		boolean checks = DariConfig.get().updateCheck;
		Component offline = Component.translatable(checks ? "gui.daristyles.update_check" : "gui.daristyles.offline");
		int ow = font.width(offline) + 16;
		int ox = px + pw - PAD - ow;
		DariUi.roundRect(g, ox, ty - 4, ow, 16, DariUi.PANEL_LIGHT, DariUi.BORDER);
		DariUi.roundRect(g, ox + 5, ty + 1, 5, 5, checks ? 0xFF60A5FA : 0xFF4ADE80, 0);
		g.text(font, offline, ox + 13, ty, DariUi.TEXT_MUTED, false);

		// Update-Knopf links neben dem Abzeichen (nur wenn es etwas zu zeigen gibt)
		Component update = updateLabel();
		if (update != null) {
			int uw = font.width(update) + 12;
			updateX = ox - 6 - uw;
			updateW = uw;
			updateY = ty - 4;
			boolean clickable = UpdateManager.state() == UpdateManager.State.AVAILABLE;
			boolean hover = clickable && DariUi.inside(lastMouseX, lastMouseY, updateX, updateY, uw, 16);
			int fill = UpdateManager.state() == UpdateManager.State.FAILED ? 0xFF7F1D1D
					: clickable ? (hover ? DariUi.lerpColor(accent, 0xFFFFFFFF, 0.2F) : accent) : DariUi.PANEL_HOVER;
			DariUi.roundRect(g, updateX, updateY, uw, 16, fill, 0);
			g.text(font, update, updateX + 6, ty, clickable ? 0xFF111118 : DariUi.TEXT, false);
		} else {
			updateW = 0;
		}

		DariUi.hGradient(g, px + 1, py + HEADER, pw - 2, 1, accent, DariUi.withAlpha(accent, 0));
	}

	/** Text des Update-Knopfs je nach Zustand, oder null = keinen Knopf zeigen. */
	private static Component updateLabel() {
		return switch (UpdateManager.state()) {
			case AVAILABLE -> Component.translatable("gui.daristyles.update.available", UpdateManager.latestVersion());
			case DOWNLOADING -> Component.translatable("gui.daristyles.update.downloading");
			case READY -> Component.translatable("gui.daristyles.update.ready");
			case FAILED -> Component.translatable("gui.daristyles.update.failed");
			default -> null;
		};
	}

	private void renderTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Category hovered = tabAt(mouseX, mouseY);
		for (Category cat : Category.values()) {
			int x = tabX(cat.ordinal());
			boolean selected = cat == category;
			boolean hover = cat == hovered;
			int bg = selected ? DariUi.PANEL_HOVER : hover ? DariUi.PANEL_LIGHT : DariUi.withAlpha(DariUi.PANEL_LIGHT, 0x90);
			DariUi.roundRect(g, x, tabsY, TAB, TAB, bg, selected ? accent : 0);
			if (selected) {
				g.fill(x + 4, tabsY + TAB - 2, x + TAB - 4, tabsY + TAB - 1, accent);
			}
			drawFit(g, cat.icon, x + 3, tabsY + 3, 16, 16);
		}
		// Name der Kategorie (beim Drüberfahren die überfahrene)
		Category shown = hovered != null ? hovered : category;
		int labelX = tabX(Category.values().length) + 6;
		int count = shown == category ? entries.size() : -1;
		g.text(font, shown.title(), labelX, tabsY + 3, shown == category ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
		if (count >= 0) {
			g.text(font, Component.translatable("gui.daristyles.count", count), labelX, tabsY + 13,
					DariUi.TEXT_MUTED, false);
		}
	}

	private void renderGrid(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int hovered = tileAt(mouseX, mouseY);
		String selectedId = selectedId(category);
		int tw = tileW();

		g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
		for (int i = 0; i < entries.size(); i++) {
			StyleEntry e = entries.get(i);
			int x = gridX + (i % columns) * (tw + TILE_GAP);
			int y = gridY + (i / columns) * (TILE_H + TILE_GAP) - (int) scroll;
			if (y + TILE_H < gridY || y > gridY + gridH) {
				continue; // außerhalb des sichtbaren Bereichs
			}

			boolean selected = e.id().equals(selectedId);
			boolean hover = i == hovered;
			int bg = selected || hover ? DariUi.PANEL_HOVER : DariUi.PANEL_LIGHT;
			DariUi.roundRect(g, x, y, tw, TILE_H, bg, selected ? e.accent() : hover ? DariUi.BORDER : 0);

			DariUi.roundRect(g, x + 6, y + 6, 20, 20, DariUi.withAlpha(e.accent(), selected ? 0x60 : 0x30), 0);
			drawFit(g, e.icon(), x + 8, y + 8, 16, 16);

			int maxText = tw - 32 - 12;
			String name = e.name().getString();
			if (font.width(name) > maxText) {
				name = font.plainSubstrByWidth(name, maxText - font.width("…")) + "…";
			}
			g.text(font, name, x + 32, y + 8, selected ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
			DariUi.hGradient(g, x + 32, y + 21, Math.min(tw - 40, 50), 2, e.accent(), DariUi.withAlpha(e.accent(), 0));

			if (selected) {
				DariUi.roundRect(g, x + tw - 10, y + 5, 5, 5, e.accent(), 0);
			}
		}
		g.disableScissor();

		int content = contentHeight();
		if (content > gridH) {
			int barH = Math.max(16, gridH * gridH / content);
			int barY = gridY + (int) ((gridH - barH) * (scroll / (content - gridH)));
			g.fill(gridX + gridW - 3, barY, gridX + gridW - 1, barY + barH, DariUi.BORDER);
		}
	}

	private void renderPreviewColumn(GuiGraphicsExtractor g, StyleEntry sel) {
		boolean crystals = category.kind == Kind.CRYSTAL;
		// Ohne Regler (alle außer Kristalle) bekommt die Vorschau mehr Platz.
		int boxH = crystals ? prevH : (py + ph - PAD - 34) - prevY;
		int textY = crystals ? infoY : prevY + boxH + 6;

		DariUi.roundRect(g, prevX, prevY, PREVIEW_W, boxH, DariUi.PANEL_LIGHT, DariUi.BORDER);
		g.fillGradient(prevX + 2, prevY + boxH / 2, prevX + PREVIEW_W - 2, prevY + boxH - 2,
				DariUi.withAlpha(accent, 0x00), DariUi.withAlpha(accent, 0x38));

		if (crystals) {
			float age = (Util.getMillis() - openedAt) / 50.0F;
			preview.render(g, prevX + 2, prevY + 2, prevX + PREVIEW_W - 2, prevY + boxH - 2, age, false);
			Component hint = Component.translatable("gui.daristyles.drag_hint");
			g.text(font, hint, prevX + (PREVIEW_W - font.width(hint)) / 2, prevY + boxH - 12,
					DariUi.withAlpha(DariUi.TEXT_MUTED, 0xA0), false);
		} else if (category.kind == Kind.TOOL) {
			renderToolPreview(g, boxH);
		} else if (sel != null) {
			drawFit(g, sel.preview(), prevX + 10, prevY + 10, PREVIEW_W - 20, boxH - 20);
		}

		if (sel != null) {
			g.text(font, sel.name(), prevX + 6, textY, DariUi.TEXT, false);
			List<FormattedCharSequence> lines = font.split(sel.description(), PREVIEW_W - 12);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				g.text(font, lines.get(i), prevX + 6, textY + 11 + i * 9, DariUi.TEXT_MUTED, false);
			}
		}
	}

	/** Alle 7 Materialien (Holz bis Netherit) des gewählten Werkzeug-Styles; fehlende = Vanilla. */
	private void renderToolPreview(GuiGraphicsExtractor g, int boxH) {
		PackStyle style = StyleRouter.selected(category.key);
		int cols = 4;
		int cell = Math.min((PREVIEW_W - 16) / cols, (boxH - 16) / 2) / 16 * 16;
		int startY = prevY + (boxH - cell * 2) / 2;
		for (int i = 0; i < TOOL_MATERIALS.length; i++) {
			String mat = TOOL_MATERIALS[i];
			int row = i / cols;
			int inRow = row == 0 ? cols : TOOL_MATERIALS.length - cols;
			int x = prevX + (PREVIEW_W - cell * inRow) / 2 + (i % cols) * cell;
			int y = startY + row * cell;
			int frames = style != null && style.has(mat) ? style.frames() : 1;
			drawFit(g, Tex.frame(toolTexture(category.key, style, mat), frames), x, y, cell, cell);
		}
	}

	/**
	 * Zeichnet einen Textur-Ausschnitt so groß wie möglich in ein Rechteck – Seitenverhältnis bleibt,
	 * bei Pixel-Grafik wenn möglich ganzzahlig vergrößert (scharfe Pixel).
	 */
	private static void drawFit(GuiGraphicsExtractor g, Tex t, int x, int y, int w, int h) {
		float scale = Math.min(w / (float) t.w(), h / (float) t.h());
		if (scale >= 1.0F) {
			scale = (float) Math.floor(scale);
		}
		int dw = Math.max(1, Math.round(t.w() * scale));
		int dh = Math.max(1, Math.round(t.h() * scale));
		g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x + (w - dw) / 2, y + (h - dh) / 2, t.u(), t.v(), dw, dh,
				t.w(), t.h(), t.texW(), t.texH());
	}

	// ------------------------------------------------------------------ Eingabe

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true; // Regler/Schalter haben den Klick genommen
		}
		double mx = event.x(), my = event.y();

		if (updateW > 0 && UpdateManager.state() == UpdateManager.State.AVAILABLE
				&& DariUi.inside(mx, my, updateX, updateY, updateW, 16)) {
			UpdateManager.installAsync();
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}

		Category tab = tabAt(mx, my);
		if (tab != null) {
			if (tab != category) {
				switchCategory(tab);
			}
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}

		int tile = tileAt(mx, my);
		if (tile >= 0) {
			String id = entries.get(tile).id();
			if (!id.equals(selectedId(category))) {
				select(category, id);
				DariConfig.save();
			}
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}

		if (category.kind == Kind.CRYSTAL && DariUi.inside(mx, my, prevX, prevY, PREVIEW_W, prevH)) {
			draggingPreview = true;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (draggingPreview) {
			preview.drag(dx, dy);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingPreview = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (DariUi.inside(mx, my, gridX, gridY, gridW, gridH)) {
			scroll -= scrollY * 18;
			clampScroll();
			return true;
		}
		if (tabAt(mx, my) != null || DariUi.inside(mx, my, px, tabsY, pw, TAB)) {
			// Mausrad über den Tabs → Kategorie wechseln
			int next = Math.floorMod(category.ordinal() + (scrollY < 0 ? 1 : -1), Category.values().length);
			switchCategory(Category.values()[next]);
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (DariStylesClient.openMenuKey.matches(event)) {
			onClose(); // Hotkey nochmal drücken → Menü schließen
			return true;
		}
		return super.keyPressed(event);
	}

	// ------------------------------------------------------------------ Sonstiges

	/** Beim Schließen speichern (Regler ändern nur den Wert im Speicher, nicht bei jedem Pixel die Datei). */
	@Override
	public void removed() {
		DariConfig.save();
		super.removed();
	}

	/** Spiel läuft weiter, damit man das Menü auch kurz im PvP öffnen kann. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
