package gg.atmosshaders;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;

/**
 * Emulates Create: Atmospherics' pixel shader (aw_pixel.fsh) for weather events under a shader pack, which cannot run
 * that shader. Per event quad: the shader's world-aligned texel grid (size grows with distance, on the surface's
 * dominant axis), its 4x4 Bayer-dithered power-of-two opacity (baked per coverage level into
 * atmospherics_shader_fixes:textures/fx/pixel_NN.png, see tools/test-programs/PixelDitherTextures.java). Colours are passed on
 * as they are: the shader's colour steps are dithered per texel, which vertex colours cannot do (see colour()).
 * Drawn as plain translucent entity geometry, which shader packs render. Render thread only.
 *
 * Lit surfaces are drawn as triangles, not quads: Iris works out the normal of every quad itself from its corners and
 * throws away the one it is given, so a pack lit each event surface by where it really faced (a cloud deck seen from
 * below: no sunlight at all, near-black). Triangles keep the normal they are given, which is the direction of the
 * light (AtmosEventNormal), so the pack lights every event surface evenly.
 */
public final class AtmosPixelEmu {
  public static final int LEVELS = 32;
  private static RenderType[] types, glowTypes, glowLitTypes;
  private static MultiBufferSource.BufferSource source;
  private static boolean any;
  private static final Triangles TRIANGLES = new Triangles();

  public static boolean active;
  public static VertexConsumer vc;
  /** world position of the vertex being written (set from RareEventRenderer$Draw.v). */
  public static double lx, ly, lz;
  /**
   * Texel size of the glow sprite being drawn (RareEventRenderer.softGlow), 0 outside one. Without shaders a glow is
   * a sprite a fixed number of texels across (PixelFx.skyTexels, 3..24); under a shader pack Atmospherics draws it
   * as smooth rings instead, which are emulated on this coarser grid.
   */
  public static double glowTexel;
  /** a sky event moved to the world pass under a shader pack is being drawn: all of it is self-lit. */
  public static boolean skyEvent;
  /**
   * an event that makes its own light is being drawn (fire whirl, ball lightning, the Flying Dutchman, the Milky Sea's
   * horizon glow): self-lit like a sky event, but on the world grid. Lit by the pack they went dark at night.
   */
  public static boolean selfLit;
  /** above 0 while a lightning bolt of an event is drawn (RareEventRenderer.bolt calls itself): self-lit too. */
  public static int boltDepth;
  /** the quad being written is lit by the shader pack (not self-lit). */
  public static boolean lit;
  /**
   * Opacity handed to the dither textures per unit of Atmospherics' own opacity. 1 = exactly what its pixel shader
   * draws without a shader pack (until 2.6.37 this was 1.8, the factor of the mod's own shader-pack path, which made
   * see-through cloud sheets solid).
   */
  public static final float COVERAGE = 1.0f;
  /** true while a fading quad is being re-drawn as slices (the slices themselves are not cut again). */
  public static boolean splitting;
  /** true between the start and the end of one of RareEventRenderer$Draw's quad methods. */
  public static boolean inQuad;
  /** set around begin() for sky-style quads: their grid is fixed to the view and sized by angle, like awSkyTexel. */
  public static boolean skyGrid;
  /** vertices written outside the quad methods, waiting to be drawn as one quad (AtmosEventNormalsMixin). */
  public static final double[][] LOOSE_POS = new double[4][3];
  public static final float[][] LOOSE_COL = new float[4][4];
  public static int looseCount;
  private static final double INV_LN2 = 1.0 / Math.log(2);
  private static int axis;
  private static double texel, ox, oy, oz;

  private AtmosPixelEmu() {}

