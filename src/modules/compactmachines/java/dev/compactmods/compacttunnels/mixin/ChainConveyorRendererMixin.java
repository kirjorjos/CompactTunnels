package dev.compactmods.compacttunnels.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRenderer;
import dev.compactmods.compacttunnels.modules.compactmachines.ChainTunnelHooks;
import dev.engine_room.flywheel.lib.transform.Rotate;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import java.util.Map;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRenderer")
public abstract class ChainConveyorRendererMixin {
  @Unique private ChainConveyorBlockEntity compacttunnels$renderingBe;
  @Unique private BlockPos compacttunnels$renderingConnection;

  @Inject(method = "renderChains", at = @At("HEAD"), remap = false)
  private void compacttunnels$beginChains(
      ChainConveyorBlockEntity be,
      PoseStack ms,
      MultiBufferSource buffer,
      int light,
      int overlay,
      CallbackInfo ci) {
    compacttunnels$renderingBe = be;
    compacttunnels$renderingConnection = null;
  }

  @Redirect(
      method = "renderChains",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
      remap = false)
  private Object compacttunnels$captureConnection(Map<?, ?> map, Object key) {
    if (key instanceof BlockPos pos) {
      compacttunnels$renderingConnection = pos;
    }
    return map.get(key);
  }

  @Redirect(
      method = "renderChains",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/createmod/catnip/render/SuperByteBuffer;rotateYDegrees(F)Ldev/engine_room/flywheel/lib/transform/Rotate;"),
      remap = false)
  private Rotate compacttunnels$guardYaw(SuperByteBuffer buffer, float yaw) {
    return buffer.rotateYDegrees(
        ChainTunnelHooks.guardYaw(
            compacttunnels$renderingBe, compacttunnels$renderingConnection, yaw));
  }

  @Inject(method = "renderChains", at = @At("TAIL"), remap = false)
  private void compacttunnels$secondStrands(
      ChainConveyorBlockEntity be,
      PoseStack ms,
      MultiBufferSource buffer,
      int light,
      int overlay,
      CallbackInfo ci) {
    final Level level = be.getLevel();
    if (level == null) {
      return;
    }

    float time = AnimationTickHolder.getRenderTime(level) / (360f / Math.abs(be.getSpeed()));
    time %= 1;
    if (time < 0) {
      time += 1;
    }
    final float animation = time - 0.5f;

    final BlockPos tilePos = be.getBlockPos();
    for (BlockPos connection : be.connections) {
      final Vec3[] strand = ChainTunnelHooks.secondStrand(be, connection);
      if (strand == null) {
        continue;
      }
      final Vec3 start = strand[0];
      final Vec3 end = strand[1];
      final Vec3 diff = end.subtract(start);
      final double yaw = (float) Mth.RAD_TO_DEG * Mth.atan2(diff.x, diff.z);
      final double pitch =
          (float) Mth.RAD_TO_DEG * Mth.atan2(diff.y, diff.multiply(1, 0, 1).length());
      final Vec3 startOffset = start.subtract(Vec3.atCenterOf(tilePos));

      ms.pushPose();
      final var chain = TransformStack.of(ms);
      chain.center();
      chain.translate(startOffset);
      chain.rotateYDegrees((float) yaw);
      chain.rotateXDegrees(90 - (float) pitch);
      chain.rotateYDegrees(45);
      chain.translate(0, 8 / 16f, 0);
      chain.uncenter();

      final BlockPos targetPos = tilePos.offset(connection);
      final int light1 =
          LightTexture.pack(
              level.getBrightness(LightLayer.BLOCK, tilePos),
              level.getBrightness(LightLayer.SKY, tilePos));
      final int light2 =
          LightTexture.pack(
              level.getBrightness(LightLayer.BLOCK, targetPos),
              level.getBrightness(LightLayer.SKY, targetPos));
      final boolean far =
          Minecraft.getInstance().level == level
              && !Minecraft.getInstance()
                  .getBlockEntityRenderDispatcher()
                  .camera
                  .getPosition()
                  .closerThan(
                      Vec3.atCenterOf(tilePos)
                          .add(
                              connection.getX() / 2f,
                              connection.getY() / 2f,
                              connection.getZ() / 2f),
                      ChainConveyorRenderer.MIP_DISTANCE);

      ChainConveyorRenderer.renderChain(
          ms, buffer, animation, (float) start.distanceTo(end), light1, light2, far);
      ms.popPose();
    }
    compacttunnels$renderingBe = null;
    compacttunnels$renderingConnection = null;
  }
}
