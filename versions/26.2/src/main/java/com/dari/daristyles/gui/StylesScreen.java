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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Das DariStyles-Menü (Hotkey B).
 *
 * <pre>
 * ┌───────────────────────────────────────────────────────────┐
 * │ DariStyles  PvP Styles                  [Update] ● Status │  Kopfzeile
 * │ [◆][T][●][~][🍎][/][⚒][⛏][…]                          │  Kategorie-Tabs (Symbole)
 * │ Kategorie-Name · 35 Styles                                │
 * ├──────────────────────────────────────┬────────────────────┤
 * │ Style-Kacheln (scrollbar)            │  Vorschau (3D)     │
 * │                                      │  Name / Text       │
 * └──────────────────────────────────────┴────────────────────┘
 * </pre>
 * Maus über einer Kachel → die Vorschau zeigt diesen Style, ohne ihn auszuwählen.
 */
public class StylesScreen extends Screen {

	/** Wie die Vorschau einer Kategorie aussieht. */
	private enum Kind { CRYSTAL, ITEM, TOOL, ARMOR, GUI, RP, SKY, MIXER, PRESETS, EXTRAS }

	/** Alle Kategorien – Reihenfolge = Reihenfolge der Tabs. */
	private enum Category {
		CRYSTAL("crystal", Kind.CRYSTAL, "textures/item/end_crystal.png", null),
		TOTEM("totem", Kind.ITEM, "textures/item/totem_of_undying.png", "totem_of_undying"),
		PEARL("pearl", Kind.ITEM, "textures/item/ender_pearl.png", "ender_pearl"),
		WIND_CHARGE("wind_charge", Kind.ITEM, "textures/item/wind_charge.png", "wind_charge"),
		GAP("gap", Kind.ITEM, "textures/item/golden_apple.png", "golden_apple"),
		EGAP("egap", Kind.ITEM, "textures/item/golden_apple.png", "enchanted_golden_apple"),
		XP_BOTTLE("xp_bottle", Kind.ITEM, "textures/item/experience_bottle.png", "experience_bottle"),
		SWORD("sword", Kind.TOOL, "textures/item/diamond_sword.png", null),
		AXE("axe", Kind.TOOL, "textures/item/diamond_axe.png", null),
		PICKAXE("pickaxe", Kind.TOOL, "textures/item/diamond_pickaxe.png", null),
		MACE("mace", Kind.ITEM, "textures/item/mace.png", "mace"),
		TRIDENT("trident", Kind.RP, "textures/item/trident.png", null),
		ARMOR("armor", Kind.ARMOR, "textures/item/diamond_chestplate.png", null),
		SHIELD("shield", Kind.ITEM, "textures/entity/shield_base_nopattern.png", "shield"),
		ELYTRA("elytra", Kind.ITEM, "textures/item/elytra.png", "elytra"),
		ANCHOR("anchor", Kind.ITEM, "textures/block/respawn_anchor_side4.png", "respawn_anchor"),
		OBSIDIAN("obsidian", Kind.ITEM, "textures/block/obsidian.png", "obsidian"),
		COBWEB("cobweb", Kind.ITEM, "textures/block/cobweb.png", "cobweb"),
		TNT("tnt", Kind.RP, "textures/block/tnt_side.png", null),
		STONE("stone", Kind.RP, "textures/block/stone.png", null),
		GRASS("grass", Kind.RP, "textures/block/grass_block_side.png", null),
		FIRE("fire", Kind.RP, "textures/block/fire_0.png", null),
		INVENTORY("inventory", Kind.GUI, "textures/item/bundle.png", null),
		HOTBAR("hotbar", Kind.GUI, "textures/gui/sprites/hud/hotbar_selection.png", null),
		HEARTS("hearts", Kind.RP, "textures/gui/sprites/hud/heart/full.png", null),
		HUNGER("hunger", Kind.RP, "textures/gui/sprites/hud/food_full.png", null),
		XP_BAR("xp_bar", Kind.RP, "textures/gui/sprites/hud/experience_bar_progress.png", null),
		EFFECTS("effects", Kind.RP, "textures/mob_effect/speed.png", null),
		PARTICLES("particles", Kind.RP, "textures/particle/flame.png", null),
		SKY("sky", Kind.SKY, "textures/block/daylight_detector_top.png", null),
		MIXER("mixer", Kind.MIXER, "textures/item/brush.png", null),
		PRESETS("presets", Kind.PRESETS, "textures/item/writable_book.png", null),
		EXTRAS("extras", Kind.EXTRAS, "textures/item/blaze_powder.png", null);

