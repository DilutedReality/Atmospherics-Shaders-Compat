package gg.atmosshaders.mixin;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.enzonic.aeronauticswinds.weather.event.RareEvent;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.atmosshaders.AtmosFunnelTint;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Atmospherics' cube tornado (TornadoRenderer).
 * - Without shaders: its own "AWModel" shader, coloured by Fujita grade (AtmosFunnelTint.cubeColour) through the
 *   shader colour: F1 light grey to F5 dark grey; over water from bright spray to heavy blue-grey.
 * - Under a shader pack Iris can neither run "AWModel" nor apply the shader colour to a vertex-buffer draw (the cubes
 *   came out plain white). There each tier's cubes (copied from the mesh Atmospherics uploads) are drawn as ordinary
 *   translucent entity geometry with the grade colour baked into every vertex and a real face normal, which the pack
 *   lights and shades like any other object.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.TornadoRenderer", remap = false)
public abstract class AtmosTornadoShaderMixin {
  @Shadow static ShaderInstance shader;

  @Unique private static float[] gg$colour;
  @Unique private static float[] gg$packColour;
  @Unique private static Matrix4f gg$view;
  @Unique private static ResourceLocation gg$texture;
  @Unique private static float gg$alpha = 1f;
  @Unique private static int gg$tier = -1;
  /**
   * per tier: x y z u v r g b a per vertex (quads), from the uploaded mesh. Atmospherics 2.0 builds the funnel from 3
   * tiers, 2.1 from 8; the array grows to whatever the installed version uses.
   */
  @Unique private static float[][] gg$mesh = new float[8][];
  @Unique private static MultiBufferSource.BufferSource gg$source;

  @Redirect(method = "render", remap = false, at = @At(value = "FIELD", opcode = 178 /* GETSTATIC */, remap = false,
      target = "Lcom/enzonic/aeronauticswinds/client/TornadoRenderer;shader:Lnet/minecraft/client/renderer/ShaderInstance;"))
  private static ShaderInstance gg$noCustomShaderUnderIris() {
    return IrisCloudCompat.isShaderPackInUse() ? null : shader;
  }

  @Inject(method = "render", at = @At("HEAD"), remap = false)
  private static void gg$gradeColour(Matrix4f view, Matrix4f projection, ClientLevel level, RareEvent rare, double time, double s,
                                     float daylight, Vec3 cam, double base, double top, double hang, double wet, CallbackInfo ci) {
    gg$view = view;
    try {
      double w = AtmosFunnelTint.twister ? AtmosFunnelTint.wet : wet; // includes "standing on water"
      gg$colour = AtmosFunnelTint.cubeColour(rare.grade(time), w, daylight);
      // under a shader pack the pack lights the cubes itself: albedo colour, no daylight factor
      gg$packColour = AtmosFunnelTint.packCubeColour(rare.grade(time), w);
    } catch (Throwable t) {
      gg$colour = null;
      gg$packColour = null;
    }
  }

