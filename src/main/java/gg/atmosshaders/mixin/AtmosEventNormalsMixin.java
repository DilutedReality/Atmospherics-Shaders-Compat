package gg.atmosshaders.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.atmosshaders.AtmosEventNormal;
import gg.atmosshaders.AtmosFunnelTint;
import gg.atmosshaders.AtmosPixelEmu;
import gg.atmosshaders.AtmosSupercellShaft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Create: Atmospherics weather events under a shader pack (RareEventRenderer$Draw), all client side:
 * - every event surface lit evenly by the pack instead of by a "straight up" normal (AtmosEventNormal, used by
 *   AtmosPackSafeNormalMixin);
 * - the pixel look of its own pixel shader, emulated with world-grid dither textures (AtmosPixelEmu), for every way
 *   the mod writes a quad: quad, quad4, the array form (lenticular clouds, mammatus, Hy-Brasil, sea serpent) and the
 *   loose vertices of its solid boxes (derelict ship);
 * - quads that fade out are cut into slices so the fade survives (AtmosPixelEmu.cuts);
 * - the real cube tornado for tornado/waterspout funnels (pixel() -> true while AtmosFunnelTint.cubes);
 * - funnel colour fallback (AtmosFunnelTint).
 */
@Mixin(targets = "com.enzonic.aeronauticswinds.client.RareEventRenderer$Draw", remap = false)
public abstract class AtmosEventNormalsMixin {
  @Shadow @Final private Vec3 cam;
  @Shadow @Final private boolean pack;
  @Shadow @Final private boolean skyPass;