		final String key;
		final Kind kind;
		final Tex icon;
		/** Vanilla-Item für die 3D-Vorschau (nur Kind.ITEM). */
		final @Nullable String item;

		Category(String key, Kind kind, String iconPath, @Nullable String item) {
			this.key = key;
			this.kind = kind;
			this.item = item;
			Identifier id = Identifier.withDefaultNamespace(iconPath);
			this.icon = switch (key) {
				case "hotbar" -> Tex.full(id, 24, 23);
				case "fire" -> new Tex(id, 0, 0, 16, 16, 16, 512); // animiert: erstes Bild
				case "effects" -> Tex.full(id, 18, 18);
				case "particles" -> Tex.full(id, 8, 8);
				case "hearts", "hunger" -> Tex.full(id, 9, 9);
				case "xp_bar" -> new Tex(id, 0, 0, 40, 5, 182, 5);
				case "shield" -> new Tex(id, 1, 1, 12, 22, 64, 64); // Vorderseite der Schild-Platte
				default -> new Tex(id, 0, 0, 16, 16, 16, 16);
			};
		}

		Component title() {
			return Component.translatable("gui.daristyles.category." + key);
		}
	}

	private static final String SAVE_PRESET = "§save";
	private static final String[] TOOL_MATERIALS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
	private static final String[] ARMOR_PIECES = {"helmet", "chestplate", "leggings", "boots"};
	private static final Identifier VANILLA_CRYSTAL = Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");

	private static final int HEADER = 30;
	private static final int TAB = 20;
	private static final int TAB_GAP = 2;
	private static final int TITLE_H = 14;
	private static final int PAD = 8;
	private static final int PREVIEW_W = 180;
	/** Symbol-Raster: Kachelgröße (Bild 32 px = 16er-Texturen scharf in doppelter Größe). */
	private static final int ICON_CELL = 40;
	private static final int ICON_GAP = 4;
	private static final int TILE_H = 32;
	private static final int TILE_GAP = 4;

	/** Zuletzt offene Kategorie – bleibt beim Schließen und Wieder-Öffnen erhalten. */
	private static Category lastCategory = Category.CRYSTAL;

	private final CrystalPreview preview = new CrystalPreview();
	private final ItemPreview itemPreview = new ItemPreview();
	private final long openedAt = Util.getMillis();
	private final List<AbstractWidget> crystalWidgets = new ArrayList<>();
	private final List<AbstractWidget> extraWidgets = new ArrayList<>();
	private MixerPanel mixer;
	private net.minecraft.client.gui.components.EditBox presetName;

	private Category category = lastCategory;
	private List<StyleEntry> entries = List.of();

