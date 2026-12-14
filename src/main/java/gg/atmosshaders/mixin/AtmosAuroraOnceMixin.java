package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.WindsSim;
import com.enzonic.aeronauticswinds.client.AuroraRenderer;
import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create: Atmospherics draws the aurora in the sky pass when a shader pack is on (AuroraRenderer.renderInSkyPass), but
 * its cloud renderer also draws it again with the clouds whenever the pixel mode is off - which it always is under a
 * shader pack. The two copies of the same curtains fight each other and flicker. Under a shader pack the cloud-pass
 * copy is skipped. Not under MakeUp: that pack shows no sky pass, so there this copy is the only aurora, and it keeps
 * its colours (redrawn as self-lit geometry it would come out white). Without shaders unchanged.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.WeatherCloudRenderer", remap = false)
public abstract class AtmosAuroraOnceMixin {
  @Redirect(method = {"renderSkyExtras", "renderClouds"}, remap = false, require = 0, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/enzonic/aeronauticswinds/client/AuroraRenderer;render(Lnet/minecraft/client/multiplayer/ClientLevel;Lcom/enzonic/aeronauticswinds/WindsSim$Simulation;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;DDDF)V"))
  private static void gg$auroraOnce(ClientLevel level, WindsSim.Simulation sim, VertexConsumer vc, PoseStack.Pose pose,
                                    double x, double y, double z, float partial) {
    if (IrisCloudCompat.isShaderPackInUse() && !gg.atmosshaders.AtmosPixelEmu.makeUp()) return;
    AuroraRenderer.render(level, sim, vc, pose, x, y, z, partial);
  }
}