  @Redirect(method = "render", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V"))
  private static void gg$tierColour(float r, float g, float b, float a) {
    boolean reset = r == 1f && g == 1f && b == 1f && a == 1f; // the reset after the tiers
    if (!reset) gg$alpha = a;
    if (gg$colour != null && !reset) RenderSystem.setShaderColor(gg$colour[0], gg$colour[1], gg$colour[2], a);
    else RenderSystem.setShaderColor(r, g, b, a);
  }

  @Redirect(method = "render", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"))
  private static void gg$tierTexture(int unit, ResourceLocation tex) {
    if (unit == 0) gg$texture = tex;
    RenderSystem.setShaderTexture(unit, tex);
  }

  @Inject(method = "buffer", at = @At("HEAD"), remap = false)
  private static void gg$tierIndex(int i, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<VertexBuffer> cir) {
    gg$tier = i;
  }

  /** Keep a copy of each tier's cubes (POSITION_TEX_COLOR quads) for the shader-pack path. */
  @Redirect(method = "buffer", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;upload(Lcom/mojang/blaze3d/vertex/MeshData;)V"))
  private static void gg$keepMesh(VertexBuffer vb, MeshData mesh) {
    try {
      if (gg$tier >= 0 && gg$tier < 64) {
        if (gg$tier >= gg$mesh.length) gg$mesh = java.util.Arrays.copyOf(gg$mesh, gg$tier + 1);
        int n = mesh.drawState().vertexCount();
        ByteBuffer buf = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int stride = mesh.drawState().format().getVertexSize();
        float[] out = new float[n * 9];
        for (int v = 0; v < n; v++) {
          int o = v * stride, k = v * 9;
          out[k] = buf.getFloat(o); out[k + 1] = buf.getFloat(o + 4); out[k + 2] = buf.getFloat(o + 8);
          out[k + 3] = buf.getFloat(o + 12); out[k + 4] = buf.getFloat(o + 16);
          out[k + 5] = (buf.get(o + 20) & 0xff) / 255f; out[k + 6] = (buf.get(o + 21) & 0xff) / 255f;
          out[k + 7] = (buf.get(o + 22) & 0xff) / 255f; out[k + 8] = (buf.get(o + 23) & 0xff) / 255f;
        }
        gg$mesh[gg$tier] = out;
      }
    } catch (Throwable ignored) { }
    vb.upload(mesh);
  }

  /** Under a shader pack: draw this tier as entity geometry instead of the vertex buffer. */
  @Redirect(method = "render", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V"))
  private static void gg$drawTier(VertexBuffer vb, Matrix4f model, Matrix4f projection, ShaderInstance s) {
    float[] mesh = gg$tier >= 0 && gg$tier < gg$mesh.length ? gg$mesh[gg$tier] : null;
    if (!IrisCloudCompat.isShaderPackInUse() || mesh == null || gg$view == null || gg$texture == null) {
      vb.drawWithShader(model, projection, s);
      return;
    }
    try {
      Matrix4f placed = new Matrix4f(gg$view).invert().mul(model); // camera-relative placement of the tier
      if (gg$source == null) gg$source = MultiBufferSource.immediate(new ByteBufferBuilder(262144));
      RenderType type = RenderType.entityTranslucent(gg$texture);
      VertexConsumer vc = gg$source.getBuffer(type);
      float[] pc = gg$packColour;
      float cr = pc != null ? pc[0] : 2f, cg = pc != null ? pc[1] : 2f, cb = pc != null ? pc[2] : 2f;
      int light = LightTexture.pack(0, 15);
      Vector3f[] p = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
      for (int q = 0; q + 36 <= mesh.length; q += 36) {
        for (int c = 0; c < 4; c++) placed.transformPosition(mesh[q + c * 9], mesh[q + c * 9 + 1], mesh[q + c * 9 + 2], p[c]);
        Vector3f n = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[1]));
        if (n.lengthSquared() < 1e-12f) n.set(0, 1, 0); else n.normalize();
        for (int c = 0; c < 4; c++) {
          int k = q + c * 9;
          vc.addVertex(p[c].x, p[c].y, p[c].z)
              .setColor(Math.min(1f, mesh[k + 5] * cr), Math.min(1f, mesh[k + 6] * cg), Math.min(1f, mesh[k + 7] * cb), mesh[k + 8] * gg$alpha)
              .setUv(mesh[k + 3], mesh[k + 4])
              .setOverlay(OverlayTexture.NO_OVERLAY)
              .setLight(light)
              .setNormal(n.x, n.y, n.z);
        }
      }
      float[] keep = RenderSystem.getShaderColor().clone();
      RenderSystem.setShaderColor(1f, 1f, 1f, 1f); // colour is in the vertices; don't apply Atmospherics' tint twice
      try {
        gg$source.endBatch(type);
      } finally {
        RenderSystem.setShaderColor(keep[0], keep[1], keep[2], keep[3]);
      }
    } catch (Throwable t) {
      vb.drawWithShader(model, projection, s);
    }
  }
}
