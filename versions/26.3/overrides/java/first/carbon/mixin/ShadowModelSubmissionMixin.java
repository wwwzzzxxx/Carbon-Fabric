package first.carbon.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.oit.OitStage;
import first.carbon.client.NativeItemBatches;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ShadowFeatureRenderer.class)
public abstract class ShadowModelSubmissionMixin extends RenderTypeFeatureRenderer<ShadowFeatureRenderer.Submit> {
    @Shadow @Final private static RenderType SHADOW_RENDER_TYPE;
    @Unique private final NativeItemBatches carbon$batches = new NativeItemBatches(true);
    @Unique private int carbon$group;

    @Override public void beginPrepare(FeatureFrameContext context) {
        carbon$group = 0;
        carbon$batches.begin();
    }

    @Inject(method = "buildGroup", at = @At("HEAD"), cancellable = true)
    private void carbon$prepare(FeatureFrameContext context, List<ShadowFeatureRenderer.Submit> submits, CallbackInfo ci) {
        if (carbon$batches.shadows(carbon$group++, submits, SHADOW_RENDER_TYPE)) ci.cancel();
    }

    @Override public void finishPrepare(FeatureFrameContext context) { carbon$batches.upload(); }

    @Override public void executeGroup(FeatureFrameContext context, OitStage stage, RenderPass pass, int index,
                                       List<ShadowFeatureRenderer.Submit> submits, boolean ordered) {
        carbon$batches.draw(index, pass, carbon$batches.pipeline.forStage(stage));
        super.executeGroup(context, stage, pass, index, submits, ordered);
    }

    @Override public void finishExecute(FeatureFrameContext context) {
        super.finishExecute(context);
        carbon$batches.finish();
    }

    @Override public void close() { carbon$batches.close(); }
}
