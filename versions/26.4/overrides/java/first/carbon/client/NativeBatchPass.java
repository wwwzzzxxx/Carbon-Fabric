package first.carbon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import java.util.EnumMap;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.variant.ItemRenderPipelineVariant;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.resources.Identifier;

public final class NativeBatchPass {
    static final RenderPipeline ITEM_CUTOUT = RenderPipelines.item(
            new RenderPipelines.ItemParameters(ItemRenderPipelineVariant.CUTOUT, null));
    public final RenderPipeline normal;
    private final EnumMap<OitStage, RenderPipeline> oit = new EnumMap<>(OitStage.class);

    NativeBatchPass(boolean shadows, VertexFormat mesh, VertexFormat instances) {
        normal = create(shadows, null, mesh, instances);
        if (shadows) {
            for (OitStage stage : OitStage.values()) oit.put(stage, create(true, stage, mesh, instances));
        }
    }

    private static RenderPipeline create(boolean shadows, OitStage stage, VertexFormat mesh, VertexFormat instances) {
        RenderPipeline base = shadows ? RenderPipelines.entityShadow(null) : ITEM_CUTOUT;
        String name = shadows ? "instanced_shadow" : "instanced_item";
        String suffix = stage == null ? "" : "_" + stage.name().toLowerCase(java.util.Locale.ROOT);
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("carbon", "pipeline/" + name + suffix))
                .withVertexShader(Identifier.fromNamespaceAndPath("carbon", "core/" + name))
                .withFragmentShader(shadows ? "core/rendertype_entity_shadow" : "core/item")
                .withPrimitiveTopology(base.getPrimitiveTopology())
                .withVertexBinding(0, mesh).withVertexBinding(1, instances)
                .withCull(base.isCull()).withDepthStencilState(base.getDepthStencilState());
        base.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        // The stock snippets select the stage's targets, blend state and shader defines.
        if (stage == null) {
            builder.withColorTargetState(base.getColorTargetStates().getFirst());
        } else {
            builder.withSnippet(switch (stage) {
                case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
            });
        }
        if (!shadows) builder.withShaderDefine("ALPHA_CUTOUT", 0.1f);
        return builder.build();
    }

    boolean ready() {
        if (RenderSystem.getCompiledPipelineNullable(normal, RenderPassLayouts.COLOR_DEPTH.subpass(0)) == null) return false;
        if (Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
            for (var stage : oit.keySet()) {
                if (RenderSystem.getCompiledPipelineNullable(oit.get(stage), stage.subpass()) == null) return false;
            }
        }
        return true;
    }

    public RenderPipeline forStage(OitStage stage) {
        return stage == null ? normal : oit.get(stage);
    }

    static void draw(RenderPass pass, RenderPipeline pipeline, PreparedRenderType type, GpuBuffer mesh,
                     GpuBufferSlice instances, RenderSystem.AutoStorageIndexBuffer indices, int indexCount, int count) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", type.dynamicTransforms());
        for (var texture : type.textures()) pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        pass.setVertexBuffer(0, mesh.slice());
        pass.setVertexBuffer(1, instances);
        pass.setIndexBuffer(indices.getBuffer(), indices.type());
        pass.drawIndexed(indexCount, count, 0, 0, 0);
    }
}
