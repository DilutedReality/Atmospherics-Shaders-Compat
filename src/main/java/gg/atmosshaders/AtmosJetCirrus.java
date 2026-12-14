package gg.atmosshaders;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.util.LinkedHashMap;

/**
 * Create: Atmospherics' jet stream cirrus under a shader pack. Without shaders the streaky cloud bands are painted per
 * pixel by the mod's own shader (aw_jet.fsh). A shader pack cannot run that shader, and the mod's fallback only
 * evaluates a rough stand-in pattern at the corners of its 32-block strips: all that survived were small dark
 * six-sided blotches around every other corner (and they wrote depth, so the pack shaded the sky behind them as if it
 * were solid). Here the same strips are drawn with the shader's real pattern baked into a texture
 * (textures/fx/jet_cirrus.png, see tools/test-programs/JetCirrusTexture.java) as self-lit see-through geometry that
 * does not write depth, which every shader pack renders. Photon draws nothing through its self-lit program here and
 * hides what lies beyond the render distance (the strips run 600 blocks and more out): under Photon they are ordinary
 * geometry at full light, pulled in like sky events (AtmosPixelEmu.photonPull). Render thread only.
 */
public final class AtmosJetCirrus {
  /** shader u-units (64 blocks each) per repeat of the texture */
  private static final double PERIOD = 16.0;
  private static final int ROWS = 32;

  /** true while VoyageRenderer.jetCirrus is emitting its strips under a shader pack */
  public static boolean active;
  private static RenderType type, photonType;
  private static MultiBufferSource.BufferSource source;
  private static VertexConsumer vc;
  private static double shift;
  private static boolean photon;

  private AtmosJetCirrus() {}

  /** @param time the event clock in ticks, as handed to VoyageRenderer.jetCirrus */
  public static void begin(double time) {
    if (type == null) {
      ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("atmospherics_shader_fixes", "textures/fx/jet_cirrus.png");
      type = RenderType.entityTranslucentEmissive(texture);
      photonType = RenderType.entityTranslucent(texture);
      LinkedHashMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
      fixed.put(type, new ByteBufferBuilder(131072));
      fixed.put(photonType, new ByteBufferBuilder(131072));
      source = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(4096));
    }
    photon = AtmosPixelEmu.photon();
    // Atmospherics slides its stand-in pattern by "time / 20 * 26 % 64" blocks, which jumps back every 2.5 s.
    // Undo that and slide like its shader does instead: 0.4 u-units a second, in 8 steps a second, wrapped at the
    // texture's repeat so the numbers stay small.
    double undo = (time / 20.0 * 26.0 % 64.0) / 64.0;
    double slide = Math.floor(time / 20.0 * 8.0) / 8.0 * 0.40;
    shift = undo - slide % PERIOD;
    vc = source.getBuffer(photon ? photonType : type);
    active = true;
  }

  /** One strip corner: u along the jet in shader units, v across the lane (-1 .. 1), a the strip's opacity there. */
  public static void vertex(PoseStack.Pose pose, Vector3f p, float u, float v, float r, float g, float b, float a) {
    float tu = (float) ((u + shift) / PERIOD);
    float tv = 0.5f + v * (0.5f - 0.5f / ROWS);
    float x = p.x, y = p.y, z = p.z;
    if (photon) { float k = AtmosPixelEmu.photonPull(x, y, z); x *= k; y *= k; z *= k; }
    vc.addVertex(pose, x, y, z).setColor(r, g, b, Math.max(0f, Math.min(1f, a))).setUv(tu, tv)
        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
  }

  public static void end() {
    active = false;
    vc = null;
    if (source != null) source.endBatch();
  }
}
