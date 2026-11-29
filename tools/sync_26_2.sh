#!/usr/bin/env bash
# Erzeugt die 26.2-Varianten der GUI-Klassen aus den 1.21.11-Quellen.
# Mojang hat in 26.2 vor allem umbenannt (GuiGraphics → GuiGraphicsExtractor, render → extractRenderState, ...).
# Aufruf im Projektordner (Git Bash):  bash tools/sync_26_2.sh
set -e
C=src/main/java/com/dari/daristyles
O=versions/26.2/src/main/java/com/dari/daristyles
for f in gui/DariUi.java gui/StylesScreen.java gui/ItemPreview.java gui/CrystalPreview.java gui/MixerPanel.java gui/CubePreview.java \
		gui/widget/DariSlider.java gui/widget/DariToggle.java; do
	mkdir -p "$(dirname "$O/$f")"
	sed -e 's/\bGuiGraphics\b/GuiGraphicsExtractor/g' \
		-e 's/\.drawString(/.text(/g' \
		-e 's/public void render(GuiGraphicsExtractor g, int mouseX/public void extractRenderState(GuiGraphicsExtractor g, int mouseX/' \
		-e 's/super\.render(/super.extractRenderState(/' \
		-e 's/\.submitEntityRenderState(/.entity(/' \
		-e 's/import net.minecraft.client.renderer.LightTexture;/import net.minecraft.util.LightCoordsUtil;/' \
		-e 's/LightTexture\.FULL_BRIGHT/LightCoordsUtil.FULL_BRIGHT/' \
		-e 's/void renderWidget(/void extractWidgetRenderState(/' \
		-e 's/\.render(g, mouseX, mouseY, delta);/.extractRenderState(g, mouseX, mouseY, delta);/' \
		-e 's/EntityType\.END_CRYSTAL/EntityTypes.END_CRYSTAL/' \
		-e 's/import net.minecraft.world.entity.EntityType;/import net.minecraft.world.entity.EntityTypes;/' \
		"$C/$f" > "$O/$f"
done
echo "26.2-GUI synchronisiert"