  /**
   * How many slices a quad needs whose opacity runs from a to b. One dither texture covers a whole quad, so a quad
   * that fades out (the top of a dust wall, the rim of a cloud deck) came out as one flat pane with a hard edge;
   * cut into slices, each slice gets the texture for its own opacity and the fade is back.
   */
  public static int cuts(float a, float b) {
    float d = Math.abs(a - b) * COVERAGE;
    if (d < 0.04f) return 1;
    return Math.max(2, Math.min(8, (int) Math.ceil(d * 24f)));
  }

  /**
   * Whether a quad with these corners (in drawing order) shows its back to the camera. Shader packs treat the back of
   * a surface differently: Complementary turns its normal around there ("inverted normal workaround"), which would
   * undo the even lighting of AtmosEventNormal. Such quads are re-drawn with their corners in the opposite order, so
   * every event surface is a front face for every pack.
   */
  public static boolean backFacing(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                                   double x3, double y3, double z3, double cx, double cy, double cz) {
    double ax = x2 - x0, ay = y2 - y0, az = z2 - z0, bx = x3 - x1, by = y3 - y1, bz = z3 - z1;
    double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
    double mx = cx - (x0 + x1 + x2 + x3) * 0.25, my = cy - (y0 + y1 + y2 + y3) * 0.25, mz = cz - (z0 + z1 + z2 + z3) * 0.25;
    return nx * mx + ny * my + nz * mz < 0;
  }

  /** PixelFx.skyTexels clamped like softGlow does: texels across a glow of this radius at this distance. */
  public static double glowTexelSize(float radius, float distance) {
    int texels = Math.max(2, Math.round(radius / Math.max(0.05f, distance * 0.01f)));
    texels = Math.max(3, Math.min(24, texels));
    return Math.max(0.0625, 2.0 * radius / texels);
  }

