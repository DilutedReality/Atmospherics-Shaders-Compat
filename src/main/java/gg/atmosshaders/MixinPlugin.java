package gg.atmosshaders;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Decides which patches apply, by the versions that are installed.
 * - The Gears & Grimoires modpack carried these same fixes inside its own compat mod (gg_compat_fixes) up to version
 *   2.6.41. With such a version installed every patch would be applied twice, so this mod then stays off and leaves the
 *   work to that copy. Without that mod (everyone else) nothing changes.
 * - Create: Atmospherics 2.1 no longer draws beach surf and tsunami floods while a shader pack is on (it draws the
 *   coast through the pack's own water instead), and its surf code was rewritten. The two surf patches are for 2.0 only.
 */
public final class MixinPlugin implements IMixinConfigPlugin {
  private static final Logger LOG = LoggerFactory.getLogger(AtmosphericsShaderFixes.ID);
  /** mixins (simple class names) that are for Create: Atmospherics 2.0 only */
  private static final Set<String> ONLY_2_0 = Set.of("AtmosSwashDepthMixin", "AtmosSwashPackWaterMixin");

  private boolean off;
  private boolean atmos21;
  /** patches left out by hand, for tracking down a problem: -Datmospherics_shader_fixes.skip=AtmosSwashPackWaterMixin,... */
  private final Set<String> skip = new java.util.HashSet<>();

  @Override
  public void onLoad(String mixinPackage) {
    for (String name : System.getProperty(AtmosphericsShaderFixes.ID + ".skip", "").split(","))
      if (!name.isBlank()) skip.add(name.trim());
    if (!skip.isEmpty()) LOG.info("Patches left out by -D{}.skip: {}", AtmosphericsShaderFixes.ID, skip);
    try {
      var file = LoadingModList.get().getModFileById("gg_compat_fixes");
      if (file != null && !file.getMods().isEmpty()) {
        var have = file.getMods().get(0).getVersion();
        if (have.compareTo(new DefaultArtifactVersion("2.6.42")) < 0) {
          off = true;
          LOG.info("gg_compat_fixes {} already contains these fixes, so this mod stays off", have);
        }
      }
    } catch (Throwable t) {
      // an unexpected loader version: just apply the fixes
    }
    try {
      var file = LoadingModList.get().getModFileById("aeronauticswinds");
      if (file != null && !file.getMods().isEmpty()) {
        ArtifactVersion atmos = file.getMods().get(0).getVersion();
        atmos21 = atmos.compareTo(new DefaultArtifactVersion("2.1.0")) >= 0;
        if (!off) LOG.info("Create: Atmospherics {}: {}", atmos, atmos21 ? "applying the fixes for 2.1 (beach surf is the shader pack's own there)"
            : "applying the fixes for 2.0");
      }
    } catch (Throwable t) {
      // an unexpected loader version: treat it as 2.0, whose patches simply find nothing to change in a later version
    }
  }

  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    if (off) return false;
    String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
    if (skip.contains(simple)) return false;
    return !(atmos21 && ONLY_2_0.contains(simple));
  }

  @Override public String getRefMapperConfig() { return null; }
  @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
  @Override public List<String> getMixins() { return null; }
  @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
  @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
