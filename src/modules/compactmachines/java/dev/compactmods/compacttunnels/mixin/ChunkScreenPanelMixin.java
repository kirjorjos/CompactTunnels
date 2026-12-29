package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ChunkButtonAccess;
import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupDisplay;
import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.client.gui.ChunkScreen;
import dev.ftb.mods.ftbchunks.client.gui.ChunkScreenPanel;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ImageIcon;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftbteams.api.property.TeamProperties;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkScreenPanel.class)
public abstract class ChunkScreenPanelMixin {
  private static final ImageIcon COMPACTTUNNELS_FORCE_LOAD_ICON =
      new ImageIcon(ResourceLocation.fromNamespaceAndPath("ftbchunks", "textures/force_loaded.png"));
  private static final ImageIcon COMPACTTUNNELS_CHECKERED_ICON =
      new ImageIcon(ResourceLocation.fromNamespaceAndPath("ftbchunks", "textures/checkered.png"));

  @Shadow private List<?> chunkButtons;
  @Shadow private Set<XZ> selectedChunks;
  @Shadow private ChunkScreen chunkScreen;
  @Shadow public int tileSizeX;
  @Shadow public int tileSizeY;

  @Inject(method = "drawBackground", at = @At("TAIL"))
  private void compacttunnels$drawRoomGroupTiles(
      GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
    final Player player = Minecraft.getInstance().player;
    if (player == null || chunkScreen == null) {
      return;
    }
    final MapDimension dimension = chunkScreen.getDimension();

    final int maxWidth = w / FTBChunks.TILES * FTBChunks.TILES;
    final int maxHeight = h / FTBChunks.TILES * FTBChunks.TILES;
    final int sx = x + (w - maxWidth) / 2;
    final int sy = y + (h - maxHeight) / 2;
    final int startChunkX = player.chunkPosition().x - FTBChunks.TILE_OFFSET;
    final int startChunkZ = player.chunkPosition().z - FTBChunks.TILE_OFFSET;

    for (ClientRoomGroups.VisibleGroup visible : ClientRoomGroups.visibleGroups(dimension)) {
      if (!visible.forceLoaded() || visible.team() == null || visible.display() == null) {
        continue;
      }
      final Color4I teamColor = visible.team().getProperties().get(TeamProperties.COLOR);
      final float[] hsb =
          Color4I.RGBtoHSB(teamColor.redi(), teamColor.greeni(), teamColor.bluei(), null);
      hsb[0] = (hsb[0] + 0.5F) % 1F;
      final Color4I forceColor = Color4I.hsb(hsb[0], hsb[1], hsb[2]);
      compacttunnels$drawTiled(
          graphics,
          COMPACTTUNNELS_FORCE_LOAD_ICON,
          forceColor,
          visible.display(),
          startChunkX,
          startChunkZ,
          sx,
          sy,
          maxWidth,
          maxHeight);
    }

    final Set<ResourceLocation> activeGroups = new LinkedHashSet<>();
    for (Object button : chunkButtons) {
      if (button instanceof Widget widget
          && widget.isMouseOver()
          && button instanceof ChunkButtonAccess access) {
        final XZ chunkPos = access.compacttunnels$chunkPos();
        final ResourceLocation groupId =
            ClientRoomGroups.groupIdFor(
                dimension, new ChunkPos(chunkPos.x(), chunkPos.z()));
        if (groupId != null) {
          activeGroups.add(groupId);
        }
      }
    }
    for (XZ chunkPos : selectedChunks) {
      final ResourceLocation groupId =
          ClientRoomGroups.groupIdFor(dimension, new ChunkPos(chunkPos.x(), chunkPos.z()));
      if (groupId != null) {
        activeGroups.add(groupId);
      }
    }

    for (ResourceLocation groupId : activeGroups) {
      final RoomGroupDisplay display = ClientRoomGroups.displayFor(dimension, groupId);
      if (display == null) {
        continue;
      }
      compacttunnels$drawHighlight(
          graphics,
          display,
          startChunkX,
          startChunkZ,
          sx,
          sy,
          maxWidth,
          maxHeight);
    }
  }

