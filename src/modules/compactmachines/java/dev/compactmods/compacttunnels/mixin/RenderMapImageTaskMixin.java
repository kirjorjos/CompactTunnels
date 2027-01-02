package dev.compactmods.compacttunnels.mixin;

import dev.compactmods.compacttunnels.client.ClientRoomGroups;
import dev.compactmods.compacttunnels.modules.compactmachines.RoomGroupDisplay;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.client.map.BiomeBlendMode;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapMode;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import dev.ftb.mods.ftbchunks.client.map.RenderMapImageTask;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColor;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColors;
import dev.ftb.mods.ftbchunks.client.map.color.ColorUtils;
import dev.ftb.mods.ftbchunks.client.map.color.CustomBlockColor;
import dev.ftb.mods.ftbchunks.net.LoadedChunkViewPacket;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.property.TeamProperties;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RenderMapImageTask.class)
public abstract class RenderMapImageTaskMixin {
  @Shadow private static boolean alwaysRenderChunksOnMap;

  @Shadow @Final public MapRegion region;

  @Shadow
  private static int getHeight(MapMode mode, int whf, short data, short height) {
    throw new AssertionError();
  }

  @Shadow
  protected abstract int[][] initFoliage(BiomeBlendMode blend, MapRegionData data);

  @Shadow
  protected abstract int[][] initGrass(BiomeBlendMode blend, MapRegionData data);

  @Shadow
  protected abstract int[][] initWater(BiomeBlendMode blend, MapRegionData data);

  @Shadow
  protected abstract Color4I getColor(BiomeBlendMode blendMode, int[][] colors, int ax, int az);

