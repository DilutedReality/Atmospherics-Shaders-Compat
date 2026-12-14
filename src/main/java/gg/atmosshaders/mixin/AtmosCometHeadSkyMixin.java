package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import gg.atmosshaders.AtmosSkyPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Under a shader pack the Great Comet's head is drawn in the world pass (AtmosCometHeadMixin): skip the sky-pass copy. */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.SpectacleRenderer", remap = false)
public abstract class AtmosCometHeadSkyMixin {
  /**
   * Glowing spectacle effects under a shader pack (comet tails, light pillars, rays, corona, Milky Sea glow) use
   * Atmospherics' PACK_GLOW, an ordinary lit entity type: at night the pack lights them with dim blue moonlight and the
   * comet's cream dust tails all but vanish. Use the emissive variant (same format and coverage texture), which shader
   * packs draw self-lit. Photon draws nothing through its self-lit program here (no comet at all): under Photon they
   * are ordinary geometry at full light instead (AtmosPixelEmu.glowFullBright), as for its rainbows.
   */
  @org.spongepowered.asm.mixin.injection.Redirect(method = "draw", remap = false, at = @At(value = "FIELD", opcode = 178 /* GETSTATIC */,
      remap = false, target = "Lcom/enzonic/aeronauticswinds/client/RareEventShaders;PACK_GLOW:Lnet/minecraft/client/renderer/RenderType;"))
  private static net.minecraft.client.renderer.RenderType gg$emissiveGlow() {
    net.minecraft.resources.ResourceLocation coverage =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronauticswinds", "textures/environment/veil_coverage.png");
    if (gg.atmosshaders.AtmosPixelEmu.photon()) {
      gg.atmosshaders.AtmosPixelEmu.glowFullBright = true;
      return net.minecraft.client.renderer.RenderType.entityTranslucent(coverage);
    }
    return net.minecraft.client.renderer.RenderType.entityTranslucentEmissive(coverage);
  }

  private static final String DRAW = "draw(Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
      + "Lnet/minecraft/client/renderer/RenderType;Lcom/enzonic/aeronauticswinds/client/SpectacleRenderer$Fx$Shape;Ljava/util/function/Consumer;)V";

  @Inject(method = DRAW, at = @At("HEAD"), remap = false)
  private static void gg$glowStart(CallbackInfo ci) { gg.atmosshaders.AtmosPixelEmu.glowFullBright = false; }

  @Inject(method = DRAW, at = @At("RETURN"), remap = false)
  private static void gg$glowEnd(CallbackInfo ci) { gg.atmosshaders.AtmosPixelEmu.glowFullBright = false; }

  @Inject(method = "cometTails", at = @At("HEAD"), remap = false)
  private static void gg$tailsStart(CallbackInfo ci) {
    gg.atmosshaders.AtmosCloudOcclusion.active = IrisCloudCompat.isShaderPackInUse() && gg.atmosshaders.AtmosCloudOcclusion.wanted();
  }

  @Inject(method = "cometTails", at = @At("RETURN"), remap = false)
  private static void gg$tailsEnd(CallbackInfo ci) {
    gg.atmosshaders.AtmosCloudOcclusion.active = false;
  }

  @Inject(method = "cometHead", at = @At("HEAD"), cancellable = true, remap = false)
  private static void gg$noSkyPassHead(CallbackInfo ci) {
    if (AtmosSkyPass.active && IrisCloudCompat.isShaderPackInUse()) ci.cancel();
  }
}