	// Layout (in init() berechnet, damit es bei jeder Fenstergröße passt)
	private int px, py, pw, ph;
	private int tabsY, tabsPerRow = 1, tabRows = 1;
	private @Nullable Category hoveredTab;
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
			case MIXER, EXTRAS -> {
			}
			case PRESETS -> {
				Tex save = new Tex(Identifier.withDefaultNamespace("textures/item/writable_book.png"), 0, 0, 16, 16, 16, 16);
				list.add(new StyleEntry(SAVE_PRESET, Component.translatable("gui.daristyles.preset.save"),
						Component.translatable("gui.daristyles.preset.save.desc"), 0xFF4ADE80, save, save));
				Tex book = new Tex(Identifier.withDefaultNamespace("textures/item/enchanted_book.png"), 0, 0, 16, 16, 16, 16);
				for (var e : DariConfig.get().presets.entrySet()) {
					list.add(new StyleEntry(e.getKey(), Component.literal(e.getKey()),
							Component.translatable("gui.daristyles.preset.desc", e.getValue().size()), DariUi.BRAND, book, book));
				}
			}
			case CRYSTAL -> {
				for (CrystalStyle s : CrystalStyles.ALL) {
					Identifier tex = s.texture() != null ? s.texture() : VANILLA_CRYSTAL;
					Tex icon = new Tex(tex, 40, 8, 8, 8, 64, 32); // Vorderseite des Kristall-Kerns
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

	private static Identifier toolTexture(String category, @Nullable PackStyle style, String material) {
		if (style != null && style.has(material)) {
			return DariStylesClient.id("textures/item/" + category + "/" + style.id() + "/" + material + ".png");
		}
		return Identifier.withDefaultNamespace("textures/item/" + material + "_" + category + ".png");
	}

	private static String selectedId(Category cat) {
		DariConfig cfg = DariConfig.get();
		return switch (cat.kind) {
			case PRESETS -> lastAppliedPreset == null ? "" : lastAppliedPreset;
			case EXTRAS -> "";
			case CRYSTAL -> cfg.crystalStyle;
			case SKY -> cfg.skyStyle;
			default -> cfg.style(cat.key);
		};
	}

	private static void select(Category cat, String id) {
		DariConfig cfg = DariConfig.get();
		switch (cat.kind) {
			case PRESETS, EXTRAS -> {
				return; // Presets laufen über clickPreset(), Extras über eigene Regler
			}
			case CRYSTAL -> cfg.crystalStyle = id;
			case SKY -> cfg.skyStyle = id;
			default -> cfg.setStyle(cat.key, id);
		}
		if (cat.kind == Kind.RP) {
			com.dari.daristyles.style.GeneratedPack.markDirty(); // wird beim Schließen des Menüs geladen
		}
		if (cat == Category.ANCHOR || cat == Category.COBWEB || cat == Category.OBSIDIAN) {
			VersionHooks.reloadChunks(); // Blöcke stecken in Chunk-Meshes → neu bauen lassen
		}
	}

	private @Nullable StyleEntry selectedEntry() {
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
		if (presetName != null) {
			presetName.visible = cat.kind == Kind.PRESETS;
			presetName.active = cat.kind == Kind.PRESETS;
		}
		for (AbstractWidget w : extraWidgets) {
			w.visible = cat.kind == Kind.EXTRAS;
			w.active = cat.kind == Kind.EXTRAS;
		}
		clampScroll();
	}

	// ------------------------------------------------------------------ Layout

	@Override
	protected void init() {
		pw = Math.min(width - 16, 500);
		ph = Math.min(height - 16, 300);
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		tabsY = py + HEADER + 6;
		tabsPerRow = Math.max(1, (pw - 2 * PAD + TAB_GAP) / (TAB + TAB_GAP));
		tabRows = (Category.values().length + tabsPerRow - 1) / tabsPerRow;
		int contentY = tabsY + tabRows * (TAB + TAB_GAP) - TAB_GAP + 4 + TITLE_H;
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
		infoY = sizeY - 14;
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

		// Extras (PvP-Tweaks): Regler im Kachel-Bereich
		extraWidgets.clear();
		int ex = gridX + 4, ew = Math.min(gridW - 12, 240), ey = gridY + 6;
		extraWidgets.add(addRenderableWidget(new DariSlider(ex, ey, ew, Component.translatable("gui.daristyles.extra.low_fire"),
				0, 100, () -> cfg.lowFire, v -> cfg.lowFire = v, () -> accent)));
		extraWidgets.add(addRenderableWidget(new DariSlider(ex, ey + 26, ew, Component.translatable("gui.daristyles.extra.totem_pop"),
				0, 100, () -> cfg.totemPopScale, v -> cfg.totemPopScale = v, () -> accent)));
		extraWidgets.add(addRenderableWidget(new DariSlider(ex, ey + 52, ew, Component.translatable("gui.daristyles.extra.totem_hand"),
				20, 100, () -> cfg.totemHandScale, v -> cfg.totemHandScale = v, () -> accent)));
		extraWidgets.add(addRenderableWidget(new DariSlider(ex, ey + 78, ew, Component.translatable("gui.daristyles.extra.shield_low"),
				0, 100, () -> cfg.shieldLower, v -> cfg.shieldLower = v, () -> accent)));
		extraWidgets.add(addRenderableWidget(new DariToggle(ex, ey + 106, ew, Component.translatable("gui.daristyles.extra.hurt_cam"),
				cfg.hurtCam, v -> cfg.hurtCam = v, () -> accent)));

		presetName = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, prevX + 6, bottom - 40, PREVIEW_W - 12, 16,
				Component.translatable("gui.daristyles.preset.name")));
		presetName.setMaxLength(32);
		presetName.setHint(Component.translatable("gui.daristyles.preset.name"));

		mixer = new MixerPanel(() -> accent);
		mixer.layout(gridX, gridY - TITLE_H, gridW, gridH + TITLE_H, prevX, prevY - TITLE_H, PREVIEW_W, bottom - (prevY - TITLE_H));

		switchCategory(category);
		StyleEntry sel = selectedEntry();
		if (sel != null) {
			accent = sel.accent();
		}
	}