  private static void init() {
    if (types != null) return;
    types = new RenderType[LEVELS];
    glowTypes = new RenderType[LEVELS];
    glowLitTypes = new RenderType[LEVELS];
    LinkedHashMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
    for (int k = 0; k < LEVELS; k++) {
      ResourceLocation tex = ResourceLocation.fromNamespaceAndPath("atmospherics_shader_fixes", String.format("textures/fx/pixel_%02d.png", k));
      // RenderType.entityTranslucent with triangles instead of quads (see the class comment)
      types[k] = RenderType.create("gg_atmos_event_" + k, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.TRIANGLES, 1536, false, true,
          RenderType.CompositeState.builder()
              .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
              .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
              .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
              .setCullState(RenderStateShard.NO_CULL)
              .setLightmapState(RenderStateShard.LIGHTMAP)
              .setOverlayState(RenderStateShard.OVERLAY)
              .createCompositeState(false));
      glowTypes[k] = RenderType.entityTranslucentEmissive(tex); // glows light themselves (not dimmed by night)
      fixed.put(types[k], new ByteBufferBuilder(32768));
      fixed.put(glowTypes[k], new ByteBufferBuilder(4096));
      glowLitTypes[k] = RenderType.entityTranslucent(tex); // for packs without colour in their self-lit program (colourlessGlow)
      fixed.put(glowLitTypes[k], new ByteBufferBuilder(4096));
    }
    source = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(16384));
  }

  /**
   * Starts one event quad. Returns false when the quad is fully transparent (caller skips it).
   * Corner order and alphas as passed to RareEventRenderer$Draw.quad; normal from AtmosEventNormal if active.
   */
  public static boolean begin(double x0, double y0, double z0, double x1, double y1, double z1,
                              double x2, double y2, double z2, double x3, double y3, double z3,
                              float alpha, double cx, double cy, double cz) {
    active = false;
    if (AtmosCloudOcclusion.active) // comet behind solid clouds
      alpha *= AtmosCloudOcclusion.visible((x0 + x1 + x2 + x3) * 0.25 - cx, (y0 + y1 + y2 + y3) * 0.25 - cy, (z0 + z1 + z2 + z3) * 0.25 - cz);
    float cov = Math.min(1f, alpha * COVERAGE);
    if (cov <= 0.004f) return false;
    init();
    int k = Math.min(LEVELS - 1, (int) (cov * LEVELS));
    lit = !(glowTexel > 0 || skyEvent || selfLit || boltDepth > 0);
    double mx = (x0 + x1 + x2 + x3) * 0.25 - cx, my = (y0 + y1 + y2 + y3) * 0.25 - cy, mz = (z0 + z1 + z2 + z3) * 0.25 - cz;
    double d = Math.max(1.0, Math.sqrt(mx * mx + my * my + mz * mz));
    // MakeUp: coloured (ordinary geometry at full light) as far as its distance fog lets it show; beyond that the
    // self-lit program, which has no fog and no colour (a white aurora is better than none)
    fullBright = !lit && (photon() // Photon: see photonPull; its self-lit program drew nothing of these
        || colourlessGlow() && d < net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 0.95);
    if (!lit) vc = source.getBuffer(fullBright ? glowLitTypes[k] : glowTypes[k]);
    else vc = TRIANGLES.into(litSource().getBuffer(types[k]));
    any = true;
    float nx = AtmosEventNormal.active ? AtmosEventNormal.ax : 0, ny = AtmosEventNormal.active ? AtmosEventNormal.ay : 1,
        nz = AtmosEventNormal.active ? AtmosEventNormal.az : 0;
    axis = nx >= ny && nx >= nz ? 0 : ny >= nz ? 1 : 2;
    texel = glowTexel > 0 ? glowTexel
        : skyGrid ? Math.max(0.01, d * 0.01) // awSkyTexel at AW_SKY_ANGLE
        : Math.max(0.0625, Math.scalb(1.0, (int) Math.floor(Math.log(d * 0.006) * INV_LN2 + 0.5))); // awAutoTexel
    if (skyGrid && glowTexel <= 0) { ox = cx; oy = cy; oz = cz; } // glow sprites keep a grid of their own
    else { ox = Math.floor(cx / 1024.0) * 1024.0; oy = Math.floor(cy / 1024.0) * 1024.0; oz = Math.floor(cz / 1024.0) * 1024.0; }
    active = true;
    return true;
  }

  public static void end() { active = false; vc = null; fullBright = false; }

  /** texture coordinates of the current vertex on the world texel grid (one 4x4 tile = 4 texels). */
  public static float u() {
    double a = axis == 0 ? lz - oz : lx - ox;
    return (float) (a / (texel * 4));
  }

  public static float v() {
    double b = axis == 1 ? lz - oz : ly - oy;
    return (float) (b / (texel * 4));
  }


  /** colour of the vertex being written, set by colour(). */
  public static float cr, cg, cb;

  /**
   * Colour handed to the shader pack for Atmospherics' colour (r, g, b) of the current quad:
   * - not rounded to the pixel shader's ten brightness steps per channel (until 2.6.37 it was): the shader dithers
   *   between two steps texel by texel, a vertex colour can only take one, and the nearest step of each channel on
   *   its own turned off-white and beige shapes into pastel tiles (lilac and mint sea of clouds, red and yellow
   *   downburst ring);
   * - lit surfaces a little darker in the dark tones: a pack's sunlight is strong, and storm-grey clouds (mammatus,
   *   a shelf cloud) came out pale lilac next to the mod's own look;
   * - self-lit sky bands (rainbows, halos, the red morning sky) under Complementary: that pack's program for
   *   self-lit entity geometry (made for mob eyes) brightens every colour by half and shifts yellows toward red and
   *   cyans toward white, which washed rainbows out. The colour is chosen so that the pack's result is the colour
   *   the mod asked for. Glow sprites (meteors, wisps, lightning) are left to glow.
   */
  public static void colour(float r, float g, float b) {
    int ri = Math.max(0, Math.min(255, (int) (r * 255f + 0.5f))), gi = Math.max(0, Math.min(255, (int) (g * 255f + 0.5f))),
        bi = Math.max(0, Math.min(255, (int) (b * 255f + 0.5f)));
    if (lit) { // a table instead of Math.pow: a mammatus cloud alone writes 120,000 vertices a frame
      cr = LIT[ri]; cg = LIT[gi]; cb = LIT[bi];
    } else if (glowTexel <= 0 && boltDepth == 0 && complementary()) {
      int key = ri << 16 | gi << 8 | bi, slot = (key * 0x9E3779B1) >>> 20; // 4096 slots: events use few colours
      if (SOLVED_KEY[slot] != key + 1) {
        r = ri / 255f; g = gi / 255f; b = bi / 255f;
        float tr = (float) Math.pow(r, 2.2), tg = (float) Math.pow(g, 2.2), tb = (float) Math.pow(b, 2.2); // wanted result (linear)
        for (int i = 0; i < 4; i++) { // gbuffers_spidereyes: pow(c, 1.5) * (1.5 + tweaks for mob eyes)
          float base = 1.5f - 0.5f * (float) Math.sqrt(r * g * b) + 5f * Math.max(0f, g * b - r);
          float purple = Math.max(0f, r * b - g), yellow = 0.7f * Math.max(0f, r * g - b);
          float mr = base + 4.1f * purple, mg = base + 3f * purple - yellow, mb = base + 4.1f * purple - yellow;
          r = solve(tr, mr); g = solve(tg, mg); b = solve(tb, mb);
        }
        SOLVED_KEY[slot] = key + 1; SOLVED[slot * 3] = r; SOLVED[slot * 3 + 1] = g; SOLVED[slot * 3 + 2] = b;
      }
      cr = SOLVED[slot * 3]; cg = SOLVED[slot * 3 + 1]; cb = SOLVED[slot * 3 + 2];
    } else {
      cr = ri / 255f; cg = gi / 255f; cb = bi / 255f;
    }
  }

  /** lit surfaces: colour to the power 1.4, per 8-bit step. */
  private static final float[] LIT = new float[256];
  private static final int[] SOLVED_KEY = new int[4096];
  private static final float[] SOLVED = new float[4096 * 3];
  static { for (int i = 0; i < 256; i++) LIT[i] = (float) Math.pow(i / 255.0, 1.4); }

  private static float solve(float target, float mult) {
    return (float) Math.max(0, Math.min(1, Math.pow(target / Math.max(0.3f, mult), 2.0 / 3.0)));
  }

  /**
   * The quad being written is self-lit and near, for a pack whose self-lit program draws the texture only and drops the
   * vertex colour (MakeUp: rainbows and wisps came out white). There it is drawn as ordinary entity geometry at full
   * light instead (AtmosPackSafeNormalMixin), which keeps the colour. Only as far as that pack fogs things out: see begin().
   */
  public static boolean fullBright;

  /**
   * Atmospherics' glowing spectacle effects (comet head and tails, light pillars, rays) are being drawn under Photon as
   * ordinary geometry at full light (AtmosCometHeadSkyMixin), pulled in like sky events (AtmosSpectacleFxMixin).
   */
  public static boolean glowFullBright;

  private static boolean colourlessGlow() { pack(); return makeup; }

  /** MakeUp is the shader pack in use (its self-lit program drops the vertex colour). */
  public static boolean makeUp() { pack(); return makeup; }

  private static long packAt;
  private static boolean complementary, makeup, photon, superDuper;

  /**
   * Where lit event surfaces are queued. SuperDuperVanilla paints its sky over entity geometry that is drawn after its
   * deferred pass, so drawn at the end of Atmospherics' pass a supercell, seen against the sky, vanished (only what lay
   * in front of land or sea showed). Atmospherics hands its own geometry to the game's shared buffers instead. Iris
   * draws those at its translucent pass, which under this pack comes before Atmospherics' pass, so they go out with the
   * next frame's, and that shows there. Under SuperDuperVanilla lit surfaces go the same way, so they keep step with
   * Atmospherics' own. Not for the other packs: they were tested with the surfaces drawn at once.
   */
  private static MultiBufferSource.BufferSource litSource() {
    if (superDuper()) {
      MultiBufferSource.BufferSource shared = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
      if (shared.getClass() != MultiBufferSource.BufferSource.class) return shared; // Iris's buffered source, not vanilla's
    }
    return source;
  }

  private static boolean superDuper() { pack(); return superDuper; }

  private static boolean complementary() { pack(); return complementary; }

  /** Photon is the shader pack in use. */
  public static boolean photon() { pack(); return photon; }

  /**
   * Photon hides everything beyond the render distance, and sky events (comet, meteors, rainbows, aurora) are drawn
   * further out than that. Under Photon each of their vertices is pulled in along its line of sight to 80 % of the
   * render distance: every corner lands on the same spot of the screen, so the event looks the same, but in range.
   * Returns the factor for a vertex at camera-relative (x, y, z).
   */
  public static float photonPull(float x, float y, float z) {
    float reach = net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 0.8f;
    float d = (float) Math.sqrt(x * x + y * y + z * z);
    return d > reach ? reach / d : 1f;
  }

  private static void pack() {
    long now = System.nanoTime();
    if (now - packAt < 1_000_000_000L) return;
    packAt = now;
    String pack = com.enzonic.aeronauticswinds.client.ShaderPackClouds.loaded();
    String name = pack == null ? "" : pack.toLowerCase(java.util.Locale.ROOT);
    complementary = name.contains("complementary");
    makeup = name.contains("makeup");
    photon = name.contains("photon");
    superDuper = name.replaceAll("[^a-z]", "").contains("superduper");
  }

  /** Draws everything queued this frame (end of Atmospherics' event pass). */
  public static void flush() {
    inQuad = false; splitting = false; looseCount = 0; boltDepth = 0; // never carry a half-written quad into the next frame
    if (!any || source == null) return;
    any = false;
    source.endBatch();
  }

  /**
   * Takes the four vertices of a quad the way Atmospherics writes them (position, colour, texture, overlay, light,
   * normal - the normal last) and hands them on as two triangles.
   */
  private static final class Triangles implements VertexConsumer {
    private VertexConsumer out;
    private int n;
    private final float[][] pos = new float[4][3], uv = new float[4][2], normal = new float[4][3];
    private final int[][] colour = new int[4][4], overlay = new int[4][2], light = new int[4][2];
    private static final int[] ORDER = {0, 1, 2, 0, 2, 3};

    VertexConsumer into(VertexConsumer target) { out = target; n = 0; return this; }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
      if (n > 3) n = 0;
      pos[n][0] = x; pos[n][1] = y; pos[n][2] = z;
      return this;
    }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { int[] c = colour[n]; c[0] = r; c[1] = g; c[2] = b; c[3] = a; return this; }
    @Override public VertexConsumer setUv(float u, float v) { uv[n][0] = u; uv[n][1] = v; return this; }
    @Override public VertexConsumer setUv1(int u, int v) { overlay[n][0] = u; overlay[n][1] = v; return this; }
    @Override public VertexConsumer setUv2(int u, int v) { light[n][0] = u; light[n][1] = v; return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) {
      normal[n][0] = x; normal[n][1] = y; normal[n][2] = z;
      if (++n < 4) return this;
      n = 0;
      for (int i : ORDER)
        out.addVertex(pos[i][0], pos[i][1], pos[i][2]).setColor(colour[i][0], colour[i][1], colour[i][2], colour[i][3])
            .setUv(uv[i][0], uv[i][1]).setUv1(overlay[i][0], overlay[i][1]).setUv2(light[i][0], light[i][1])
            .setNormal(normal[i][0], normal[i][1], normal[i][2]);
      return this;
    }
  }
}
