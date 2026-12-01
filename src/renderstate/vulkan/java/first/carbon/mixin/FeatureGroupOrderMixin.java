package first.carbon.mixin;

import first.carbon.client.NativeItemBatches;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(RenderTypeFeatureRenderer.class)
public abstract class FeatureGroupOrderMixin implements NativeItemBatches.GroupOrder {
    @Unique private boolean carbon$ordered;

    @Inject(method = "prepareGroup", at = @At("HEAD"))
    private void carbon$readOrder(FeatureFrameContext context, List<?> submits, boolean strictlyOrdered, CallbackInfo ci) {
        carbon$ordered = strictlyOrdered;
    }

    @Override public boolean carbon$strictlyOrdered() { return carbon$ordered; }
}
