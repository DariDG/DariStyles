package com.dari.daristyles.sky;

import com.dari.daristyles.DariStylesClient;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Zeichnet einen Himmel-Style als Skybox – Variante für 26.2 (neue Grafik-Schnittstelle mit Bind Groups).
 *
 * Jede Ebene ist ein Würfel mit 100 Blöcken "Radius" um die Kamera. Das Textur-Layout (3x2)
 * und die Reihenfolge der Seiten entsprechen OptiFine, damit Packs unverändert passen.
 */
public final class SkyboxRenderer {

	private static GpuBuffer cube;
	private static GpuSampler sampler;
	private static final Map<SkyLayer.Blend, RenderPipeline> PIPELINES = new EnumMap<>(SkyLayer.Blend.class);

	private SkyboxRenderer() {
	}

	public static void render(PoseStack poseStack, float sunAngle, float rainBrightness) {
		SkyStyles.SkyStyle style = SkyStyles.selected();
		if (style == null) {
			return;
		}
		int dayTicks = SkyStyles.dayTicksFromSunAngle(sunAngle);
		float rainLevel = 1.0F - rainBrightness;

		Minecraft mc = Minecraft.getInstance();
		RenderTarget target = mc.gameRenderer.mainRenderTarget();
		GpuTextureView color = target.getColorTextureView();
		GpuTextureView depth = target.getDepthTextureView();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indexBuffer = indices.getBuffer(36);
		GpuBuffer vertices = cube();

		for (SkyLayer layer : style.layers()) {
			float b = layer.brightness(dayTicks, rainLevel);
			if (b <= 0.002F) {
				continue;
			}
			AbstractTexture texture = mc.getTextureManager().getTexture(layer.texture());

			Matrix4fStack modelView = RenderSystem.getModelViewStack();
			modelView.pushMatrix();
			modelView.mul(poseStack.last().pose());
			modelView.rotate(Axis.YP.rotationDegrees(-90.0F)); // wie Vanilla/OptiFine vor Sonne & Mond
			if (layer.rotate()) {
				modelView.rotate(sunAngle * layer.speed(), layer.axis());
			}
			Vector4f modulator = layer.blend().rgbFade ? new Vector4f(b, b, b, 1.0F) : new Vector4f(1.0F, 1.0F, 1.0F, b);
			GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(modelView), modulator);

			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
					.createRenderPass(() -> "DariStyles sky", color, Optional.empty(), depth, OptionalDouble.empty())) {
				pass.setPipeline(pipeline(layer.blend()));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("DynamicTransforms", transforms);
				pass.bindTexture("Sampler0", texture.getTextureView(), sampler());
				pass.setVertexBuffer(0, vertices.slice());
				pass.setIndexBuffer(indexBuffer, indices.type());
				pass.drawIndexed(36, 1, 0, 0, 0);
			}
			modelView.popMatrix();
		}
	}

	/** Weich gefiltert und an den Rändern geklemmt → keine sichtbaren Nähte zwischen den Würfelseiten. */
	private static GpuSampler sampler() {
		if (sampler == null) {
			sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
					FilterMode.LINEAR, FilterMode.LINEAR, false);
		}
		return sampler;
	}

	/** Wie Vanillas END_SKY-Pipeline (ohne Tiefe schreiben), nur mit dem Mischmodus der Ebene. */
	private static RenderPipeline pipeline(SkyLayer.Blend blend) {
		return PIPELINES.computeIfAbsent(blend, b -> RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
				.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
				.withLocation(DariStylesClient.id("pipeline/sky_" + b.name().toLowerCase(Locale.ROOT)))
				.withVertexShader("core/position_tex_color")
				.withFragmentShader("core/position_tex_color")
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withColorTargetState(new ColorTargetState(blendFunction(b)))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.build());
	}

	/** OptiFine-Mischmodi → Blendfaktoren. */
	private static BlendFunction blendFunction(SkyLayer.Blend blend) {
		return switch (blend) {
			case ADD -> new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE);
			case ALPHA, REPLACE -> BlendFunction.TRANSLUCENT;
			case MULTIPLY -> new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.ONE_MINUS_SRC_ALPHA);
			case SCREEN -> new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_COLOR);
			case DODGE -> new BlendFunction(BlendFactor.ONE, BlendFactor.ONE);
			case BURN -> new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR);
			case SUBTRACT -> new BlendFunction(BlendFactor.ONE_MINUS_DST_COLOR, BlendFactor.ZERO);
			case OVERLAY -> new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.SRC_COLOR);
		};
	}

	/** Würfel aus 6 Seiten, Seiten-Reihenfolge und UVs wie OptiFine (3x2-Raster). */
	private static GpuBuffer cube() {
		if (cube != null) {
			return cube;
		}
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			float r90 = (float) (Math.PI / 2);
			side(builder, new Matrix4f(), 4);
			side(builder, new Matrix4f().rotationX(r90), 1);
			side(builder, new Matrix4f().rotationX(-r90), 0);
			Matrix4f z = new Matrix4f();
			side(builder, z.rotateZ(r90), 5);
			side(builder, z.rotateZ(r90), 2);
			side(builder, z.rotateZ(r90), 3);
			try (MeshData mesh = builder.buildOrThrow()) {
				cube = RenderSystem.getDevice().createBuffer(() -> "DariStyles skybox", 40, mesh.vertexBuffer());
			}
		}
		return cube;
	}

	private static void side(BufferBuilder builder, Matrix4f pose, int side) {
		float u = (side % 3) / 3.0F;
		float v = (side / 3) / 2.0F;
		float du = 1.0F / 3.0F;
		builder.addVertex(pose, -100.0F, -100.0F, -100.0F).setUv(u, v).setColor(-1);
		builder.addVertex(pose, -100.0F, -100.0F, 100.0F).setUv(u, v + 0.5F).setColor(-1);
		builder.addVertex(pose, 100.0F, -100.0F, 100.0F).setUv(u + du, v + 0.5F).setColor(-1);
		builder.addVertex(pose, 100.0F, -100.0F, -100.0F).setUv(u + du, v).setColor(-1);
	}
}
