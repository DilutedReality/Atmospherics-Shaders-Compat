package gg.atmosshaders;

import com.enzonic.aeronauticswinds.client.IrisCloudCompat;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;

/**
 * Beach surf and tsunami flood water of Create: Atmospherics under a shader pack. The mod draws that water (where no
 * water block exists: waves running up a beach, a tsunami over land) as sheets with the vanilla water texture, as
 * "entity" geometry. Without shaders that matches the sea. A shader pack shades its own water completely differently
 * (reflections, its own colour and waves), so the sheets stood out as flat teal tiles on the beach and as a blocky
 * dark-blue wave, with pale see-through walls hanging from their edges.
 *
 * Here the sheets are handed to the shader pack as real water instead: they are drawn as translucent terrain (which
 * Iris gives the water program of the pack) and tagged with the block id the pack uses for water, so the pack shades
 * them exactly like the sea next to them. The thin dark "wet sand" and "silt" overlays, which packs turned into black
 * patches, are left out under a pack; the white foam is drawn as before. Without shaders nothing changes.
 * Iris is reached by reflection; if anything about it differs, the mod draws as it did before. Render thread only.
 */
public final class AtmosPackWater {
  private static final Logger LOG = LoggerFactory.getLogger("atmospherics_shader_fixes");
  public static final int NONE = 0, WATER = 1, OVERLAY = 2;

  /** what the ShorelineSwash helper running now is drawing (set at the head of quad / smoothQuad / sides) */
  public static int kind;
  private static boolean wanted, foamPhase, failed, open;
  private static int waterId = -1;
  private static MultiBufferSource.BufferSource source;
  private static VertexConsumer water;
  private static Class<?> sensitive;
  private static Method beginBlock, endBlock, blockIds;
  private static Object settings;

  private AtmosPackWater() {}

  /**
   * Start of ShorelineSwash.onRenderStage at AFTER_TRANSLUCENT_BLOCKS (the stage it draws in).
   * Not under Photon: with the surf in Photon's water program the graphics driver stopped responding during storms
   * (three times out of three in tests, never without this fix), so there the surf stays as Atmospherics draws it.
   */
  public static void frameStart() {
    if (open) closeBatch(); // a frame that stopped half way (an error in Atmospherics) must not leave the batch open
    kind = NONE;
    foamPhase = false;
    wanted = false;
    if (failed || !IrisCloudCompat.isShaderPackInUse()) return;
    String pack = com.enzonic.aeronauticswinds.client.ShaderPackClouds.loaded();
    if (pack != null && pack.toLowerCase(java.util.Locale.ROOT).contains("photon")) return;
    try {
      if (settings == null) {
        Class<?> c = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
        blockIds = c.getMethod("getBlockStateIds");
        sensitive = Class.forName("net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder");
        beginBlock = sensitive.getMethod("beginBlock", int.class, byte.class, byte.class, int.class, int.class, int.class);
        endBlock = sensitive.getMethod("endBlock");
        settings = c.getField("INSTANCE").get(null);
      }
      Object ids = blockIds.invoke(settings); // a fastutil Object2IntMap<BlockState>, read as a plain Map
      Object id = ids instanceof java.util.Map<?, ?> m ? m.get(Blocks.WATER.defaultBlockState()) : null;
      waterId = id instanceof Integer n ? n : -1;
      wanted = waterId >= 0; // a pack that does not single out water keeps the drawing of the mod
    } catch (Throwable t) {
      failed = true;
      LOG.warn("Shader-pack water for Create: Atmospherics surf is off (Iris internals differ): {}", t.toString());
    }
  }

  /** The consumer a ShorelineSwash vertex goes to. */
  public static VertexConsumer route(VertexConsumer original) {
    if (!wanted || foamPhase || kind == NONE) return original;
    if (kind == OVERLAY) return Sink.INSTANCE;
    if (!open) {
      try {
        if (source == null) {
          LinkedHashMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
          fixed.put(RenderType.translucent(), new ByteBufferBuilder(262144));
          source = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(1024));
        }
        VertexConsumer vc = source.getBuffer(RenderType.translucent());
        if (!sensitive.isInstance(vc)) { wanted = false; source.endBatch(); return original; }
        beginBlock.invoke(vc, waterId, (byte) 1, (byte) 0, 0, 0, 0);
        water = vc;
        open = true;
      } catch (Throwable t) {
        failed = true;
        wanted = false;
        LOG.warn("Shader-pack water for Create: Atmospherics surf is off: {}", t.toString());
        return original;
      }
    }
    return water;
  }

  /** The water sheets are complete (ShorelineSwash ended its first batch); the foam follows, drawn as before. */
  public static void sheetsDone() {
    foamPhase = true;
    kind = NONE;
    if (open) closeBatch();
  }

  private static void closeBatch() {
    open = false;
    try {
      endBlock.invoke(water);
    } catch (Throwable ignored) {}
    water = null;
    source.endBatch();
  }

  /** Swallows the overlays that are left out under a shader pack. */
  private static final class Sink implements VertexConsumer {
    static final Sink INSTANCE = new Sink();
    @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
  }
}
