package com.dari.daristyles.gui.widget;

import com.dari.daristyles.gui.DariUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Schlanker Regler im DariStyles-Look: Beschriftung + Prozentwert oben, dünne Leiste mit Knopf darunter.
 * Die Logik (Ziehen, Pfeiltasten) kommt von Vanillas {@link AbstractSliderButton}.
 */
public class DariSlider extends AbstractSliderButton {

	private final Component label;
	private final int min;
	private final int max;
	private final IntConsumer setter;
	private final IntSupplier accent;
	private final String suffix;
	private final int step;

	/**
	 * @param getter liefert den aktuellen Wert (z. B. aus der Config)
	 * @param setter wird bei jeder Änderung mit dem neuen Wert aufgerufen
	 * @param accent liefert die aktuelle Akzentfarbe (wechselt mit dem gewählten Style)
	 */
	public DariSlider(int x, int y, int width, Component label, int min, int max,
					  IntSupplier getter, IntConsumer setter, IntSupplier accent) {
		this(x, y, width, label, min, max, getter, setter, accent, "%", 5);
	}

	/** @param suffix Einheit hinter dem Wert ("%", "°") @param step Raster, auf das gerundet wird */
	public DariSlider(int x, int y, int width, Component label, int min, int max,
					  IntSupplier getter, IntConsumer setter, IntSupplier accent, String suffix, int step) {
		super(x, y, width, 20, Component.empty(), (double) (getter.getAsInt() - min) / (max - min));
		this.label = label;
		this.min = min;
		this.max = max;
		this.setter = setter;
		this.accent = accent;
		this.suffix = suffix;
		this.step = Math.max(1, step);
		updateMessage();
	}

	/** Setzt den Regler von außen (z. B. beim Wechsel des Ziels im Farb-Mixer). */
	public void setIntValue(int v) {
		this.value = Mth.clamp((double) (v - min) / (max - min), 0.0, 1.0);
		updateMessage();
	}

	public int intValue() {
		// Auf 5er-Schritte runden, damit die Werte "glatt" sind.
		int raw = (int) Math.round(min + value * (max - min));
		return Mth.clamp(Math.round(raw / (float) step) * step, min, max);
	}

	@Override
	protected void updateMessage() {
		setMessage(Component.empty().append(label).append(": " + intValue() + suffix));
	}

	@Override
	protected void applyValue() {
		setter.accept(intValue());
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		var font = Minecraft.getInstance().font;
		int color = accent.getAsInt();
		boolean hot = isHoveredOrFocused();

		// Beschriftung links, Wert rechts
		g.text(font, label, getX(), getY() + 1, hot ? DariUi.TEXT : DariUi.TEXT_MUTED, false);
		String valueText = intValue() + suffix;
		g.text(font, valueText, getRight() - font.width(valueText), getY() + 1, DariUi.TEXT, false);

		// Leiste
		int barY = getY() + 13;
		DariUi.roundRect(g, getX(), barY, getWidth(), 4, DariUi.PANEL_HOVER, 0);
		int filled = (int) (value * (getWidth() - 2));
		if (filled > 0) {
			DariUi.hGradient(g, getX() + 1, barY + 1, filled, 2, DariUi.withAlpha(color, 0x90), color);
		}

		// Knopf
		int knobX = getX() + filled - 3;
		DariUi.roundRect(g, Math.max(getX(), knobX), barY - 2, 7, 8, hot ? 0xFFFFFFFF : DariUi.TEXT, 0);
	}
}
