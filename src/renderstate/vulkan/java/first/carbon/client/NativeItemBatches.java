package first.carbon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import first.carbon.Carbon;
import first.carbon.compat.RenderCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Instances prepared from vanilla submit nodes, after model, animation and visibility resolution. */
public final class NativeItemBatches implements AutoCloseable {
    private static final VertexFormat ITEM = VertexFormat.builder(0)
            .addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("UV0", GpuFormat.RG32_FLOAT)
            .addAttribute("Normal", GpuFormat.RGB32_FLOAT).addAttribute("Material", GpuFormat.RG32_FLOAT).build();
    private static final VertexFormat ITEM_INSTANCE = VertexFormat.builder(1)
            .addAttribute("Pose0", GpuFormat.RGBA32_FLOAT).addAttribute("Pose1", GpuFormat.RGBA32_FLOAT)
            .addAttribute("Pose2", GpuFormat.RGBA32_FLOAT).addAttribute("Normal0", GpuFormat.RGB32_FLOAT)
            .addAttribute("Normal1", GpuFormat.RGB32_FLOAT).addAttribute("Normal2", GpuFormat.RGB32_FLOAT)
            .addAttribute("Tint", GpuFormat.RGBA8_UNORM).addAttribute("LightOverlay", GpuFormat.RGBA16_UINT).build();
    private static final VertexFormat CORNERS = VertexFormat.builder(0).addAttribute("Corner", GpuFormat.RG32_FLOAT).build();
    private static final VertexFormat SHADOW_INSTANCE = VertexFormat.builder(1)
            .addAttribute("OriginAlpha", GpuFormat.RGBA32_FLOAT).addAttribute("EdgeX", GpuFormat.RGB32_FLOAT)
            .addAttribute("EdgeZ", GpuFormat.RGB32_FLOAT).addAttribute("UvBounds", GpuFormat.RGBA32_FLOAT).build();
    private static final int MAX_INSTANCES = 65536;

    private final boolean shadows;
    private final int stride;
    public final NativeBatchPass pipeline;
    private final Map<BakedQuad, List<Mesh>> models = new IdentityHashMap<>();
    private final Map<Integer, List<Draw>> groups = new HashMap<>();
    private final Map<RenderType, PreparedRenderType> types = new IdentityHashMap<>();
    private Mesh shadowQuad;
    private ByteBuffer data;
    private MappableRingBuffer buffers;
    private GpuBuffer uploaded;
    private RenderSystem.AutoStorageIndexBuffer indices;
    private int maxIndices, meshCount, frame, generation = -1;
    private boolean logged;
    private Boolean stockVertexShader;

    public NativeItemBatches(boolean shadows) {
        this.shadows = shadows;
        var format = shadows ? SHADOW_INSTANCE : ITEM_INSTANCE;
        stride = format.getVertexSize();
        pipeline = new NativeBatchPass(shadows ? RenderPipelines.ENTITY_SHADOW : RenderPipelines.ITEM_CUTOUT,
                shadows ? CORNERS : ITEM, format);
    }

    public void begin() {
        if (generation != Carbon.Client.IRIS.generation) {
            close();
            generation = Carbon.Client.IRIS.generation;
        }
        groups.clear();
        types.clear();
        maxIndices = 0;
        if (data != null) data.clear();
        if ((++frame & 63) == 0) models.values().removeIf(variants -> {
            variants.removeIf(mesh -> {
                if (frame - mesh.lastUsed < 120) return false;
                mesh.vertices.close();
                meshCount--;
                return true;
            });
            return variants.isEmpty();
        });
    }

    private boolean enabled() {
        if (!RenderCompat.world || !Carbon.CONFIG.enabled.get() || !Carbon.CONFIG.optimizeDroppedItems.get()
                || !Carbon.Client.IRIS.canUseVulkan()) return false;
        if (stockVertexShader == null) {
            String shader = shadows ? "rendertype_entity_shadow" : "item";
            var id = Identifier.withDefaultNamespace("shaders/core/" + shader + ".vsh");
            stockVertexShader = Minecraft.getInstance().getResourceManager().getResource(id)
                    .map(resource -> resource.sourcePackId().equals("vanilla")).orElse(false);
        }
        return stockVertexShader;
    }

