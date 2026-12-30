package dev.compactmods.compacttunnels.mixin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies the FTB Chunks compatibility mixins only when FTB Chunks is loaded. */
public final class CompactTunnelsMixinPlugin implements IMixinConfigPlugin {
  private static final Map<String, String> INTERFACE_CHECKS =
      Map.of(
          "com/simibubi/create/content/kinetics/base/KineticBlockEntity",
          "dev/compactmods/compacttunnels/modules/compactmachines/IKineticBlockEntity",
          "com/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity",
          "dev/compactmods/compacttunnels/modules/compactmachines/IChainConveyorEndpoint",
          "com/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlock",
          "dev/compactmods/compacttunnels/modules/compactmachines/IChainConveyorBlock");

  @Override
  public void onLoad(String mixinPackage) {}

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    if (targetClassName.startsWith("com.simibubi.create")) {
      return isModLoaded("create");
    }
    return isModLoaded("ftbchunks");
  }

  @Override
  public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(
      String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    if (!targetClassName.startsWith("com.simibubi.create")) {
      return;
    }

    for (var method : targetClass.methods) {
      for (AbstractInsnNode insn = method.instructions.getFirst();
          insn != null;
          insn = insn.getNext()) {
        if (insn instanceof TypeInsnNode typeInsn && typeInsn.getOpcode() == Opcodes.INSTANCEOF) {
          final String replacement = INTERFACE_CHECKS.get(typeInsn.desc);
          if (replacement != null) {
            typeInsn.desc = replacement;
          }
        }
      }
    }
  }

  @Override
  public void postApply(
      String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

  private static boolean isModLoaded(String modId) {
    if (ModList.get() == null) {
      return FMLLoader.getLoadingModList().getMods().stream()
          .map(ModInfo::getModId)
          .anyMatch(modId::equals);
    }

    return ModList.get().isLoaded(modId);
  }
}
