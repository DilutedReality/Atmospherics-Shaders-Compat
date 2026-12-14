package gg.atmosshaders.mixin;

import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Atmospherics "spectacle" effects (Great Comet tails, light pillars, crepuscular rays, nacreous clouds, corona).
 * Without shaders their shape (bright spine, soft edges) is computed per pixel by Atmospherics' own shaders. Under a
 * shader pack it is only evaluated at each quad's four corners (SpectacleRenderer$Fx.v): a comet tail strip is one quad
 * across, its corners sit on the faint edges and the bright spine in the middle is lost - the tail all but vanishes.
 * Under a shader pack each quad is cut into a finer grid (more cuts where its shape coordinates change more), so the
 * shape is sampled across it.
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.SpectacleRenderer$Fx", remap = false)
public abstract class AtmosSpectacleFxMixin {
  @Shadow @Final private boolean shader;
  @Shadow @Final private boolean pack;
  @Shadow @Final private com.mojang.blaze3d.vertex.PoseStack.Pose pose;

  @Shadow abstract void v(Vector3f p, float u, float v, float r, float g, float b, float a);

  @Unique private boolean gg$splitting;

  /** Jet stream cirrus under a shader pack: its strip corners are drawn with the baked cloud texture (AtmosJetCirrus). */
  @Inject(method = "v", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$jetCirrus(Vector3f p, float u, float v, float r, float g, float b, float a, CallbackInfo ci) {
    if (!gg.atmosshaders.AtmosJetCirrus.active) return;
    gg.atmosshaders.AtmosJetCirrus.vertex(pose, p, u, v, r, g, b, a);
    ci.cancel();
  }

  /** Sea-surface effects (Milky Sea) under a shader pack: ride the moving water surface (AtmosSurfaceLift). */
  @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "v", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
  private Vector3f gg$onWater(Vector3f p) {
    if (!gg.atmosshaders.AtmosSurfaceLift.active || !pack || shader) return p;
    net.minecraft.world.phys.Vec3 cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    double y = gg.atmosshaders.AtmosSurfaceLift.lift(p.x + cam.x, p.y + cam.y, p.z + cam.z);
    // The glow sheet is made of quads that grow to many blocks across further out, and the waves between their corners
    // rose through it: the Milky Sea came out as pale patches with dark water in between. Further from the camera the
    // sheet rides higher (2 cm per block, at most 1.2 blocks), where it is seen edge-on anyway.
    y += Math.min(1.2, Math.sqrt(p.x * p.x + p.z * p.z) * 0.02);
    return new Vector3f(p.x, (float) (y - cam.y), p.z);
  }

  /** Glowing effects under Photon: inside its view distance, same place on screen (see AtmosPixelEmu.photonPull). */
  @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "v", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
  private Vector3f gg$photonPull(Vector3f p) {
    if (!gg.atmosshaders.AtmosPixelEmu.glowFullBright) return p;
    float k = gg.atmosshaders.AtmosPixelEmu.photonPull(p.x, p.y, p.z);
    return k < 1f ? new Vector3f(p.x * k, p.y * k, p.z * k) : p;
  }

  @Inject(method = "quad", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$fineQuad(Vector3f p0, float u0, float v0, Vector3f p1, float u1, float v1, Vector3f p2, float u2, float v2,
                           Vector3f p3, float u3, float v3, float r, float g, float b, float a, CallbackInfo ci) {
    if (shader || !pack || gg$splitting || a < 0.003f) return;
    int na = gg$cuts(u1 - u0, v1 - v0, u2 - u3, v2 - v3); // along p0->p1 (and p3->p2)
    int nb = gg$cuts(u3 - u0, v3 - v0, u2 - u1, v2 - v1); // along p0->p3 (and p1->p2)
    if (na == 1 && nb == 1 && !gg.atmosshaders.AtmosCloudOcclusion.active) return;
    ci.cancel();
    gg$splitting = true;
    try {
      for (int i = 0; i < na; i++) {
        float a0 = (float) i / na, a1 = (float) (i + 1) / na;
        for (int j = 0; j < nb; j++) {
          float b0 = (float) j / nb, b1 = (float) (j + 1) / nb;
          gg$corner(p0, p1, p2, p3, u0, v0, u1, v1, u2, v2, u3, v3, a0, b0, r, g, b, a);
          gg$corner(p0, p1, p2, p3, u0, v0, u1, v1, u2, v2, u3, v3, a1, b0, r, g, b, a);
          gg$corner(p0, p1, p2, p3, u0, v0, u1, v1, u2, v2, u3, v3, a1, b1, r, g, b, a);
          gg$corner(p0, p1, p2, p3, u0, v0, u1, v1, u2, v2, u3, v3, a0, b1, r, g, b, a);
        }
      }
    } finally {
      gg$splitting = false;
    }
  }

  @Unique
  private static int gg$cuts(float du0, float dv0, float du1, float dv1) {
    float span = Math.max(Math.max(Math.abs(du0), Math.abs(dv0)), Math.max(Math.abs(du1), Math.abs(dv1)));
    return Math.max(1, Math.min(8, (int) Math.ceil(span * 4f)));
  }

  /** Bilinear point (s along p0->p1, t along p0->p3) of the quad, with its shape coordinates. */
  @Unique
  private void gg$corner(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float u0, float v0, float u1, float v1,
                         float u2, float v2, float u3, float v3, float s, float t, float r, float g, float b, float a) {
    float w0 = (1 - s) * (1 - t), w1 = s * (1 - t), w2 = s * t, w3 = (1 - s) * t;
    Vector3f p = new Vector3f(p0.x * w0 + p1.x * w1 + p2.x * w2 + p3.x * w3, p0.y * w0 + p1.y * w1 + p2.y * w2 + p3.y * w3,
        p0.z * w0 + p1.z * w1 + p2.z * w2 + p3.z * w3);
    float alpha = gg.atmosshaders.AtmosCloudOcclusion.active ? a * gg.atmosshaders.AtmosCloudOcclusion.visible(p.x, p.y, p.z) : a;
    v(p, u0 * w0 + u1 * w1 + u2 * w2 + u3 * w3, v0 * w0 + v1 * w1 + v2 * w2 + v3 * w3, r, g, b, alpha);
  }
}
