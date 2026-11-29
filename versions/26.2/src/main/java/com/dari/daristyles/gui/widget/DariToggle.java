package com.dari.daristyles.gui.widget;

import com.dari.daristyles.gui.DariUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Ein/Aus-Schalter im Stil eines Smartphone-Toggles: Beschriftung links, Schalter rechts.
 */
public class DariToggle extends AbstractWidget {

	private final Consumer<Boolean> setter;
	private final IntSupplier accent;
	private boolean on;
	/** 0 = aus, 1 = an – für eine weiche Animation des Knopfs. */
	private float anim;

	public DariToggle(int x, int y, int width, Component label, boolean initial,
					  Consumer<Boolean> setter, IntSupplier accent) {
		super(x, y, width, 12, label);
		this.on = initial;
		this.anim = initial ? 1 : 0;
		this.setter = setter;
		this.accent = accent;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		on = !on;
		setter.accept(on);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		var font = Minecraft.getInstance().font;
		anim += ((on ? 1 : 0) - anim) * 0.35F;

		g.text(font, getMessage(), getX(), getY() + 2, isHoveredOrFocused() ? DariUi.TEXT : DariUi.TEXT_MUTED, false);

		int sw = 20, sh = 10;
		int sx = getRight() - sw;
		int sy = getY() + 1;
		int track = DariUi.lerpColor(DariUi.PANEL_HOVER, accent.getAsInt(), anim);
		DariUi.roundRect(g, sx, sy, sw, sh, track, 0);
		int knobX = sx + 1 + (int) (anim * (sw - 10));
		DariUi.roundRect(g, knobX, sy + 1, 8, 8, DariUi.TEXT, 0);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