	private int tabX(int index) {
		return px + PAD + (index % tabsPerRow) * (TAB + TAB_GAP);
	}

	private int tabY(int index) {
		return tabsY + (index / tabsPerRow) * (TAB + TAB_GAP);
	}

	private int tabsHeight() {
		return tabRows * (TAB + TAB_GAP) - TAB_GAP;
	}

	private @Nullable Category tabAt(double mx, double my) {
		for (Category cat : Category.values()) {
			if (DariUi.inside(mx, my, tabX(cat.ordinal()), tabY(cat.ordinal()), TAB, TAB)) {
				return cat;
			}
		}
		return null;
	}

	/** Symbol-Modus: Kacheln zeigen nur das Vorschaubild, keine Namen. Presets bleiben Text (eigene Namen). */
	private boolean iconMode() {
		return category.kind != Kind.PRESETS;
	}

	private int cols() {
		return iconMode() ? Math.max(1, (gridW - 6 + ICON_GAP) / (ICON_CELL + ICON_GAP)) : columns;
	}

	private int cellW() {
		return iconMode() ? ICON_CELL : tileW();
	}

	private int cellH() {
		return iconMode() ? ICON_CELL : TILE_H;
	}

	private int gap() {
		return iconMode() ? ICON_GAP : TILE_GAP;
	}

	private int rows() {
		return (entries.size() + cols() - 1) / cols();
	}

	private int contentHeight() {
		return rows() * (cellH() + gap()) - gap();
	}

	private void clampScroll() {
		scroll = Mth.clamp(scroll, 0, Math.max(0, contentHeight() - gridH));
	}

	private int tileW() {
		return (gridW - 6 - (columns - 1) * TILE_GAP) / columns; // 6 px Platz für den Scrollbalken
	}

	/** Index der Kachel unter der Maus, oder -1. */
	private int tileAt(double mx, double my) {
		if (category.kind == Kind.MIXER || !DariUi.inside(mx, my, gridX, gridY, gridW, gridH)) {
			return -1;
		}
		int cw = cellW(), ch = cellH(), gp = gap();
		int col = (int) ((mx - gridX) / (cw + gp));
		int row = (int) ((my - gridY + scroll) / (ch + gp));
		if (col >= cols()) {
			return -1;
		}
		if ((mx - gridX) - col * (cw + gp) > cw || (my - gridY + scroll) - row * (ch + gp) > ch) {
			return -1; // Lücke zwischen zwei Kacheln
		}
		int index = row * cols() + col;
		return index < entries.size() ? index : -1;
	}

	// ------------------------------------------------------------------ Zeichnen

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		StyleEntry sel = selectedEntry();
		int hoverIndex = tileAt(mouseX, mouseY);
		StyleEntry shown = hoverIndex >= 0 ? entries.get(hoverIndex) : sel;
		accent = DariUi.lerpColor(accent, shown != null ? shown.accent() : DariUi.BRAND, 0.15F);

		DariUi.roundRect(g, px, py, pw, ph, DariUi.PANEL, DariUi.BORDER);
		renderHeader(g);
		renderTabs(g, mouseX, mouseY);
		if (category.kind == Kind.MIXER) {
			mixer.draw(g, mouseX, mouseY, delta);
		} else {
			renderTitle(g);
			renderGrid(g, hoverIndex);
			renderPreviewColumn(g, shown, shown != sel);
		}

		super.extractRenderState(g, mouseX, mouseY, delta); // Regler & Schalter (Kristall)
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
	private static @Nullable Component updateLabel() {
		return switch (UpdateManager.state()) {
			case AVAILABLE -> Component.translatable("gui.daristyles.update.available", UpdateManager.latestVersion());
			case DOWNLOADING -> Component.translatable("gui.daristyles.update.downloading");
			case READY -> Component.translatable("gui.daristyles.update.ready");
			case FAILED -> Component.translatable("gui.daristyles.update.failed");
			default -> null;
		};
	}

