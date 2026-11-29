package com.dari.daristyles.style;

import com.dari.daristyles.DariStylesClient;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Lädt die Blockmodelle der Block-Styles zusätzlich zu den Vanilla-Modellen:
 * Respawn-Anker (5 Modelle je Style, eins pro Ladung) und Spinnennetz (1 Modell je Style).
 *
 * Das Austauschen passiert im Block-Mixin (AnchorModelMixin, je Minecraft-Version eigene Datei).
 * Die Typen sind bewusst "roh" (ohne BlockStateModel), weil diese Klasse in 1.21.11 und 26.2
 * an verschiedenen Stellen liegt – so funktioniert dieselbe Datei für beide Versionen.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class BlockStyleModels {

	private static final Map<String, ExtraModelKey[]> ANCHOR = new HashMap<>();
	private static final Map<String, ExtraModelKey> COBWEB = new HashMap<>();

	private BlockStyleModels() {
	}

	public static void register() {
		ModelLoadingPlugin.register(context -> {
			for (PackStyle style : PackStyles.get("anchor")) {
				ExtraModelKey[] keys = new ExtraModelKey[5];
				for (int charge = 0; charge < 5; charge++) {
					keys[charge] = add(context, "block/anchor/" + style.id() + "/charge_" + charge);
				}
				ANCHOR.put(style.id(), keys);
			}
			for (PackStyle style : PackStyles.get("cobweb")) {
				COBWEB.put(style.id(), add(context, "block/cobweb/" + style.id()));
			}
		});
	}

	private static ExtraModelKey add(ModelLoadingPlugin.Context context, String path) {
		var modelId = DariStylesClient.id(path);
		ExtraModelKey key = ExtraModelKey.create(modelId::toString);
		context.addModel(key, SimpleUnbakedExtraModel.blockStateModel(modelId));
		return key;
	}

	/** Modell des gewählten Styles für diesen Block, oder {@code null} = Vanilla benutzen. */
	public static @Nullable Object modelFor(BlockState state) {
		if (state.is(Blocks.RESPAWN_ANCHOR)) {
			PackStyle style = StyleRouter.selected("anchor");
			ExtraModelKey[] keys = style == null ? null : ANCHOR.get(style.id());
			int charge = state.getValue(RespawnAnchorBlock.CHARGE);
			return keys == null || charge < 0 || charge > 4 ? null : Minecraft.getInstance().getModelManager().getModel(keys[charge]);
		}
		if (state.is(Blocks.COBWEB)) {
			PackStyle style = StyleRouter.selected("cobweb");
			ExtraModelKey key = style == null ? null : COBWEB.get(style.id());
			return key == null ? null : Minecraft.getInstance().getModelManager().getModel(key);
		}
		return null;
	}
}
