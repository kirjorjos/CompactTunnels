package dev.compactmods.compacttunnels.modules.compactmachines;

public record RoomGroupDisplay(int originX, int originZ, int width, int depth) {
  public RoomGroupDisplay {
    if (width <= 0 || depth <= 0) {
      throw new IllegalArgumentException("Chunk group display width and depth must be positive");
    }
  }

  public static RoomGroupDisplay centered(int originX, int originZ, int size) {
    return new RoomGroupDisplay(originX, originZ, size, size);
  }

  public int minBlockX() {
    return originX - width / 2;
  }

  public int minBlockZ() {
    return originZ - depth / 2;
  }

  public int maxBlockX() {
    return minBlockX() + width;
  }

  public int maxBlockZ() {
    return minBlockZ() + depth;
  }
}
