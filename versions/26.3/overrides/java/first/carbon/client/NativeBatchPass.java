package first.carbon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.resources.Identifier;

public final class NativeBatchPass {
    public final RenderPipeline normal;
    private final OitPipelineSet oit;

    NativeBatchPass(RenderPipeline base, VertexFormat mesh, VertexFormat instances) {
        boolean shadows = base == RenderPipelines.ENTITY_SHADOW;
        String name = shadows ? "instanced_shadow" : "instanced_item";
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("carbon", "pipeline/" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("carbon", "core/" + name))
                .withFragmentShader(shadows ? "core/rendertype_entity_shadow" : "core/item")
                .withPrimitiveTopology(base.getPrimitiveTopology())
                .withVertexBinding(0, mesh).withVertexBinding(1, instances)
                .withCull(base.isCull()).withDepthStencilState(base.getDepthStencilState());
        base.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        if (!shadows) builder.withShaderDefine("ALPHA_CUTOUT", 0.1f);
        oit = shadows ? OitPipelineSet.builder("carbon_instanced_shadow", builder).build() : null;
        normal = builder.withColorTargetState(base.getColorTargetStates().getFirst()).build();
    }

    boolean ready() {
        if (RenderSystem.getCompiledPipelineNullable(normal) == null) return false;
        if (oit != null && Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
            for (OitStage stage : OitStage.values()) {
                if (RenderSystem.getCompiledPipelineNullable(oit.getPipeline(stage)) == null) return false;
            }
        }
        return true;
    }

    public RenderPipeline forStage(OitStage stage) {
        return stage == null || oit == null ? normal : oit.getPipeline(stage);
    }

    static void draw(RenderPass pass, RenderPipeline pipeline, PreparedRenderType type, GpuBuffer mesh,
                     GpuBufferSlice instances, RenderSystem.AutoStorageIndexBuffer indices, int indexCount, int count) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        var scissor = type.scissorState();
        if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", type.dynamicTransforms());
        for (var texture : type.textures()) pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        pass.setVertexBuffer(0, mesh.slice());
        pass.setVertexBuffer(1, instances);
        pass.setIndexBuffer(indices.getBuffer(), indices.type());
        pass.drawIndexed(indexCount, count, 0, 0, 0);
    }
}