	private void renderTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		hoveredTab = tabAt(mouseX, mouseY);
		for (Category cat : Category.values()) {
			int x = tabX(cat.ordinal()), y = tabY(cat.ordinal());
			boolean selected = cat == category;
			boolean hover = cat == hoveredTab;
			int bg = selected ? DariUi.PANEL_HOVER : hover ? DariUi.PANEL_LIGHT : DariUi.withAlpha(DariUi.PANEL_LIGHT, 0x90);
			DariUi.roundRect(g, x, y, TAB, TAB, bg, selected ? accent : 0);
			if (selected) {
				g.fill(x + 4, y + TAB - 2, x + TAB - 4, y + TAB - 1, accent);
			}
			drawFit(g, cat.icon, x + 2, y + 2, 16, 16);
		}
	}

	private void renderTitle(GuiGraphicsExtractor g) {
		if (hoveredTab != null && hoveredTab != category) {
			g.text(font, hoveredTab.title(), gridX + 2, gridY - TITLE_H + 2, DariUi.TEXT_MUTED, false);
			return;
		}
		Component title = Component.empty().append(category.title())
				.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.translatable("gui.daristyles.count", entries.size()));
		g.text(font, title, gridX + 2, gridY - TITLE_H + 2, DariUi.TEXT, false);
	}

	private void renderGrid(GuiGraphicsExtractor g, int hovered) {
		String selectedId = selectedId(category);
		int tw = tileW();

		g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
		if (iconMode()) {
			renderIconGrid(g, hovered, selectedId);
		}
		for (int i = 0; i < entries.size() && !iconMode(); i++) {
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

	/** Kacheln nur mit Vorschaubild – ausgewählt = farbiger Rahmen + Punkt, Maus darüber = heller. */
	private void renderIconGrid(GuiGraphicsExtractor g, int hovered, String selectedId) {
		int n = cols();
		for (int i = 0; i < entries.size(); i++) {
			StyleEntry e = entries.get(i);
			int x = gridX + (i % n) * (ICON_CELL + ICON_GAP);
			int y = gridY + (i / n) * (ICON_CELL + ICON_GAP) - (int) scroll;
			if (y + ICON_CELL < gridY || y > gridY + gridH) {
				continue;
			}
			boolean selected = e.id().equals(selectedId);
			boolean hover = i == hovered;
			int bg = hover ? DariUi.PANEL_HOVER : DariUi.PANEL_LIGHT;
			DariUi.roundRect(g, x, y, ICON_CELL, ICON_CELL, bg, selected ? e.accent() : hover ? DariUi.lerpColor(DariUi.BORDER, e.accent(), 0.5F) : 0);
			if (selected || hover) {
				g.fillGradient(x + 2, y + ICON_CELL / 2, x + ICON_CELL - 2, y + ICON_CELL - 2,
						DariUi.withAlpha(e.accent(), 0), DariUi.withAlpha(e.accent(), selected ? 0x50 : 0x30));
			}
			drawFit(g, e.icon(), x + 4, y + 4, ICON_CELL - 8, ICON_CELL - 8);
			if (selected) {
				DariUi.roundRect(g, x + ICON_CELL - 8, y + 3, 5, 5, e.accent(), 0);
			}
		}
	}

	/**
	 * @param shown     der gezeigte Style (überfahrene Kachel oder gewählter)
	 * @param isHovered true = die Maus zeigt gerade auf einen anderen als den gewählten Style
	 */
	private void renderPreviewColumn(GuiGraphicsExtractor g, @Nullable StyleEntry shown, boolean isHovered) {
		boolean crystals = category.kind == Kind.CRYSTAL;
		int boxH = crystals ? prevH : (py + ph - PAD - 14) - prevY;
		int textY = crystals ? infoY : prevY + boxH + 4;
		int x0 = prevX + 2, y0 = prevY + 2, x1 = prevX + PREVIEW_W - 2, y1 = prevY + boxH - 2;
		float age = (Util.getMillis() - openedAt) / 50.0F;
		String overrideId = isHovered && shown != null ? shown.id() : null;

		DariUi.roundRect(g, prevX, prevY, PREVIEW_W, boxH, DariUi.PANEL_LIGHT, DariUi.BORDER);
		g.fillGradient(prevX + 2, prevY + boxH / 2, prevX + PREVIEW_W - 2, prevY + boxH - 2,
				DariUi.withAlpha(accent, 0x00), DariUi.withAlpha(accent, 0x38));

		switch (category.kind) {
			case CRYSTAL -> {
				preview.render(g, x0, y0, x1, y1, age, false, overrideId);
				Component hint = Component.translatable("gui.daristyles.drag_hint");
				g.text(font, hint, prevX + (PREVIEW_W - font.width(hint)) / 2, prevY + boxH - 12,
						DariUi.withAlpha(DariUi.TEXT_MUTED, 0xA0), false);
			}
			case TOOL, ARMOR -> {
				if (!renderParts3d(g, x0, y0, x1, y1 - 12, overrideId, age, prevY + boxH - 13)) {
					renderParts2d(g, boxH, overrideId);
				}
			}
			case ITEM -> {
				// Schild/Elytra-Rücken werden erst später gezeichnet → beim Drüberfahren das Vorschaubild zeigen
				boolean flatOnHover = isHovered && (category == Category.SHIELD || category == Category.ELYTRA);
				boolean drawn = !flatOnHover && category.item != null && itemPreview.render(g, x0, y0, x1, y1,
						ItemPreview.item(category.item), age, overrideId != null ? category.key : null, overrideId);
				if (!drawn && shown != null) {
					drawFit(g, shown.preview(), prevX + 10, prevY + 10, PREVIEW_W - 20, boxH - 20);
				}
			}
			case EXTRAS -> {
				List<FormattedCharSequence> hl = font.split(Component.translatable("gui.daristyles.extra.help"), PREVIEW_W - 12);
				for (int i = 0; i < hl.size(); i++) {
					g.text(font, hl.get(i), prevX + 6, prevY + 8 + i * 10, DariUi.TEXT_MUTED, false);
				}
			}
			case PRESETS -> {
				List<FormattedCharSequence> hl = font.split(Component.translatable("gui.daristyles.preset.help"), PREVIEW_W - 12);
				for (int i = 0; i < hl.size(); i++) {
					g.text(font, hl.get(i), prevX + 6, prevY + 8 + i * 10, DariUi.TEXT_MUTED, false);
				}
			}
			case RP -> {
				if (shown != null && !renderBlock3d(g, shown, boxH, age)) {
					drawFit(g, shown.preview(), prevX + 10, prevY + 10, PREVIEW_W - 20, boxH - 30);
				}
				Component hint = Component.translatable("gui.daristyles.reload_hint");
				List<FormattedCharSequence> hl = font.split(hint, PREVIEW_W - 10);
				for (int i = 0; i < hl.size(); i++) {
					g.text(font, hl.get(i), prevX + 5, prevY + boxH - 11 - (hl.size() - 1 - i) * 9, DariUi.withAlpha(DariUi.TEXT_MUTED, 0xA0), false);
				}
			}
			default -> {
				if (shown != null) {
					drawFit(g, shown.preview(), prevX + 10, prevY + 10, PREVIEW_W - 20, boxH - 20);
				}
			}
		}

		// Keine Namen – nur eine kurze Info (z. B. enthaltene Materialien, "Animiert"); bei Presets der eigene Name
		if (shown != null) {
			Component info = category.kind == Kind.PRESETS ? shown.name() : shown.description();
			List<FormattedCharSequence> lines = font.split(info, PREVIEW_W - 12);
			if (!lines.isEmpty()) {
				g.text(font, lines.get(0), prevX + 6, textY, DariUi.TEXT_MUTED, false);
			}
		}
	}

	/** Textur aus einem Resourcepack-Style, oder die Vanilla-Textur, falls der Style sie nicht enthält. */
	private static Identifier rpTexture(String category, String styleId, String path) {
		if (!styleId.equals("vanilla")) {
			Identifier id = DariStylesClient.id("rp/" + category + "/" + styleId + "/" + path);
			if (CubePreview.exists(id)) {
				return id;
			}
		}
		return Identifier.withDefaultNamespace(path);
	}

	/** 3D-Vorschau für Block-Kategorien (drehender Würfel bzw. Feuer). false = keine 3D-Vorschau für diese Kategorie. */
	private boolean renderBlock3d(GuiGraphicsExtractor g, StyleEntry shown, int boxH, float age) {
		String id = shown.id(), key = category.key;
		int cx = prevX + PREVIEW_W / 2, cy = prevY + (boxH - 12) / 2 + 4;
		float edge = Math.min(PREVIEW_W, boxH) * 0.42F;
		float yaw = age * 2.0F + 30.0F;
		switch (category) {
			case STONE -> CubePreview.cube(g, CubePreview.Faces.all(rpTexture(key, id, "textures/block/stone.png")), cx, cy, edge, yaw, 28);
			case TNT -> CubePreview.cube(g, new CubePreview.Faces(rpTexture(key, id, "textures/block/tnt_top.png"),
					rpTexture(key, id, "textures/block/tnt_bottom.png"), rpTexture(key, id, "textures/block/tnt_side.png"), null, -1, -1),
					cx, cy, edge, yaw, 28);
			case GRASS -> CubePreview.cube(g, new CubePreview.Faces(rpTexture(key, id, "textures/block/grass_block_top.png"),
					Identifier.withDefaultNamespace("textures/block/dirt.png"), rpTexture(key, id, "textures/block/grass_block_side.png"),
					rpTexture(key, id, "textures/block/grass_block_side_overlay.png"), 0xFF7CBD6B, 0xFF7CBD6B), cx, cy, edge, yaw, 28);
			case FIRE -> CubePreview.cross(g, rpTexture(key, id, "textures/block/fire_0.png"), cx, cy + (int) (edge * 0.1F),
					edge * 1.3F, yaw, 15, (int) age);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Teile eines Satzes (Werkzeug-Materialien bzw. Rüstungsteile), die der Style enthält – Vanilla: alle. */
	private String[] parts(@Nullable PackStyle style) {
		if (category.kind == Kind.ARMOR) {
			if (style == null) {
				return new String[]{"diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots"};
			}
			List<String> items = new ArrayList<>();
			for (String p : style.extra().split(",")) {
				for (String piece : ARMOR_PIECES) {
					if (p.endsWith("_" + piece)) {
						items.add(p);
					}
				}
			}
			return items.isEmpty() ? new String[]{"diamond_chestplate"} : items.toArray(new String[0]);
		}
		return style != null ? style.extra().split(",") : TOOL_MATERIALS;
	}

	/** Vanilla-Item-Name eines Teils. */
	private String partItem(String part) {
		return category.kind == Kind.ARMOR ? part : part + "_" + category.key;
	}

	/** 3D: dreht ein Teil nach dem anderen (alle 1,5 s das nächste). */
	private boolean renderParts3d(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, @Nullable String overrideId, float age, int labelY) {
		PackStyle style = overrideId != null ? StyleRouter.find(category.key, overrideId) : StyleRouter.selected(category.key);
		String[] parts = parts(style);
		String part = parts[(int) ((Util.getMillis() - openedAt) / 1500 % parts.length)];
		boolean drawn = itemPreview.render(g, x0, y0, x1, y1, ItemPreview.item(partItem(part)), age,
				overrideId != null ? category.key : null, overrideId);
		if (drawn) {
			Component label = category.kind == Kind.ARMOR
					? Component.translatable("item.minecraft." + part)
					: Component.translatable("gui.daristyles.material." + part);
			g.text(font, label, prevX + (PREVIEW_W - font.width(label)) / 2, labelY, DariUi.withAlpha(DariUi.TEXT_MUTED, 0xC0), false);
		}
		return drawn;
	}

	/** 2D-Raster aller Teile (ohne geladene Welt). */
	private void renderParts2d(GuiGraphicsExtractor g, int boxH, @Nullable String overrideId) {
		PackStyle style = overrideId != null ? StyleRouter.find(category.key, overrideId) : StyleRouter.selected(category.key);
		String[] parts = parts(style);
		int cols = 4;
		int cell = Math.min((PREVIEW_W - 16) / cols, (boxH - 16) / 2) / 16 * 16;
		int startY = prevY + (boxH - cell * 2) / 2;
		for (int i = 0; i < parts.length && i < 8; i++) {
			int row = i / cols;
			int inRow = Math.min(cols, parts.length - row * cols);
			int x = prevX + (PREVIEW_W - cell * inRow) / 2 + (i % cols) * cell;
			Identifier tex = category.kind == Kind.ARMOR
					? (style != null ? DariStylesClient.id("textures/item/armor/" + style.id() + "/" + parts[i] + ".png")
					: Identifier.withDefaultNamespace("textures/item/" + parts[i] + ".png"))
					: toolTexture(category.key, style, parts[i]);
			drawFit(g, Tex.frame(tex, style != null ? style.frames() : 1), x, startY + row * cell, cell, cell);
		}
	}

	/**
	 * Zeichnet einen Textur-Ausschnitt so groß wie möglich in ein Rechteck – Seitenverhältnis bleibt,
	 * bei Pixel-Grafik wenn möglich ganzzahlig vergrößert (scharfe Pixel).
	 */
	static void drawFit(GuiGraphicsExtractor g, Tex t, int x, int y, int w, int h) {
		float scale = Math.min(w / (float) t.w(), h / (float) t.h());
		if (scale >= 1.0F) {
			scale = (float) Math.floor(scale);
		}
		int dw = Math.max(1, Math.round(t.w() * scale));
		int dh = Math.max(1, Math.round(t.h() * scale));
		g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x + (w - dw) / 2, y + (h - dh) / 2, t.u(), t.v(), dw, dh,
				t.w(), t.h(), t.texW(), t.texH());
	}

	/** Zeichnet einen Textur-Ausschnitt genau in das Rechteck (gestreckt). */
	static void drawFitExact(GuiGraphicsExtractor g, Tex t, int x, int y, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, t.u(), t.v(), Math.max(1, w), Math.max(1, h),
				t.w(), t.h(), t.texW(), t.texH());
	}

	// ------------------------------------------------------------------ Eingabe

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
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

		if (category.kind == Kind.MIXER) {
			return mixer.mouseClicked(event, doubleClick);
		}
		if (super.mouseClicked(event, doubleClick)) {
			return true; // Regler/Schalter haben den Klick genommen
		}

		int tile = tileAt(mx, my);
		if (tile >= 0 && category.kind == Kind.PRESETS) {
			clickPreset(entries.get(tile).id(), event.button() == 1);
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}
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
		if (category.kind == Kind.MIXER && mixer.mouseDragged(event, dx, dy)) {
			return true;
		}
		if (draggingPreview) {
			preview.drag(dx, dy);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingPreview = false;
		if (category.kind == Kind.MIXER && mixer.mouseReleased(event)) {
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (DariUi.inside(mx, my, px, tabsY, pw, tabsHeight())) {
			// Mausrad über den Tabs → Kategorie wechseln
			int next = Math.floorMod(category.ordinal() + (scrollY < 0 ? 1 : -1), Category.values().length);
			switchCategory(Category.values()[next]);
			return true;
		}
		if (category.kind == Kind.MIXER) {
			return mixer.mouseScrolled(mx, my, scrollY) || super.mouseScrolled(mx, my, scrollX, scrollY);
		}
		if (DariUi.inside(mx, my, gridX, gridY, gridW, gridH)) {
			scroll -= scrollY * 18;
			clampScroll();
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

	/**
	 * Linksklick: Preset anwenden (bzw. aktuelles Setup speichern). Rechtsklick: Preset löschen.
	 */
	private void clickPreset(String id, boolean rightClick) {
		DariConfig cfg = DariConfig.get();
		if (id.equals(SAVE_PRESET)) {
			String name = presetName.getValue().trim();
			if (name.isEmpty()) {
				int n = cfg.presets.size() + 1;
				while (cfg.presets.containsKey("Preset " + n)) {
					n++;
				}
				name = "Preset " + n;
			}
			cfg.presets.put(name, com.dari.daristyles.config.Preset.capture(cfg));
			presetName.setValue("");
		} else if (rightClick) {
			cfg.presets.remove(id);
		} else {
			var preset = cfg.presets.get(id);
			if (preset == null) {
				return;
			}
			preset.applyTo(cfg);
			com.dari.daristyles.style.CrystalMix.markDirty();
			com.dari.daristyles.style.GeneratedPack.markDirty();
			VersionHooks.reloadChunks();
			lastAppliedPreset = id;
		}
		DariConfig.save();
		entries = buildEntries(category);
		clampScroll();
	}

	/** Zuletzt angewendetes Preset (nur zur Anzeige). */
	private static @Nullable String lastAppliedPreset;

	// ------------------------------------------------------------------ Sonstiges

	/** Beim Schließen speichern (Regler ändern nur den Wert im Speicher, nicht bei jedem Pixel die Datei). */
	@Override
	public void removed() {
		DariConfig.save();
		com.dari.daristyles.style.GeneratedPack.applyIfDirty();
		super.removed();
	}

	/** Spiel läuft weiter, damit man das Menü auch kurz im PvP öffnen kann. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
