minecheck.runScript("aeHelpers.lua")

local IRON = "minecraft:iron_ingot"

local function idAt(pos, dimension)
  local data = AE.blockData(pos, dimension)
  return data and data.id or nil
end

local function freeSide(pos, excluded, dimension)
  for _, side in ipairs({ "north", "east", "south", "west", "up", "down" }) do
    if not excluded[side] then
      local candidate = AE.offset(pos, side)
      local id = idAt(candidate, dimension)
      if id == "minecraft:air" or id == "air" then
        return side, candidate
      end
    end
  end
  return nil, nil
end

local function genericStorage(pos, itemId, dimension)
  local data = AE.blockData(pos, dimension or AE.OVERWORLD)
  return AE.genericCount(data, "storage", itemId)
end

local function waitGenericStorage(pos, itemId, expected, dimension, attempts)
  local found = genericStorage(pos, itemId, dimension)
  for _ = 1, attempts or 10 do
    if found == expected then
      return found
    end
    AE.tick(20)
    found = genericStorage(pos, itemId, dimension)
  end
  return found
end

local function chestCount(pos, itemId, dimension)
  local data = AE.blockData(pos, dimension or AE.OVERWORLD)
  return AE.itemsCount(data, "Items", itemId)
end

local function waitChestCount(pos, itemId, expected, dimension, attempts)
  local found = chestCount(pos, itemId, dimension)
  for _ = 1, attempts or 10 do
    if found == expected then
      return found
    end
    AE.tick(20)
    found = chestCount(pos, itemId, dimension)
  end
  return found
end

local function setupCapabilityTunnel()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local roomDimension = IDEAL.dimension()
  local tunnel = IDEAL.placeTunnel()
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the capability tunnel did not claim north"
  )
  local inward = IDEAL.inward(tunnel)
  local inside = {
    x = tunnel.x + inward.x,
    y = tunnel.y,
    z = tunnel.z + inward.z,
  }
  local towardTunnel = AE.directionBetween(inside, tunnel)
  local outsideBlock = { x = machine.x, y = machine.y, z = machine.z - 1 }
  return {
    machine = machine,
    tunnel = tunnel,
    inward = inward,
    roomDimension = roomDimension,
    inside = inside,
    towardTunnel = towardTunnel,
    outsideBlock = outsideBlock,
  }
