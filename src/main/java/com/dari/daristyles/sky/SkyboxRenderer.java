package com.dari.daristyles.sky;

import com.dari.daristyles.DariStylesClient;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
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
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Zeichnet einen Himmel-Style als Skybox (1.21.11-Variante – 26.2 hat eine eigene Datei).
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
		GpuTextureView color = mc.getMainRenderTarget().getColorTextureView();
		GpuTextureView depth = mc.getMainRenderTarget().getDepthTextureView();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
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
			GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
					.writeTransform(modelView, modulator, new Vector3f(), new Matrix4f());

			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
					.createRenderPass(() -> "DariStyles sky", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
				pass.setPipeline(pipeline(layer.blend()));
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("DynamicTransforms", transforms);
				pass.bindTexture("Sampler0", texture.getTextureView(), sampler());
				pass.setVertexBuffer(0, vertices);
				pass.setIndexBuffer(indexBuffer, indices.type());
				pass.drawIndexed(0, 0, 36, 1);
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

	private static RenderPipeline pipeline(SkyLayer.Blend blend) {
		return PIPELINES.computeIfAbsent(blend, b -> RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
				.withLocation(DariStylesClient.id("pipeline/sky_" + b.name().toLowerCase(java.util.Locale.ROOT)))
				.withVertexShader("core/position_tex_color")
				.withFragmentShader("core/position_tex_color")
				.withSampler("Sampler0")
				.withBlend(blendFunction(b))
				.withDepthWrite(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
				.build());
	}

	/** OptiFine-Mischmodi → OpenGL-Blendfaktoren. */
	private static BlendFunction blendFunction(SkyLayer.Blend blend) {
		return switch (blend) {
			case ADD -> new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
			case ALPHA, REPLACE -> BlendFunction.TRANSLUCENT;
			case MULTIPLY -> new BlendFunction(SourceFactor.DST_COLOR, DestFactor.ONE_MINUS_SRC_ALPHA);
			case SCREEN -> new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR);
			case DODGE -> new BlendFunction(SourceFactor.ONE, DestFactor.ONE);
			case BURN -> new BlendFunction(SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_COLOR);
			case SUBTRACT -> new BlendFunction(SourceFactor.ONE_MINUS_DST_COLOR, DestFactor.ZERO);
			case OVERLAY -> new BlendFunction(SourceFactor.DST_COLOR, DestFactor.SRC_COLOR);
		};
	}

	/** Würfel aus 6 Seiten, Seiten-Reihenfolge und UVs wie OptiFine (3x2-Raster). */
	private static GpuBuffer cube() {
		if (cube != null) {
			return cube;
		}
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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