  @Overwrite
  public void runMapTask() {
    if (region.dimension.getManager().isInvalid()) {
      return;
    }

    final BiomeBlendMode blend = FTBChunksClientConfig.BIOME_BLEND.get();

    final MapRegionData data = region.getDataBlocking();
    final short[] heightW = new short[512];
    final short[] heightN = new short[512];
    final short[] waterLightAndBiomeW = new short[512];
    final short[] waterLightAndBiomeN = new short[512];
    int[][] foliage = null;
    int[][] grass = null;
    int[][] water = null;

    final MapRegion rWest = region.dimension.getRegions().get(region.pos.offset(-1, 0));

    if (rWest != null) {
      final MapRegionData d = rWest.getDataBlocking();

      for (int i = 0; i < 512; i++) {
        heightW[i] = d.height[511 + i * 512];
        waterLightAndBiomeW[i] = d.waterLightAndBiome[511 + i * 512];
      }
    } else {
      for (int i = 0; i < 512; i++) {
        heightW[i] = data.height[i * 512];
        waterLightAndBiomeW[i] = data.waterLightAndBiome[i * 512];
      }
    }

    final MapRegion rNorth = region.dimension.getRegions().get(region.pos.offset(0, -1));

    if (rNorth != null) {
      final MapRegionData d = rNorth.getDataBlocking();
      System.arraycopy(d.height, 511 * 512, heightN, 0, 512);
      System.arraycopy(d.waterLightAndBiome, 511 * 512, waterLightAndBiomeN, 0, 512);
    } else {
      System.arraycopy(data.height, 0, heightN, 0, 512);
      System.arraycopy(data.waterLightAndBiome, 0, waterLightAndBiomeN, 0, 512);
    }

    final float[] hsb = new float[3];
    final Team ownTeam = FTBTeamsAPI.api().getClientManager().selfTeam();
    final Level world = Minecraft.getInstance().level;
    final BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();

    final MapMode mapMode = FTBChunksClientConfig.MAP_MODE.get();
    final int waterHeightFactor = FTBChunksClientConfig.WATER_HEIGHT_FACTOR.get();
    final float noise = FTBChunksClientConfig.NOISE.get().floatValue();
    final boolean ownClaimedChunksOnMap = FTBChunksClientConfig.OWN_CLAIMED_CHUNKS_ON_MAP.get();
    final boolean claimedChunksOnMap = FTBChunksClientConfig.CLAIMED_CHUNKS_ON_MAP.get();
    final float saturation = FTBChunksClientConfig.SATURATION.get().floatValue();
    final float shadows = FTBChunksClientConfig.SHADOWS.get().floatValue();

    final int foliageDarkness = FTBChunksClientConfig.FOLIAGE_DARKNESS.get();
    final int grassDarkness = FTBChunksClientConfig.GRASS_DARKNESS.get();
    final int waterVisibility = FTBChunksClientConfig.WATER_VISIBILITY.get();
    final boolean reducedColorPalette = FTBChunksClientConfig.REDUCED_COLOR_PALETTE.get();

    final boolean chunkGrid = FTBChunksClientConfig.CHUNK_GRID.get();
    final Color4I weakLoadedTint = Color4I.rgba(255, 180, 0, 20);
    final Color4I weakLoadedTint2 = Color4I.rgba(255, 180, 0, 100);
    final Color4I strongLoadedTint = Color4I.RED.withAlpha(60);
    final Color4I strongLoadedTint2 = Color4I.RED.withAlpha(140);

    final List<RegionGroupOverlay> groupOverlays =
        compacttunnels$buildGroupOverlays(
            mapMode, ownTeam, ownClaimedChunksOnMap, claimedChunksOnMap);

    for (int cz = 0; cz < 32; cz++) {
      for (int cx = 0; cx < 32; cx++) {
        int loadedView = region.dimension.getLoadedView(region, cx, cz);
        final MapChunk c = region.getMapChunk(XZ.of(cx, cz));
        final Random random =
            new Random(region.pos.toLong() ^ (c == null ? 0L : c.getPos().toLong()));
        Color4I claimColor;
        int fullClaimColor;
        boolean claimBarUp;
        boolean claimBarDown;
        boolean claimBarLeft;
        boolean claimBarRight;
        final boolean isOwnChunk =
            c != null
                && c.getTeam().isPresent()
                && ownTeam.getTeamId().equals(c.getTeam().get().getTeamId());

        final boolean hasGroupDisplay =
            compacttunnels$hasActiveGroupDisplay(
                c, mapMode, ownTeam, ownClaimedChunksOnMap, claimedChunksOnMap);
        if (hasGroupDisplay) {
          loadedView = 0;
        }

        if (c != null
            && !hasGroupDisplay
            && c.getClaimedDate().isPresent()
            && (alwaysRenderChunksOnMap
                || (isOwnChunk ? ownClaimedChunksOnMap : claimedChunksOnMap))) {
          claimColor = c.getTeam().get().getProperty(TeamProperties.COLOR).withAlpha(100);
          fullClaimColor = ColorUtils.convertToNative(0xFF000000 | claimColor.rgb());
          claimBarUp = !c.connects(c.offsetBlocking(0, -1));
          claimBarDown = !c.connects(c.offsetBlocking(0, 1));
          claimBarLeft = !c.connects(c.offsetBlocking(-1, 0));
          claimBarRight = !c.connects(c.offsetBlocking(1, 0));
        } else {
          claimColor = Color4I.empty();
          fullClaimColor = 0;
          claimBarUp = false;
          claimBarDown = false;
          claimBarLeft = false;
          claimBarRight = false;
        }

        for (int z = 0; z < 16; z++) {
          for (int x = 0; x < 16; x++) {
            final int ax = cx * 16 + x;
            final int az = cz * 16 + z;
            final int index = ax + az * 512;
            final boolean tint2 = ax % 4 == (az % 2 == 0 ? 0 : 2);

            RegionGroupOverlay pixelOverlay = null;
            for (RegionGroupOverlay overlay : groupOverlays) {
              if (ax >= overlay.minX()
                  && ax < overlay.maxX()
                  && az >= overlay.minZ()
                  && az < overlay.maxZ()) {
                pixelOverlay = overlay;
                break;
              }
            }
            if (pixelOverlay != null && pixelOverlay.isBorder(ax, az)) {
              region.setRenderedMapImageRGBA(ax, az, pixelOverlay.fullClaimColor());
              continue;
            }

            if (c == null) {
              if (pixelOverlay != null) {
                Color4I col = Color4I.BLACK;
                if (pixelOverlay.forceLoaded()) {
                  col = col.withTint(tint2 ? strongLoadedTint2 : strongLoadedTint);
                } else {
                  col = col.withTint(pixelOverlay.claimColor());
                }
                region.setRenderedMapImageRGBA(
                    ax, az, ColorUtils.convertToNative(0xFF000000 | col.rgb()));
              } else if (loadedView == LoadedChunkViewPacket.LOADED) {
                region.setRenderedMapImageRGBA(
                    ax,
                    az,
                    ColorUtils.convertToNative(
                        0xFF000000
                            | Color4I.BLACK
                                .withTint(tint2 ? weakLoadedTint2 : weakLoadedTint)
                                .rgb()));
              } else if (loadedView == LoadedChunkViewPacket.FORCE_LOADED) {
                region.setRenderedMapImageRGBA(
                    ax,
                    az,
                    ColorUtils.convertToNative(
                        0xFF000000
                            | Color4I.BLACK
                                .withTint(tint2 ? strongLoadedTint2 : strongLoadedTint)
                                .rgb()));
              } else {
                region.setRenderedMapImageRGBA(ax, az, 0);
              }
              continue;
            } else {
              final BlockColor blockColor =
                  region.dimension.getManager().getBlockColor(data.getBlockIndex(index));
              Color4I col;
              final int by =
                  getHeight(
                      mapMode,
                      waterHeightFactor,
                      data.waterLightAndBiome[index],
                      data.height[index]);
              final boolean hasWater = ((data.waterLightAndBiome[index] >> 15) & 1) != 0;
              blockPos.set(region.pos.x() * 512 + ax, by, region.pos.z() * 512 + az);

              if (mapMode == MapMode.TOPOGRAPHY) {
                col = ColorUtils.getTopographyPalette()[by + (hasWater ? 256 : 0)];
              } else if (mapMode == MapMode.BLOCKS) {
                col = Color4I.rgb(data.getBlockIndex(index));
              } else if (mapMode == MapMode.LIGHT_SOURCES) {
                col =
                    ColorUtils.getLightMapPalette()[15][
                        (data.waterLightAndBiome[index] >> 11) & 15];
              } else if ((claimBarUp && z == 0)
                  || (claimBarDown && z == 15)
                  || (claimBarLeft && x == 0)
                  || (claimBarRight && x == 15)) {
                region.setRenderedMapImageRGBA(ax, az, fullClaimColor);
                continue;
              } else {
                if (blockColor instanceof CustomBlockColor cbc) {
                  col = cbc.getColor();
                } else if (blockColor == BlockColors.FOLIAGE) {
                  if (foliage == null) {
                    foliage = initFoliage(blend, data);
                  }
                  col =
                      getColor(blend, foliage, ax, az)
                          .withAlpha(255)
                          .withTint(Color4I.BLACK.withAlpha(foliageDarkness));
                } else if (blockColor == BlockColors.GRASS) {
                  if (grass == null) {
                    grass = initGrass(blend, data);
                  }

                  col =
                      getColor(blend, grass, ax, az)
                          .withAlpha(255)
                          .withTint(Color4I.BLACK.withAlpha(grassDarkness));
                } else {
                  col =
                      compacttunnels$safeBlockColor(
                          blockColor, world, blockPos, data.getBlockIndex(index));
                }

                if (mapMode == MapMode.NIGHT) {
                  col =
                      col.withTint(
                          ColorUtils.getLightMapPalette()[
                              (data.waterLightAndBiome[index] >> 11) & 15][15]
                              .withAlpha(230));
                }

                if (hasWater) {
                  if (water == null) {
                    water = initWater(blend, data);
                  }

                  col = col.withTint(getColor(blend, water, ax, az).withAlpha(waterVisibility));
                }

                if (reducedColorPalette) {
                  col = ColorUtils.reduce(col);
                }
              }

              if (saturation < 1F) {
                Color.RGBtoHSB(col.redi(), col.greeni(), col.bluei(), hsb);
                hsb[1] *= saturation;
                col = Color4I.hsb(hsb[0], hsb[1], hsb[2]);
              }

              float addedBrightness = 0F;

              if (shadows > 0F) {
                final int bn =
                    getHeight(
                        mapMode,
                        waterHeightFactor,
                        az == 0
                            ? waterLightAndBiomeN[ax]
                            : data.waterLightAndBiome[ax + (az - 1) * 512],
                        az == 0 ? heightN[ax] : data.height[ax + (az - 1) * 512]);
                final int bw =
                    getHeight(
                        mapMode,
                        waterHeightFactor,
                        ax == 0
                            ? waterLightAndBiomeW[az]
                            : data.waterLightAndBiome[ax - 1 + az * 512],
                        ax == 0 ? heightW[az] : data.height[ax - 1 + az * 512]);

                if (by > bn || by > bw) {
                  addedBrightness += shadows * (hasWater ? 0.6F : 1F);
                }

                if (by < bn || by < bw) {
                  addedBrightness -= shadows * (hasWater ? 0.6F : 1F);
                }
              }

              if (noise > 0F) {
                addedBrightness += random.nextFloat() * noise - noise / 2F;
              }

              if (addedBrightness != 0F) {
                col = ColorUtils.addBrightness(col, addedBrightness);
              }

              if (chunkGrid && pixelOverlay == null && (x == 0 || z == 0)) {
                col = col.withTint(MapRegion.GRID_COLOR);
              }

              if (pixelOverlay != null) {
                if (pixelOverlay.forceLoaded()) {
                  col = col.withTint(tint2 ? strongLoadedTint2 : strongLoadedTint);
                } else if (loadedView == 0) {
                  col = col.withTint(pixelOverlay.claimColor());
                }
              }

              if (loadedView == 0 && !claimColor.isEmpty()) {
                col = col.withTint(claimColor);
              }

              if (loadedView == LoadedChunkViewPacket.LOADED) {
                col = col.withTint(tint2 ? weakLoadedTint2 : weakLoadedTint);
              } else if (loadedView == LoadedChunkViewPacket.FORCE_LOADED) {
                col = col.withTint(tint2 ? strongLoadedTint2 : strongLoadedTint);
              }

              region.setRenderedMapImageRGBA(
                  ax, az, ColorUtils.convertToNative(0xFF000000 | col.rgb()));
            }
          }
        }
      }
    }

    region.afterImageRenderTask();
  }

