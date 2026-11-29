package com.dari.daristyles.gui;

import com.dari.daristyles.style.StyleRouter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 3D-Vorschau für Items und Blöcke: Das Item schwebt und dreht sich – genau wie ein Item,
 * das auf dem Boden liegt (inklusive 3D-Dicke bzw. echtem Block bei Ankern).
 *
 * Technisch wird ein unsichtbares Item-Entity erzeugt (nicht in die Welt gesetzt) und mit
 * Vanillas eigenem Renderer gezeichnet. Weil dabei das normale Item-Modell benutzt wird,
 * zeigt die Vorschau automatisch den gerade gewählten Style.
 */
public final class ItemPreview {

	private ItemEntity entity;
	private Item item;

	/** Item per Name aus dem Minecraft-Register, z. B. "totem_of_undying" oder "diamond_sword". */
	public static Item item(String vanillaName) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(vanillaName));
	}

	/**
	 * @param ageInTicks Animationszeit (Schweben und Drehen)
	 * @return false, wenn keine Welt geladen ist (dann kann nichts gezeichnet werden)
	 */
	public boolean render(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, Item item, float ageInTicks) {
		return render(g, x0, y0, x1, y1, item, ageInTicks, null, null);
	}

	/**
	 * Wie oben, aber zeigt für {@code overrideKey} (Kategorie oder Mixer-Platz) den Style {@code overrideId}
	 * statt des gewählten – für die Vorschau beim Drüberfahren mit der Maus.
	 */
	public boolean render(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, Item item, float ageInTicks,
						  @Nullable String overrideKey, @Nullable String overrideId) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return false;
		}
		if (entity == null || this.item != item || entity.level() != mc.level) {
			entity = new ItemEntity(mc.level, 0, 0, 0, new ItemStack(item));
			this.item = item;
		}
		entity.tickCount = (int) ageInTicks;
		float partial = ageInTicks - (int) ageInTicks;

		// Das Item-Modell wird hier (beim Erstellen des States) ausgewählt → Override nur währenddessen aktiv
		EntityRenderState[] holder = new EntityRenderState[1];
		StyleRouter.withOverride(overrideKey, overrideId,
				() -> holder[0] = mc.getEntityRenderDispatcher().getRenderer(entity).createRenderState(entity, partial));
		EntityRenderState state = holder[0];
		state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		state.shadowPieces.clear();
		state.outlineColor = 0;

		// Wie die Spieler-Vorschau im Inventar: um Z drehen (GUI-Y zeigt nach unten), leicht von oben schauen
		Quaternionf rotation = new Quaternionf().rotateZ(Mth.PI).rotateX(-12.0F * Mth.DEG_TO_RAD);
		float scale = Math.min(x1 - x0, y1 - y0) / 0.9F; // Item ≈ halber Block groß
		g.entity(state, scale, new Vector3f(0.0F, 0.32F, 0.0F), rotation, null, x0, y0, x1, y1);
		return true;
	}
}
