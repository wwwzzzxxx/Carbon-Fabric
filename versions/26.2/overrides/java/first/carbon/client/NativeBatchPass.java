package first.carbon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.resources.Identifier;

import java.util.Optional;
import java.util.OptionalDouble;

public final class NativeBatchPass {
    public final RenderPipeline normal;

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
        normal = builder.withColorTargetState(base.getColorTargetState()).build();
    }

    boolean ready() {
        return RenderSystem.getDevice().precompilePipeline(normal).isValid();
    }

    static void draw(RenderPass unused, RenderPipeline pipeline, PreparedRenderType type, GpuBuffer mesh,
                     GpuBufferSlice instances, RenderSystem.AutoStorageIndexBuffer indices, int indexCount, int count) {
        var target = type.outputTarget().getRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = !target.useDepth ? null : RenderSystem.outputDepthTextureOverride != null
                ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Carbon world instances", color, Optional.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            var scissor = type.scissorState();
            if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", type.dynamicTransforms());
            for (var texture : type.textures()) pass.bindTexture(texture.name(), texture.textureView(), texture.sampler());
            pass.setVertexBuffer(0, mesh.slice());
            pass.setVertexBuffer(1, instances);
            pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
            pass.drawIndexed(indexCount, count, 0, 0, 0);
        }
    }
}
