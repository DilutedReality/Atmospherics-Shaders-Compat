package gg.atmosshaders.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.atmosshaders.AtmosPackWater;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Beach surf and tsunami flood water under a shader pack are drawn as the water of the pack (see AtmosPackWater).
 * Every ShorelineSwash vertex goes through its vertex(...) helper; quad / smoothQuad / sides say what is being drawn:
 * a sheet with the water texture (du, dv not 0) or a flat-coloured overlay (du = dv = 0).
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.ocean.ShorelineSwash", remap = false)
public abstract class AtmosSwashPackWaterMixin {
  @Inject(method = "onRenderStage", at = @At("HEAD"), remap = false)
  private static void gg$frameStart(RenderLevelStageEvent event, CallbackInfo ci) {
    if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) AtmosPackWater.frameStart();
  }

  @Inject(method = "onRenderStage", remap = false, at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
      target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch(Lnet/minecraft/client/renderer/RenderType;)V"))
  private static void gg$sheetsDone(RenderLevelStageEvent event, CallbackInfo ci) {
    AtmosPackWater.sheetsDone();
  }

  @Inject(method = "quad", at = @At("HEAD"), remap = false)
  private static void gg$quadKind(VertexConsumer vc, PoseStack.Pose pose, double x, double z, double y00, double y01, double y11, double y10,
                                  int rgb, float[] a, int light, float u, float v, float du, float dv, CallbackInfo ci) {
    AtmosPackWater.kind = du != 0f || dv != 0f ? AtmosPackWater.WATER : AtmosPackWater.OVERLAY;
  }

  @Inject(method = "smoothQuad", at = @At("HEAD"), remap = false)
  private static void gg$smoothQuadKind(VertexConsumer vc, PoseStack.Pose pose, int i, float partial, double x, double z, double y00, double y01,
                                        double y11, double y10, int rgb, float[] a, int light, float u, float v, float du, float dv, CallbackInfo ci) {
    AtmosPackWater.kind = du != 0f || dv != 0f ? AtmosPackWater.WATER : AtmosPackWater.OVERLAY;
  }

  @Inject(method = "sides", at = @At("HEAD"), remap = false)
  private static void gg$sidesKind(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, int i, double floor, float partial, float fade,
                                   float u, float v, float du, float dv, CallbackInfo ci) {
    AtmosPackWater.kind = AtmosPackWater.WATER;
  }

  @ModifyVariable(method = "vertex", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
  private static VertexConsumer gg$route(VertexConsumer vc) {
    return AtmosPackWater.route(vc);
  }
}
