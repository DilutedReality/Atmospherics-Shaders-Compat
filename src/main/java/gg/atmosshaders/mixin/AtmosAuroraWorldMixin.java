package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Under a shader pack the aurora is drawn in the world pass (gg.atmosshaders.AtmosAurora): skip the sky-pass copy. Not under MakeUp (see AtmosAuroraOnceMixin). */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.AuroraRenderer", remap = false)
public abstract class AtmosAuroraWorldMixin {
  @Inject(method = "renderInSkyPass", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$notInSkyPass(CallbackInfo ci) {
    if (IrisCloudCompat.isShaderPackInUse() && !gg.atmosshaders.AtmosPixelEmu.makeUp()) ci.cancel();
  }
}