  private static Color4I compacttunnels$safeBlockColor(
      BlockColor blockColor, Level world, BlockPos pos, int fallbackRgb) {
    if (blockColor != null && world != null) {
      try {
        final Color4I col = blockColor.getBlockColor(world, pos);
        if (col != null) {
          return col.withAlpha(255);
        }
      } catch (Exception ignored) {
        // Broken or hostile color provider: fall back to the stored block color.
      }
    }
    return Color4I.rgb(fallbackRgb).withAlpha(255);
  }

  private boolean compacttunnels$hasActiveGroupDisplay(
      MapChunk chunk,
      MapMode mapMode,
      Team ownTeam,
      boolean ownClaimedChunksOnMap,
      boolean claimedChunksOnMap) {
    if (chunk == null
        || chunk.getClaimedDate().isEmpty()
        || (mapMode != MapMode.NONE && mapMode != MapMode.NIGHT)) {
      return false;
    }
    final XZ actual = chunk.getActualPos();
    final ResourceLocation groupId =
        ClientRoomGroups.groupIdFor(region.dimension, new ChunkPos(actual.x(), actual.z()));
    if (groupId == null || !ClientRoomGroups.hasDisplay(region.dimension, groupId)) {
      return false;
    }
    if (alwaysRenderChunksOnMap) {
      return true;
    }
    final boolean isOwn =
        chunk.getTeam().isPresent()
            && ownTeam.getTeamId().equals(chunk.getTeam().get().getTeamId());
    return isOwn ? ownClaimedChunksOnMap : claimedChunksOnMap;
  }