    public interface GroupOrder {
        boolean carbon$strictlyOrdered();
    }

    /** Called only for reorderable groups. Ordered and translucent submissions keep vanilla ordering. */
    public List<ItemFeatureRenderer.Submit> items(int group, List<ItemFeatureRenderer.Submit> submits) {
        if (submits.size() < 2 || submits.size() > MAX_INSTANCES || !enabled() || !pipeline.ready()) return submits;
        var byMesh = new LinkedHashMap<Mesh, List<ItemFeatureRenderer.Submit>>();
        Mesh[] matched = new Mesh[submits.size()];
        for (int i = 0; i < submits.size(); i++) {
            var submit = submits.get(i);
            if (!eligible(submit)) continue;
            Mesh mesh = model(submit.quads());
            if (mesh == null) continue;
            matched[i] = mesh;
            byMesh.computeIfAbsent(mesh, ignored -> new ArrayList<>()).add(submit);
        }
        int accepted = 0;
        var iterator = byMesh.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int count = entry.getValue().size();
            if (count < 2 || !hasRoom(count)) {
                iterator.remove();
                continue;
            }
            int offset = reserve(count);
            Mesh mesh = entry.getKey();
            for (var submit : entry.getValue()) writeItem(submit, mesh.tint);
            add(group, mesh, mesh.type, offset, count);
            accepted += count;
        }
        if (accepted == 0) return submits;
        if (accepted == submits.size()) return List.of();
        var remaining = new ArrayList<ItemFeatureRenderer.Submit>(submits.size() - accepted);
        for (int i = 0; i < submits.size(); i++) {
            if (!byMesh.containsKey(matched[i])) remaining.add(submits.get(i));
        }
        return remaining;
    }

    private static boolean eligible(ItemFeatureRenderer.Submit submit) {
        return submit.displayContext() == ItemDisplayContext.GROUND && submit.outlineColor() == 0
                && submit.foilType() == ItemStackRenderState.FoilType.NONE && !submit.quads().isEmpty()
                && (submit.pose().pose().properties() & Matrix4fc.PROPERTY_AFFINE) != 0;
    }

    private Mesh model(List<BakedQuad> quads) {
        if (quads.size() > 1024) return null;
        // 26.2 creates separate mutable quad lists for entities with the same baked model.
        var first = quads.getFirst();
        var variants = models.get(first);
        if (variants != null) {
            for (Mesh mesh : variants) {
                if (mesh.quads.equals(quads)) return mesh;
            }
        }
        if (meshCount >= 256) return null;
        RenderType type = quads.getFirst().materialInfo().itemRenderType();
        if (type.pipeline() != RenderPipelines.ITEM_CUTOUT) return null;
        int tint = -1;
        for (var quad : quads) {
            var material = quad.materialInfo();
            if (material.itemRenderType() != type) return null;
            if (material.isTinted()) {
                if (tint >= 0 && tint != material.tintIndex()) return null;
                tint = material.tintIndex();
            }
        }
        ByteBuffer vertices = MemoryUtil.memAlloc(quads.size() * 4 * ITEM.getVertexSize());
        try {
            for (var quad : quads) {
                var normal = quad.direction().getUnitVec3f();
                for (int i = 0; i < 4; i++) {
                    var pos = quad.position(i);
                    long uv = quad.packedUV(i);
                    vertices.putFloat(pos.x()).putFloat(pos.y()).putFloat(pos.z());
                    vertices.putFloat(UVPair.unpackU(uv)).putFloat(UVPair.unpackV(uv));
                    vertices.putFloat(normal.x()).putFloat(normal.y()).putFloat(normal.z());
                    vertices.putFloat(quad.materialInfo().isTinted() ? 1 : 0).putFloat(quad.materialInfo().lightEmission() * 16);
                }
            }
            Mesh mesh = new Mesh(RenderSystem.getDevice().createBuffer(() -> "Carbon item mesh", GpuBuffer.USAGE_VERTEX, vertices.flip()),
                    quads.size() * 6, tint, type, List.copyOf(quads));
            models.computeIfAbsent(first, ignored -> new ArrayList<>()).add(mesh);
            mesh.lastUsed = frame;
            meshCount++;
            Carbon.Client.DROPPED_RENDERER.modelBytes += vertices.remaining();
            Carbon.Client.DROPPED_RENDERER.cacheMisses++;
            return mesh;
        } finally {
            MemoryUtil.memFree(vertices);
        }
    }

    private void writeItem(ItemFeatureRenderer.Submit submit, int tintIndex) {
        var m = submit.pose().pose();
        data.putFloat(m.m00()).putFloat(m.m10()).putFloat(m.m20()).putFloat(m.m30());
        data.putFloat(m.m01()).putFloat(m.m11()).putFloat(m.m21()).putFloat(m.m31());
        data.putFloat(m.m02()).putFloat(m.m12()).putFloat(m.m22()).putFloat(m.m32());
        var n = submit.pose().normal();
        data.putFloat(n.m00()).putFloat(n.m10()).putFloat(n.m20());
        data.putFloat(n.m01()).putFloat(n.m11()).putFloat(n.m21());
        data.putFloat(n.m02()).putFloat(n.m12()).putFloat(n.m22());
        int color = tintIndex < 0 || tintIndex >= submit.tintLayers().length ? -1 : submit.tintLayers()[tintIndex];
        data.put((byte) ARGB.red(color)).put((byte) ARGB.green(color)).put((byte) ARGB.blue(color)).put((byte) ARGB.alpha(color));
        data.putShort((short) submit.lightCoords()).putShort((short) (submit.lightCoords() >>> 16));
        data.putShort((short) submit.overlayCoords()).putShort((short) (submit.overlayCoords() >>> 16));
    }

    public boolean shadows(int group, List<ShadowFeatureRenderer.Submit> submits, RenderType type) {
        if (submits.isEmpty() || !enabled()) return false;
        int pieces = 0;
        for (var submit : submits) {
            if (!(submit.radius() > 0) || (submit.pose().properties() & Matrix4fc.PROPERTY_AFFINE) == 0
                    || submit.pieces().size() > MAX_INSTANCES - pieces) return false;
            pieces += submit.pieces().size();
        }
        if (pieces < 2 || !hasRoom(pieces) || !pipeline.ready()) return false;
        if (shadowQuad == null) {
            ByteBuffer corners = MemoryUtil.memAlloc(4 * CORNERS.getVertexSize());
            try {
                corners.putFloat(0).putFloat(0).putFloat(0).putFloat(1).putFloat(1).putFloat(1).putFloat(1).putFloat(0);
                shadowQuad = new Mesh(RenderSystem.getDevice().createBuffer(() -> "Carbon shadow quad",
                        GpuBuffer.USAGE_VERTEX, corners.flip()), 6, -1, type, List.of());
            } finally {
                MemoryUtil.memFree(corners);
            }
        }
        int offset = reserve(pieces);
        for (var submit : submits) {
            Matrix4fc m = submit.pose();
            float scale = -0.5f / submit.radius();
            for (var piece : submit.pieces()) {
                var box = piece.shapeBelow().bounds();
                float x = piece.relativeX() + (float) box.minX, y = piece.relativeY() + (float) box.minY;
                float z = piece.relativeZ() + (float) box.minZ;
                float x1 = piece.relativeX() + (float) box.maxX, z1 = piece.relativeZ() + (float) box.maxZ;
                float dx = x1 - x, dz = z1 - z;
                data.putFloat(m.m00()*x + m.m10()*y + m.m20()*z + m.m30());
                data.putFloat(m.m01()*x + m.m11()*y + m.m21()*z + m.m31());
                data.putFloat(m.m02()*x + m.m12()*y + m.m22()*z + m.m32());
                data.putFloat(ARGB.alpha(ARGB.white(piece.alpha())) / 255.0f);
                data.putFloat(m.m00()*dx).putFloat(m.m01()*dx).putFloat(m.m02()*dx);
                data.putFloat(m.m20()*dz).putFloat(m.m21()*dz).putFloat(m.m22()*dz);
                data.putFloat(x*scale + 0.5f).putFloat(z*scale + 0.5f).putFloat(x1*scale + 0.5f).putFloat(z1*scale + 0.5f);
            }
        }
        add(group, shadowQuad, type, offset, pieces);
        return true;
    }

    private boolean hasRoom(int count) {
        return count <= MAX_INSTANCES - (data == null ? 0 : data.position() / stride);
    }

    private int reserve(int count) {
        int offset = data == null ? 0 : data.position();
        int end = offset + count * stride;
        if (data == null) data = MemoryUtil.memAlloc(Math.max(end, 4096));
        else if (end > data.capacity()) data = MemoryUtil.memRealloc(data, Math.max(end, data.capacity() * 2));
        return offset;
    }

    private void add(int group, Mesh mesh, RenderType type, int offset, int count) {
        mesh.lastUsed = frame;
        maxIndices = Math.max(maxIndices, mesh.indices);
        groups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(
                new Draw(mesh, types.computeIfAbsent(type, RenderType::prepare), offset, count));
        if (shadows) Carbon.Client.DROPPED_RENDERER.shadowInstances += count;
        else Carbon.Client.DROPPED_RENDERER.instances += count;
    }

    public void upload() {
        if (groups.isEmpty()) return;
        data.flip();
        Carbon.Client.DROPPED_RENDERER.uploadedBytes += data.remaining();
        if (buffers == null || buffers.size() < data.remaining()) {
            if (buffers != null) buffers.close();
            buffers = new MappableRingBuffer(() -> "Carbon world instances", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, data.capacity());
        }
        uploaded = buffers.currentBuffer();
        try (var mapped = uploaded.map(0, data.remaining(), false, true)) {
            mapped.data().put(data);
        }
        indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices.getBuffer(maxIndices);
    }

    public void draw(int group, RenderPass pass, RenderPipeline selected) {
        var draws = groups.get(group);
        if (draws == null) return;
        for (Draw draw : draws) {
            NativeBatchPass.draw(pass, selected, draw.type, draw.mesh.vertices, uploaded.slice(draw.offset, (long) draw.count * stride),
                    indices, draw.mesh.indices, draw.count);
            if (shadows) Carbon.Client.DROPPED_RENDERER.shadowDrawCalls++;
            else Carbon.Client.DROPPED_RENDERER.drawCalls++;
        }
        if (!logged) {
            LoggerFactory.getLogger("Carbon").info("Vulkan drew {} {} instances in {} batches",
                    draws.stream().mapToInt(Draw::count).sum(), shadows ? "shadow" : "item", draws.size());
            logged = true;
        }
    }

    public void finish() {
        if (uploaded != null) {
            buffers.rotate();
            uploaded = null;
        }
    }

    @Override public void close() {
        groups.clear();
        types.clear();
        models.values().forEach(variants -> variants.forEach(mesh -> mesh.vertices.close()));
        models.clear();
        meshCount = 0;
        if (shadowQuad != null) shadowQuad.vertices.close();
        if (buffers != null) buffers.close();
        if (data != null) MemoryUtil.memFree(data);
        shadowQuad = null;
        buffers = null;
        data = null;
        uploaded = null;
        stockVertexShader = null;
    }

    private static final class Mesh {
        final GpuBuffer vertices;
        final int indices, tint;
        final RenderType type;
        final List<BakedQuad> quads;
        int lastUsed;

        Mesh(GpuBuffer vertices, int indices, int tint, RenderType type, List<BakedQuad> quads) {
            this.vertices = vertices;
            this.indices = indices;
            this.tint = tint;
            this.type = type;
            this.quads = quads;
        }
    }

    private record Draw(Mesh mesh, PreparedRenderType type, int offset, int count) {}
}
