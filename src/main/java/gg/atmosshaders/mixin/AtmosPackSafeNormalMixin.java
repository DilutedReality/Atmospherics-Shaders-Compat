package gg.atmosshaders.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.atmosshaders.AtmosEventNormal;
import gg.atmosshaders.AtmosPackSafeUnlit;
import gg.atmosshaders.AtmosPixelEmu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * PackSafe.elements writes the shader-pack-mode texture coordinates, light and normal of every event vertex.
 * Hands the shader pack the light direction (AtmosEventNormal) and, for emulated pixel quads, texture coordinates
 * on the world texel grid (AtmosPixelEmu) instead of Atmospherics' 1-D coverage stripes.
 * Atmospherics 2.1's eclipse moon (PackSafe.unlit) keeps its own dark, unlit vertices.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.PackSafe", remap = false)
public abstract class AtmosPackSafeNormalMixin {
  @Redirect(method = "elements", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setNormal(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
  private static VertexConsumer gg$realNormal(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z) {
    return AtmosEventNormal.active && !AtmosPackSafeUnlit.unlit() ? vc.setNormal(pose, AtmosEventNormal.x, AtmosEventNormal.y, AtmosEventNormal.z)
        : vc.setNormal(pose, x, y, z);
  }

  /**
   * Self-lit geometry for a pack without colour in its self-lit program (AtmosPixelEmu.fullBright) or without a working
   * one (Photon's glowing spectacle effects, AtmosPixelEmu.glowFullBright): full light.
   */
  @Redirect(method = "elements", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setLight(I)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
  private static VertexConsumer gg$selfLitLight(VertexConsumer vc, int light) {
    return vc.setLight((AtmosPixelEmu.fullBright || AtmosPixelEmu.glowFullBright) && !AtmosPackSafeUnlit.unlit() ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light);
  }

  @Redirect(method = "elements", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setUv(FF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
  private static VertexConsumer gg$pixelGridUv(VertexConsumer vc, float u, float v) {
    return AtmosPixelEmu.active && !AtmosPackSafeUnlit.unlit() ? vc.setUv(AtmosPixelEmu.u(), AtmosPixelEmu.v()) : vc.setUv(u, v);
  }
}