  private List<RegionGroupOverlay> compacttunnels$buildGroupOverlays(
      MapMode mapMode, Team ownTeam, boolean ownClaimedChunksOnMap, boolean claimedChunksOnMap) {
    if (mapMode != MapMode.NONE && mapMode != MapMode.NIGHT) {
      return List.of();
    }
    final int regionMinX = region.pos.x() * 512;
    final int regionMinZ = region.pos.z() * 512;
    final int regionMaxX = regionMinX + 512;
    final int regionMaxZ = regionMinZ + 512;
    final List<RegionGroupOverlay> overlays = new ArrayList<>();
    for (ClientRoomGroups.VisibleGroup visible : ClientRoomGroups.visibleGroups(region.dimension)) {
      final RoomGroupDisplay display = visible.display();
      if (display == null || visible.team() == null) {
        continue;
      }
      final boolean isOwn =
          ownTeam != null && ownTeam.getTeamId().equals(visible.team().getTeamId());
      if (!(alwaysRenderChunksOnMap || (isOwn ? ownClaimedChunksOnMap : claimedChunksOnMap))) {
        continue;
      }
      final int minX = Math.max(display.minBlockX(), regionMinX);
      final int minZ = Math.max(display.minBlockZ(), regionMinZ);
      final int maxX = Math.min(display.maxBlockX(), regionMaxX);
      final int maxZ = Math.min(display.maxBlockZ(), regionMaxZ);
      if (minX >= maxX || minZ >= maxZ) {
        continue;
      }
      final Color4I claimColor = visible.team().getProperty(TeamProperties.COLOR).withAlpha(100);
      final int fullClaimColor = ColorUtils.convertToNative(0xFF000000 | claimColor.rgb());
      overlays.add(
          new RegionGroupOverlay(
              minX - regionMinX,
              minZ - regionMinZ,
              maxX - regionMinX,
              maxZ - regionMinZ,
              display.minBlockX() >= regionMinX,
              display.minBlockZ() >= regionMinZ,
              display.maxBlockX() <= regionMaxX,
              display.maxBlockZ() <= regionMaxZ,
              claimColor,
              fullClaimColor,
              visible.forceLoaded()));
    }
    return overlays;
  }

  private record RegionGroupOverlay(
      int minX,
      int minZ,
      int maxX,
      int maxZ,
      boolean borderMinX,
      boolean borderMinZ,
      boolean borderMaxX,
      boolean borderMaxZ,
      Color4I claimColor,
      int fullClaimColor,
      boolean forceLoaded) {
    boolean isBorder(int ax, int az) {
      return (borderMinX && ax == minX)
          || (borderMaxX && ax == maxX - 1)
          || (borderMinZ && az == minZ)
          || (borderMaxZ && az == maxZ - 1);
    }
  }
}
