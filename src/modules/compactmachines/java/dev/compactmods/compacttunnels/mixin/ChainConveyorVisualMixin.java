package dev.compactmods.compacttunnels.mixin;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.transform.Rotate;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorVisual")
public abstract class ChainConveyorVisualMixin {
  @Unique private BlockPos compacttunnels$guardConnection;

  @Unique private static ChainConveyorBlockEntity compacttunnels$blockEntity(Object visual) {
    for (Class<?> type = visual.getClass(); type != null; type = type.getSuperclass()) {
      try {
        final Field field = type.getDeclaredField("blockEntity");
        field.setAccessible(true);
        final Object value = field.get(visual);
        return value instanceof ChainConveyorBlockEntity be ? be : null;
      } catch (NoSuchFieldException ignored) {
      } catch (ReflectiveOperationException | RuntimeException ignored) {
        return null;
      }
    }
    return null;
  }

  @Redirect(
      method = "setupGuards",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
      remap = false)
  private Object compacttunnels$captureConnection(Map<?, ?> map, Object key) {
    if (key instanceof BlockPos pos) {
      compacttunnels$guardConnection = pos;
    }
    return map.get(key);
  }

  @Redirect(
      method = "setupGuards",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/engine_room/flywheel/lib/instance/TransformedInstance;rotateYDegrees(F)Ldev/engine_room/flywheel/lib/transform/Rotate;"),
      remap = false)
  private Rotate compacttunnels$guardYaw(TransformedInstance instance, float yaw) {
    final ChainConveyorBlockEntity be = compacttunnels$blockEntity(this);
    return instance.rotateYDegrees(
        ChainTunnelHooks.guardYaw(be, compacttunnels$guardConnection, yaw));
  }
}
