package gg.atmosshaders;

import com.enzonic.aeronauticswinds.WindsSim;
import com.enzonic.aeronauticswinds.client.AuroraRenderer;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Create: Atmospherics' aurora under a shader pack. Atmospherics draws it in the sky pass then, which packs that build
 * their own sky (MakeUp) never show. Here the same curtains (AuroraRenderer.render, its plain green-to-violet colours)
 * are drawn in the world pass as self-lit translucent geometry instead, pulled in to {@link #SCALE} of their distance
 * (same place in the sky, but inside the pack's fog range). Not under MakeUp (see AtmosAuroraOnceMixin). Render thread only.
 */
public final class AtmosAurora {
  private static final float SCALE = 0.55f;
  private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("atmospherics_shader_fixes", "textures/fx/white.png");
  private static MultiBufferSource.BufferSource source;

  private AtmosAurora() {}

  public static void draw(Vec3 cam, float partial) {
    Minecraft mc = Minecraft.getInstance();
    ClientLevel level = mc.level;
    if (level == null) return;
    WindsSim.Simulation sim = WindsSim.getOrNull(level);
    if (sim == null) return;
    if (source == null) source = MultiBufferSource.immediate(new ByteBufferBuilder(65536));
    // Photon draws nothing through its self-lit program here: ordinary geometry at full light instead (as for MakeUp's
    // rainbows, see AtmosPixelEmu.fullBright)
    RenderType type = AtmosPixelEmu.photon() ? RenderType.entityTranslucent(WHITE) : RenderType.entityTranslucentEmissive(WHITE);
    AuroraRenderer.render(level, sim, new Filled(source.getBuffer(type)), new PoseStack().last(), cam.x, cam.y, cam.z, partial);
    source.endBatch(type);
  }

  /** Adds the overlay and light AuroraRenderer does not write (entity vertex format), and pulls vertices in. */
  private static final class Filled implements VertexConsumer {
    private final VertexConsumer out;

    Filled(VertexConsumer out) { this.out = out; }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
      x *= SCALE; y *= SCALE; z *= SCALE;
      if (AtmosPixelEmu.photon()) { float k = AtmosPixelEmu.photonPull(x, y, z); x *= k; y *= k; z *= k; } // see photonPull
      out.addVertex(x, y, z).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT);
      return this;
    }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { out.setColor(r, g, b, a); return this; }
    @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
  }
}
