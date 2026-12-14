package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Create: Atmospherics' ShorelineSwash draws the surf and tsunami flood water that runs up over land as sheets only
 * 0.004-0.01 blocks above the ground. Shader packs have less depth precision and jitter the image (TAA), so those sheets
 * z-fight with the block tops underneath ("texture clash" where waves hit blocks). Under a shader pack the sheets sit
 * about 0.03 blocks up instead - still no visible gap. In onRenderStage every double 0.01 / 0.004 is one of these sheet
 * heights (its float 0.01 fade threshold is a different constant and untouched). Without shaders unchanged.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.ocean.ShorelineSwash", remap = false)
public abstract class AtmosSwashDepthMixin {
  @ModifyConstant(method = "onRenderStage", remap = false, require = 0, constant = {@Constant(doubleValue = 0.01), @Constant(doubleValue = 0.004)})
  private static double gg$liftUnderShaders(double original) {
    return IrisCloudCompat.isShaderPackInUse() ? Math.max(original, 0.03) : original;
  }
}