end

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setChestItems(ctx.outsideBlock, IRON, 2, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside chest did not appear"
  )

  local interfaceSide, roomInterface = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(interfaceSide ~= nil, "no free side beside the room cable for the interface")
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true, [interfaceSide] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no second free side beside the room cable for the cell")
  AE.setBlock(roomInterface, "ae2:interface", ctx.roomDimension)
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setBlock(
    ctx.inside,
    AE.cable({ [ctx.towardTunnel] = "ae2:storage_bus" }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.inside, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable with the storage bus did not appear"
  )
  AE.setInterface(roomInterface, IRON, 1, nil, ctx.roomDimension)
  AE.tick(10)

  local stored = waitGenericStorage(roomInterface, IRON, 1, ctx.roomDimension, 12)
  assert(
    stored == 1,
    "the storage bus did not see the far chest through the capability tunnel, stored "
      .. stored
  )
  local left = waitChestCount(ctx.outsideBlock, IRON, 1, AE.OVERWORLD, 4)
  assert(left == 1, "the far chest did not lose an ingot, left " .. left)
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD)
  AE.setInterface(ctx.outsideBlock, IRON, 1, 1, AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD, 20),
    "the far interface did not appear"
  )

  local interfaceSide, roomInterface = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(interfaceSide ~= nil, "no free side beside the room cable for the interface")
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true, [interfaceSide] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no second free side beside the room cable for the cell")
  AE.setBlock(roomInterface, "ae2:interface", ctx.roomDimension)
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setBlock(
    ctx.inside,
    AE.cable({ [ctx.towardTunnel] = "ae2:storage_bus" }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.inside, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable with the storage bus did not appear"
  )
  AE.setInterface(roomInterface, IRON, 1, nil, ctx.roomDimension)
  AE.tick(10)

  local stored = waitGenericStorage(roomInterface, IRON, 1, ctx.roomDimension, 12)
  assert(
    stored == 1,
    "the storage bus did not reach the far interface ME_STORAGE, stored " .. stored
  )
  local farLeft = waitGenericStorage(ctx.outsideBlock, IRON, 0, AE.OVERWORLD, 4)
  assert(farLeft == 0, "the far interface storage was not drained, left " .. farLeft)
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.outsideBlock, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside chest did not appear"
  )
  AE.setBlock(ctx.inside, "ae2:pattern_provider", ctx.roomDimension)
  assert(
    AE.waitForBlock(ctx.inside, "ae2:pattern_provider", ctx.roomDimension, 20),
    "the room pattern provider did not appear"
  )
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no free side beside the pattern provider for the cell")
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setPatternSend(ctx.inside, IRON, 1, ctx.towardTunnel, ctx.roomDimension)
  AE.tick(10)

  local found = waitChestCount(ctx.outsideBlock, IRON, 1, AE.OVERWORLD, 12)
  assert(
    found == 1,
    "the pattern provider did not push into the far chest through the capability tunnel, found "
      .. found
  )
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD)
  AE.setInterface(ctx.outsideBlock, IRON, 1, nil, AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD, 20),
    "the far interface did not appear"
  )
  AE.setBlock(ctx.inside, "ae2:pattern_provider", ctx.roomDimension)
  assert(
    AE.waitForBlock(ctx.inside, "ae2:pattern_provider", ctx.roomDimension, 20),
    "the room pattern provider did not appear"
  )
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no free side beside the pattern provider for the cell")
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setPatternSend(ctx.inside, IRON, 1, ctx.towardTunnel, ctx.roomDimension)
  AE.tick(10)

  local stored = waitGenericStorage(ctx.outsideBlock, IRON, 1, AE.OVERWORLD, 12)
  assert(
    stored == 1,
    "the pattern provider did not push into the far interface ME_STORAGE, stored " .. stored
  )
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.inside, "ae2:interface", ctx.roomDimension)
  AE.setInterface(ctx.inside, IRON, 1, nil, ctx.roomDimension)
  assert(
    AE.waitForBlock(ctx.inside, "ae2:interface", ctx.roomDimension, 20),
    "the room interface did not appear"
  )

  AE.setBlock(ctx.outsideBlock, "ae2:pattern_provider", AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "ae2:pattern_provider", AE.OVERWORLD, 20),
    "the outside pattern provider did not appear"
  )
  local cell = AE.offset(ctx.outsideBlock, "east")
  AE.setBlock(cell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setPatternSend(ctx.outsideBlock, IRON, 1, "south", AE.OVERWORLD)
  AE.tick(10)

  local stored = waitGenericStorage(ctx.inside, IRON, 1, ctx.roomDimension, 12)
  assert(
    stored == 1,
    "the machine face pattern provider did not reach the room interface ME_STORAGE, stored "
      .. stored
  )
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD)
  AE.setInterface(ctx.outsideBlock, IRON, 1, nil, AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "ae2:interface", AE.OVERWORLD, 20),
    "the far interface did not appear"
  )

  AE.setHopperItems(
    ctx.inside,
    ctx.towardTunnel,
    IRON,
    1,
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.inside, "minecraft:hopper", ctx.roomDimension, 20),
    "the room hopper did not appear"
  )
  AE.tick(10)

  local stored = waitGenericStorage(ctx.outsideBlock, IRON, 1, AE.OVERWORLD, 12)
  assert(
    stored == 1,
    "the hopper did not reach the far interface generic inventory, stored " .. stored
  )
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  AE.setBlock(ctx.outsideBlock, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideBlock, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside chest did not appear"
  )

  local inputSide, hopper = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(inputSide ~= nil, "no free side beside the room cable for the item P2P input")
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true, [inputSide] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no second free side beside the room cable for the cell")
  AE.setHopperItems(hopper, AE.OPPOSITE[inputSide], IRON, 1, ctx.roomDimension)
  assert(
    AE.waitForBlock(hopper, "minecraft:hopper", ctx.roomDimension, 20),
    "the input hopper did not appear"
  )
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setBlock(
    ctx.inside,
    AE.cable({
      [ctx.towardTunnel] = AE.p2pPart("ae2:item_p2p_tunnel", 3, true),
      [inputSide] = AE.p2pPart("ae2:item_p2p_tunnel", 3, false),
    }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.inside, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable with the item P2P parts did not appear"
  )
  AE.tick(10)

  local found = waitChestCount(ctx.outsideBlock, IRON, 1, AE.OVERWORLD, 12)
  assert(
    found == 1,
    "the item P2P output face did not insert into the far chest through the capability tunnel, found "
      .. found
  )
  assert(
    chestCount(hopper, IRON, ctx.roomDimension) == 0,
    "the item P2P input hopper still held the ingot"
  )
end)

IDEAL.unitTest(function()
  local ctx = setupCapabilityTunnel()
  local outsideChest = AE.offset(ctx.outsideBlock, "north")
  AE.setChestItems(outsideChest, IRON, 1, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(outsideChest, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside negative-test chest did not appear"
  )

  local interfaceSide, roomInterface = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true },
    ctx.roomDimension
  )
  assert(interfaceSide ~= nil, "no free side beside the room cable for the interface")
  local cellSide, roomCell = freeSide(
    ctx.inside,
    { [ctx.towardTunnel] = true, [interfaceSide] = true },
    ctx.roomDimension
  )
  assert(cellSide ~= nil, "no second free side beside the room cable for the cell")
  AE.setBlock(roomInterface, "ae2:interface", ctx.roomDimension)
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setBlock(ctx.inside, AE.cable(), ctx.roomDimension)
  AE.setInterface(roomInterface, IRON, 1, nil, ctx.roomDimension)

  local outsideCell = AE.offset(ctx.outsideBlock, "east")
  AE.setBlock(outsideCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(
    ctx.outsideBlock,
    AE.cable({ north = "ae2:storage_bus" }),
    AE.OVERWORLD
  )
  AE.tick(10)
  assert(
    ctx.towardTunnel ~= nil,
    "could not determine the tunnel direction"
  )
  assert(
    AE.waitForBlock(ctx.outsideBlock, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside cable did not appear"
  )
  AE.tick(80)

  assert(
    genericStorage(roomInterface, IRON, ctx.roomDimension) == 0,
    "the room interface pulled iron across the capability tunnel, so cables connected to it as a grid host"
  )
  assert(
    chestCount(outsideChest, IRON, AE.OVERWORLD) == 1,
    "the outside chest lost iron across the capability tunnel"
  )
end)