  @Shadow abstract void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, float r, float g, float b, float a0, float a1);

  @Shadow abstract void quad4(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                              double x3, double y3, double z3, float r, float g, float b, float a0, float a1, float a2, float a3);

  @Shadow abstract void quad(double[] p0, double[] p1, double[] p2, double[] p3, float[] c0, float[] c1, float[] c2, float[] c3);

  @Shadow abstract void skyQuad(Vector3f a, Vector3f b, Vector3f c, Vector3f e, float[] ca, float[] cb, float[] cc, float[] ce);

  /** pack is set once per frame from IrisCloudCompat.isShaderPackInUse(), a reflective call that is too slow to repeat for every quad. */
  private boolean gg$emulate() { return pack && !skyPass; }

  @org.spongepowered.asm.mixin.Unique private boolean gg$skyEmulated;

  private static double gg$mix(double a, double b, double t) { return a + (b - a) * t; }

  @Inject(method = "quad(DDDDDDDDDDDDFFFFF)V", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$startQuad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, float r, float g, float b, float a0, float a1, CallbackInfo ci) {
    // tornado/waterspout spray skirt (ground ring, 16 blocks tall, fading out at the top): under a shader pack it reads
    // as dark dithered lines under the funnel - left out there (owner's choice)
    if (AtmosFunnelTint.twister && pack && y0 == y1 && y2 == y3 && Math.abs(y2 - y0 - 16.0) < 1e-6 && a1 == 0f) {
      ci.cancel();
      return;
    }
    boolean emulate = gg$emulate();
    if (AtmosPixelEmu.splitting) {
      AtmosSupercellShaft.shaftQuad = false; // a slice: its corners were moved before it was cut
    } else {
      boolean shaft = AtmosSupercellShaft.isShaft(y0, y1, y2, y3);
      if (emulate) {
        // Drawn again from here, in up to three ways changed: moved (supercell rain shaft), corners in the opposite
        // order when it shows its back to the camera (AtmosPixelEmu.backFacing), and cut into n slices when it fades
        // from the 0-1 edge to the 2-3 edge, each slice with its own opacity.
        ci.cancel();
        if (shaft) {
          x0 = AtmosSupercellShaft.x(x0); y0 = AtmosSupercellShaft.y(y0); z0 = AtmosSupercellShaft.z(z0);
          x1 = AtmosSupercellShaft.x(x1); y1 = AtmosSupercellShaft.y(y1); z1 = AtmosSupercellShaft.z(z1);
          x2 = AtmosSupercellShaft.x(x2); y2 = AtmosSupercellShaft.y(y2); z2 = AtmosSupercellShaft.z(z2);
          x3 = AtmosSupercellShaft.x(x3); y3 = AtmosSupercellShaft.y(y3); z3 = AtmosSupercellShaft.z(z3);
        }
        if (AtmosPixelEmu.backFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, cam.x, cam.y, cam.z)) {
          double t;
          t = x0; x0 = x1; x1 = t; t = y0; y0 = y1; y1 = t; t = z0; z0 = z1; z1 = t;
          t = x3; x3 = x2; x2 = t; t = y3; y3 = y2; y2 = t; t = z3; z3 = z2; z2 = t;
        }
        int n = AtmosPixelEmu.cuts(a0, a1);
        AtmosPixelEmu.splitting = true;
        try {
          for (int i = 0; i < n; i++) {
            double t0 = (double) i / n, t1 = (double) (i + 1) / n;
            quad(gg$mix(x0, x3, t0), gg$mix(y0, y3, t0), gg$mix(z0, z3, t0), gg$mix(x1, x2, t0), gg$mix(y1, y2, t0), gg$mix(z1, z2, t0),
                gg$mix(x1, x2, t1), gg$mix(y1, y2, t1), gg$mix(z1, z2, t1), gg$mix(x0, x3, t1), gg$mix(y0, y3, t1), gg$mix(z0, z3, t1),
                r, g, b, (float) gg$mix(a0, a1, t0), (float) gg$mix(a0, a1, t1));
          }
        } finally {
          AtmosPixelEmu.splitting = false;
        }
        return;
      }
      AtmosSupercellShaft.shaftQuad = shaft;
    }
    AtmosPixelEmu.inQuad = true;
    AtmosEventNormal.set(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, cam.x, cam.y, cam.z);
    if (emulate && !AtmosPixelEmu.begin(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, (a0 + a1) * 0.5f, cam.x, cam.y, cam.z)) {
      gg$end();
      ci.cancel();
    }
  }

  @Inject(method = "quad4(DDDDDDDDDDDDFFFFFFF)V", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$startQuad4(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, float r, float g, float b, float a0, float a1, float a2, float a3,
                             CallbackInfo ci) {
    boolean emulate = gg$emulate();
    if (emulate && !AtmosPixelEmu.splitting) {
      {
        // drawn again from here: front face first (AtmosPixelEmu.backFacing), cut up where it fades (AtmosPixelEmu.cuts)
        ci.cancel();
        double[] p0 = {x0, y0, z0}, p1 = {x1, y1, z1}, p2 = {x2, y2, z2}, p3 = {x3, y3, z3};
        if (AtmosPixelEmu.backFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, cam.x, cam.y, cam.z)) {
          double[] t = p0; p0 = p1; p1 = t; t = p3; p3 = p2; p2 = t;
          float f = a0; a0 = a1; a1 = f; f = a3; a3 = a2; a2 = f;
        }
        int na = Math.min(4, Math.max(AtmosPixelEmu.cuts(a0, a1), AtmosPixelEmu.cuts(a3, a2))); // along 0->1
        int nb = Math.min(4, Math.max(AtmosPixelEmu.cuts(a0, a3), AtmosPixelEmu.cuts(a1, a2))); // along 0->3
        AtmosPixelEmu.splitting = true;
        try {
          for (int i = 0; i < na; i++) {
            double s0 = (double) i / na, s1 = (double) (i + 1) / na;
            for (int j = 0; j < nb; j++) {
              double t0 = (double) j / nb, t1 = (double) (j + 1) / nb;
              double[] q0 = gg$at(p0, p1, p2, p3, s0, t0), q1 = gg$at(p0, p1, p2, p3, s1, t0), q2 = gg$at(p0, p1, p2, p3, s1, t1),
                  q3 = gg$at(p0, p1, p2, p3, s0, t1);
              quad4(q0[0], q0[1], q0[2], q1[0], q1[1], q1[2], q2[0], q2[1], q2[2], q3[0], q3[1], q3[2], r, g, b,
                  gg$at(a0, a1, a2, a3, s0, t0), gg$at(a0, a1, a2, a3, s1, t0), gg$at(a0, a1, a2, a3, s1, t1), gg$at(a0, a1, a2, a3, s0, t1));
            }
          }
        } finally {
          AtmosPixelEmu.splitting = false;
        }
        return;
      }
    }
    AtmosPixelEmu.inQuad = true;
    AtmosEventNormal.set(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, cam.x, cam.y, cam.z);
    if (emulate && !AtmosPixelEmu.begin(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, (a0 + a1 + a2 + a3) * 0.25f, cam.x, cam.y, cam.z)) {
      gg$end();
      ci.cancel();
    }
  }

  /**
   * The array form of quad (a colour per corner): lenticular clouds, mammatus, Hy-Brasil, the sea serpent and the
   * boxes collected in gg$looseVertex. It was not emulated until 2.6.37 and went to the pack as smooth striped sheets.
   */
  @Inject(method = "quad([D[D[D[D[F[F[F[F)V", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$startQuadArrays(double[] p0, double[] p1, double[] p2, double[] p3, float[] c0, float[] c1, float[] c2, float[] c3,
                                  CallbackInfo ci) {
    boolean emulate = gg$emulate();
    if (emulate && !AtmosPixelEmu.splitting) {
      {
        // drawn again from here: front face first (AtmosPixelEmu.backFacing), cut up where it fades (AtmosPixelEmu.cuts)
        ci.cancel();
        if (AtmosPixelEmu.backFacing(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], cam.x, cam.y, cam.z)) {
          double[] t = p0; p0 = p1; p1 = t; t = p3; p3 = p2; p2 = t;
          float[] f = c0; c0 = c1; c1 = f; f = c3; c3 = c2; c2 = f;
        }
        int na = Math.min(4, Math.max(AtmosPixelEmu.cuts(c0[3], c1[3]), AtmosPixelEmu.cuts(c3[3], c2[3]))); // along 0->1
        int nb = Math.min(4, Math.max(AtmosPixelEmu.cuts(c0[3], c3[3]), AtmosPixelEmu.cuts(c1[3], c2[3]))); // along 0->3
        AtmosPixelEmu.splitting = true;
        if (na == 1 && nb == 1) { // nothing to cut (most quads): draw it as it is, without building new corners
          try {
            quad(p0, p1, p2, p3, c0, c1, c2, c3);
          } finally {
            AtmosPixelEmu.splitting = false;
          }
          return;
        }
        try {
          for (int i = 0; i < na; i++) {
            double s0 = (double) i / na, s1 = (double) (i + 1) / na;
            for (int j = 0; j < nb; j++) {
              double t0 = (double) j / nb, t1 = (double) (j + 1) / nb;
              quad(gg$at(p0, p1, p2, p3, s0, t0), gg$at(p0, p1, p2, p3, s1, t0), gg$at(p0, p1, p2, p3, s1, t1), gg$at(p0, p1, p2, p3, s0, t1),
                  gg$colour(c0, c1, c2, c3, s0, t0), gg$colour(c0, c1, c2, c3, s1, t0), gg$colour(c0, c1, c2, c3, s1, t1),
                  gg$colour(c0, c1, c2, c3, s0, t1));
            }
          }
        } finally {
          AtmosPixelEmu.splitting = false;
        }
        return;
      }
    }
    AtmosPixelEmu.inQuad = true;
    AtmosEventNormal.set(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], cam.x, cam.y, cam.z);
    if (emulate && !AtmosPixelEmu.begin(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2],
        (c0[3] + c1[3] + c2[3] + c3[3]) * 0.25f, cam.x, cam.y, cam.z)) {
      gg$end();
      ci.cancel();
    }
  }

  /** Point of the quad p0..p3 at s along p0->p1 and t along p0->p3. */
  private static double[] gg$at(double[] p0, double[] p1, double[] p2, double[] p3, double s, double t) {
    double w0 = (1 - s) * (1 - t), w1 = s * (1 - t), w2 = s * t, w3 = (1 - s) * t;
    return new double[] {p0[0] * w0 + p1[0] * w1 + p2[0] * w2 + p3[0] * w3, p0[1] * w0 + p1[1] * w1 + p2[1] * w2 + p3[1] * w3,
        p0[2] * w0 + p1[2] * w1 + p2[2] * w2 + p3[2] * w3};
  }

  private static Vector3f gg$at(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, double s, double t) {
    float w0 = (float) ((1 - s) * (1 - t)), w1 = (float) (s * (1 - t)), w2 = (float) (s * t), w3 = (float) ((1 - s) * t);
    return new Vector3f(p0.x * w0 + p1.x * w1 + p2.x * w2 + p3.x * w3, p0.y * w0 + p1.y * w1 + p2.y * w2 + p3.y * w3,
        p0.z * w0 + p1.z * w1 + p2.z * w2 + p3.z * w3);
  }

  private static float gg$at(float a0, float a1, float a2, float a3, double s, double t) {
    return (float) (a0 * (1 - s) * (1 - t) + a1 * s * (1 - t) + a2 * s * t + a3 * (1 - s) * t);
  }

  private static float[] gg$colour(float[] c0, float[] c1, float[] c2, float[] c3, double s, double t) {
    return new float[] {gg$at(c0[0], c1[0], c2[0], c3[0], s, t), gg$at(c0[1], c1[1], c2[1], c3[1], s, t),
        gg$at(c0[2], c1[2], c2[2], c3[2], s, t), gg$at(c0[3], c1[3], c2[3], c3[3], s, t)};
  }

  private static void gg$end() {
    AtmosSupercellShaft.shaftQuad = false;
    AtmosEventNormal.clear();
    AtmosPixelEmu.end();
    AtmosPixelEmu.inQuad = false;
  }

  @Inject(method = {"quad(DDDDDDDDDDDDFFFFF)V", "quad4(DDDDDDDDDDDDFFFFFFF)V", "quad([D[D[D[D[F[F[F[F)V"}, at = @At("RETURN"), remap = false)
  private void gg$endQuad(CallbackInfo ci) {
    gg$end();
  }

  /**
   * A vertex written directly, outside the quad methods: the box faces of VoyageRenderer$Solids (derelict ship,
   * Hy-Brasil's rocks, the sea serpent), always four in a row. Under a shader pack they are collected and drawn as one
   * quad through the array form above, so they get the same treatment as everything else.
   */
  @Inject(method = "v(DDDFFFF)V", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$looseVertex(double x, double y, double z, float r, float g, float b, float a, CallbackInfo ci) {
    if (AtmosPixelEmu.inQuad || !gg$emulate()) return;
    ci.cancel();
    int n = AtmosPixelEmu.looseCount;
    double[] p = AtmosPixelEmu.LOOSE_POS[n];
    p[0] = x; p[1] = y; p[2] = z;
    float[] c = AtmosPixelEmu.LOOSE_COL[n];
    c[0] = r; c[1] = g; c[2] = b; c[3] = a;
    if (++n < 4) { AtmosPixelEmu.looseCount = n; return; }
    AtmosPixelEmu.looseCount = 0;
    quad(AtmosPixelEmu.LOOSE_POS[0].clone(), AtmosPixelEmu.LOOSE_POS[1].clone(), AtmosPixelEmu.LOOSE_POS[2].clone(), AtmosPixelEmu.LOOSE_POS[3].clone(),
        AtmosPixelEmu.LOOSE_COL[0].clone(), AtmosPixelEmu.LOOSE_COL[1].clone(), AtmosPixelEmu.LOOSE_COL[2].clone(), AtmosPixelEmu.LOOSE_COL[3].clone());
  }

  /** Glow rings (RareEventRenderer.softGlow under a shader pack): emulated like event quads, on the sprite's texel grid. */
  @Inject(method = "skyQuad(Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;FFFF)V",
      at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$startGlowQuad(Vector3f a, Vector3f b, Vector3f c, Vector3f e, float r, float g, float bl, float alpha, CallbackInfo ci) {
    gg$startGlow(a, b, c, e, alpha, ci);
  }

  @Inject(method = "skyQuad(Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;[F[F[F[F)V",
      at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$startGlowRing(Vector3f a, Vector3f b, Vector3f c, Vector3f e, float[] ca, float[] cb, float[] cc, float[] ce,
                                CallbackInfo ci) {
    // A large sheet whose opacity or colour changes across it (the red morning sky, noctilucent clouds, a moonbow):
    // cut into smaller quads, so each gets the dither texture for its own opacity. Not for glow sprites (small).
    if (gg$emulate() && AtmosPixelEmu.glowTexel <= 0 && !AtmosPixelEmu.splitting) {
      int na = Math.min(4, Math.max(AtmosPixelEmu.cuts(ca[3], cb[3]), AtmosPixelEmu.cuts(ce[3], cc[3]))); // along a->b
      int nb = Math.min(4, Math.max(AtmosPixelEmu.cuts(ca[3], ce[3]), AtmosPixelEmu.cuts(cb[3], cc[3]))); // along a->e
      if (na > 1 || nb > 1) {
        ci.cancel();
        AtmosPixelEmu.splitting = true;
        try {
          for (int i = 0; i < na; i++) {
            double s0 = (double) i / na, s1 = (double) (i + 1) / na;
            for (int j = 0; j < nb; j++) {
              double t0 = (double) j / nb, t1 = (double) (j + 1) / nb;
              skyQuad(gg$at(a, b, c, e, s0, t0), gg$at(a, b, c, e, s1, t0), gg$at(a, b, c, e, s1, t1), gg$at(a, b, c, e, s0, t1),
                  gg$colour(ca, cb, cc, ce, s0, t0), gg$colour(ca, cb, cc, ce, s1, t0), gg$colour(ca, cb, cc, ce, s1, t1),
                  gg$colour(ca, cb, cc, ce, s0, t1));
            }
          }
        } finally {
          AtmosPixelEmu.splitting = false;
        }
        return;
      }
    }
    gg$startGlow(a, b, c, e, (ca[3] + cb[3] + cc[3] + ce[3]) * 0.25f, ci);
  }

  /**
   * Starts an emulated sky-style quad: glow rings (on the glow sprite's grid) and the other camera-facing sheets drawn
   * in the world pass (rainbows, halos, mirage columns, milky-sea horizon), which Atmospherics dithers in its pixel
   * mode too, on a grid that is fixed to the view (AtmosPixelEmu.skyGrid).
   */
  private void gg$startGlow(Vector3f a, Vector3f b, Vector3f c, Vector3f e, float alpha, CallbackInfo ci) {
    gg$skyEmulated = false;
    if (!gg$emulate()) return;
    gg$skyEmulated = true;
    double x = cam.x, y = cam.y, z = cam.z;
    AtmosEventNormal.set(a.x + x, a.y + y, a.z + z, b.x + x, b.y + y, b.z + z, c.x + x, c.y + y, c.z + z, e.x + x, e.y + y, e.z + z, x, y, z);
    AtmosPixelEmu.skyGrid = true;
    boolean drawn = AtmosPixelEmu.begin(a.x + x, a.y + y, a.z + z, b.x + x, b.y + y, b.z + z, c.x + x, c.y + y, c.z + z, e.x + x, e.y + y, e.z + z,
        alpha, x, y, z);
    AtmosPixelEmu.skyGrid = false;
    if (!drawn) {
      gg$skyEmulated = false;
      AtmosEventNormal.clear();
      ci.cancel();
    }
  }

  @Inject(method = {"skyQuad(Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;FFFF)V",
      "skyQuad(Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;[F[F[F[F)V"}, at = @At("RETURN"), remap = false)
  private void gg$endGlowQuad(CallbackInfo ci) {
    if (!gg$skyEmulated) return;
    gg$skyEmulated = false;
    AtmosEventNormal.clear();
    AtmosPixelEmu.end();
  }

  /** The maelstrom's driftwood (the only boxes it draws) is left out - owner's choice, it read as brown boxes. */
  @Inject(method = "box(DDDDDFFFF)V", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$noDriftwood(double cx, double cy, double cz, double size, double yaw, float r, float g, float b, float a,
                              CallbackInfo ci) {
    if (gg.atmosshaders.AtmosSurfaceLift.maelstrom) ci.cancel();
  }

  /** Every vertex written: remember its world position for the pixel grid (put gets camera-relative coordinates). */
  @Inject(method = "put(FFFFFFFZ)V", at = @At("HEAD"), remap = false)
  private void gg$vertexPos(float x, float y, float z, float r, float g, float b, float a, boolean sky, CallbackInfo ci) {
    AtmosPixelEmu.lx = x + cam.x; AtmosPixelEmu.ly = y + cam.y; AtmosPixelEmu.lz = z + cam.z;
  }

  /** Each vertex of an event quad: apply the funnel colour fallback. */
  @ModifyArgs(method = {"quad(DDDDDDDDDDDDFFFFF)V", "quad4(DDDDDDDDDDDDFFFFFFF)V"}, remap = false,
      at = @At(value = "INVOKE", remap = false, target = "Lcom/enzonic/aeronauticswinds/client/RareEventRenderer$Draw;v(DDDFFFF)V"))
  private void gg$vertex(Args args) {
    if (AtmosSupercellShaft.shaftQuad) {
      args.set(0, AtmosSupercellShaft.x(args.<Double>get(0)));
      args.set(1, AtmosSupercellShaft.y(args.<Double>get(1)));
      args.set(2, AtmosSupercellShaft.z(args.<Double>get(2)));
    }
    if (gg.atmosshaders.AtmosSurfaceLift.active && pack)
      args.set(1, gg.atmosshaders.AtmosSurfaceLift.lift(args.<Double>get(0), args.<Double>get(1), args.<Double>get(2)));
    if (!AtmosFunnelTint.active || !pack) return;
    float[] rgb = {args.<Float>get(3), args.<Float>get(4), args.<Float>get(5)};
    AtmosFunnelTint.tint(args.<Double>get(1), rgb);
    args.set(3, rgb[0]); args.set(4, rgb[1]); args.set(5, rgb[2]);
  }

  /**
   * While an emulated quad is written, send its vertices to the dither-texture buffer for its coverage level.
   * Redirects the addVertex call (not the vc field read: a field-read redirect needs the private Draw record as its
   * receiver type and failed validation, which left this mixin half applied in 2.6.14). The rest of the vertex chain
   * (colour, PackSafe.elements) runs on the consumer returned here.
   */
  @Redirect(method = "put(FFFFFFFZ)V", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
  private VertexConsumer gg$vertexTarget(VertexConsumer target, PoseStack.Pose pose, float x, float y, float z) {
    if (AtmosPixelEmu.skyEvent && AtmosPixelEmu.photon()) { // inside Photon's view distance, same place on screen
      float k = AtmosPixelEmu.photonPull(x, y, z);
      x *= k; y *= k; z *= k;
    }
    return (AtmosPixelEmu.active && AtmosPixelEmu.vc != null ? AtmosPixelEmu.vc : target).addVertex(pose, x, y, z);
  }

  /** Colour for the shader pack (AtmosPixelEmu.colour); the opacity comes from the dither texture. */
  @Redirect(method = "put(FFFFFFFZ)V", remap = false, at = @At(value = "INVOKE", remap = false,
      target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setColor(FFFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
  private VertexConsumer gg$packColour(VertexConsumer target, float r, float g, float b, float a) {
    if (!AtmosPixelEmu.active) return target.setColor(r, g, b, a);
    AtmosPixelEmu.colour(r, g, b);
    return target.setColor(AtmosPixelEmu.cr, AtmosPixelEmu.cg, AtmosPixelEmu.cb, 1f);
  }

  /**
   * Under a shader pack Atmospherics skips its real tornado (rotating textured cubes, drawn only in its "pixel" mode) and
   * draws a plain smooth funnel instead. While a tornado/waterspout funnel is drawn under shaders, report pixel mode so
   * drawFunnel renders the real cube tornado (AtmosTornadoShaderMixin makes those cubes use a shader Iris can convert).
   */
  @Inject(method = "pixel()Z", at = @At("HEAD"), cancellable = true, remap = false)
  private void gg$cubeTornado(CallbackInfoReturnable<Boolean> cir) {
    if (AtmosFunnelTint.cubes) cir.setReturnValue(true);
  }
}