  private void compacttunnels$drawTiled(
      GuiGraphics graphics,
      Icon icon,
      Color4I color,
      RoomGroupDisplay display,
      int startChunkX,
      int startChunkZ,
      int sx,
      int sy,
      int maxWidth,
      int maxHeight) {
    final int rx1 = compacttunnels$screenX(display.minBlockX(), startChunkX, sx, tileSizeX);
    final int rz1 = compacttunnels$screenZ(display.minBlockZ(), startChunkZ, sy, tileSizeY);
    final int rx2 = compacttunnels$screenX(display.maxBlockX(), startChunkX, sx, tileSizeX);
    final int rz2 = compacttunnels$screenZ(display.maxBlockZ(), startChunkZ, sy, tileSizeY);
    final int left = Math.max(rx1, sx);
    final int top = Math.max(rz1, sy);
    final int right = Math.min(rx2, sx + maxWidth);
    final int bottom = Math.min(rz2, sy + maxHeight);
    if (left >= right || top >= bottom) {
      return;
    }

    compacttunnels$withScissor(
        graphics,
        left,
        top,
        right,
        bottom,
        () -> {
          final Icon tinted = icon.withColor(color);
          final int minCx = Mth.floor(display.minBlockX() / 16.0);
          final int maxCx = Mth.floor((display.maxBlockX() - 1) / 16.0);
          final int minCz = Mth.floor(display.minBlockZ() / 16.0);
          final int maxCz = Mth.floor((display.maxBlockZ() - 1) / 16.0);
          for (int cz = minCz; cz <= maxCz; cz++) {
            for (int cx = minCx; cx <= maxCx; cx++) {
              final int px = sx + (cx - startChunkX) * tileSizeX;
              final int py = sy + (cz - startChunkZ) * tileSizeY;
              tinted.draw(graphics, px, py, tileSizeX, tileSizeY);
            }
          }
        });
  }

  private void compacttunnels$drawHighlight(
      GuiGraphics graphics,
      RoomGroupDisplay display,
      int startChunkX,
      int startChunkZ,
      int sx,
      int sy,
      int maxWidth,
      int maxHeight) {
    final int rx1 = compacttunnels$screenX(display.minBlockX(), startChunkX, sx, tileSizeX);
    final int rz1 = compacttunnels$screenZ(display.minBlockZ(), startChunkZ, sy, tileSizeY);
    final int rx2 = compacttunnels$screenX(display.maxBlockX(), startChunkX, sx, tileSizeX);
    final int rz2 = compacttunnels$screenZ(display.maxBlockZ(), startChunkZ, sy, tileSizeY);
    final int left = Math.max(rx1, sx);
    final int top = Math.max(rz1, sy);
    final int right = Math.min(rx2, sx + maxWidth);
    final int bottom = Math.min(rz2, sy + maxHeight);
    if (left >= right || top >= bottom) {
      return;
    }

    compacttunnels$withScissor(
        graphics,
        left,
        top,
        right,
        bottom,
        () -> {
          Color4I.WHITE.withAlpha(100).draw(graphics, rx1, rz1, rx2 - rx1, rz2 - rz1);
          final Icon checkered = COMPACTTUNNELS_CHECKERED_ICON.withColor(Color4I.GRAY.withAlpha(150));
          final int minCx = Mth.floor(display.minBlockX() / 16.0);
          final int maxCx = Mth.floor((display.maxBlockX() - 1) / 16.0);
          final int minCz = Mth.floor(display.minBlockZ() / 16.0);
          final int maxCz = Mth.floor((display.maxBlockZ() - 1) / 16.0);
          for (int cz = minCz; cz <= maxCz; cz++) {
            for (int cx = minCx; cx <= maxCx; cx++) {
              final int px = sx + (cx - startChunkX) * tileSizeX;
              final int py = sy + (cz - startChunkZ) * tileSizeY;
              checkered.draw(graphics, px, py, tileSizeX, tileSizeY);
            }
          }
        });
  }

  private static int compacttunnels$screenX(int blockX, int startChunkX, int sx, int tileSizeX) {
    return sx + (int) Math.round((blockX / 16.0 - startChunkX) * tileSizeX);
  }

  private static int compacttunnels$screenZ(int blockZ, int startChunkZ, int sy, int tileSizeY) {
    return sy + (int) Math.round((blockZ / 16.0 - startChunkZ) * tileSizeY);
  }

  private static void compacttunnels$withScissor(
      GuiGraphics graphics, int left, int top, int right, int bottom, Runnable action) {
    graphics.enableScissor(left, top, right, bottom);
    try {
      action.run();
    } finally {
      graphics.disableScissor();
    }
  }
}
