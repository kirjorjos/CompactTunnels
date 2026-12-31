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

local function waitStorage(pos, itemId, expected, dimension, attempts)
  local found = genericStorage(pos, itemId, dimension)
  for _ = 1, attempts or 8 do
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

local function waitChest(pos, itemId, expected, dimension, attempts)
  local found = chestCount(pos, itemId, dimension)
  for _ = 1, attempts or 8 do
    if found == expected then
      return found
    end
    AE.tick(20)
    found = chestCount(pos, itemId, dimension)
  end
  return found
end

local function setupTunnel()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.give(8, "compacttunnels:ae_tunnel")
  IDEAL.enterRoom()
  local roomDimension = IDEAL.dimension()
  local tunnel = IDEAL.placeTunnel("9", "compacttunnels:ae_tunnel")
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:ae_tunnel[side=north]"),
    "the first AE tunnel did not claim north"
  )
  local inward = IDEAL.inward(tunnel)
  local roomCable = {
    x = tunnel.x + inward.x,
    y = tunnel.y,
    z = tunnel.z + inward.z,
  }
  local towardTunnel = AE.directionBetween(roomCable, tunnel)
  local outsideCable = { x = machine.x, y = machine.y, z = machine.z - 1 }
  return {
    machine = machine,
    tunnel = tunnel,
    roomDimension = roomDimension,
    roomCable = roomCable,
    towardTunnel = towardTunnel,
    outsideCable = outsideCable,
  }
end

IDEAL.unitTest(function()
  local ctx = setupTunnel()

  local cellSide, cell = freeSide(ctx.roomCable, { [ctx.towardTunnel] = true, up = true }, ctx.roomDimension)
  assert(cellSide ~= nil, "no free side beside the room cable for the main-grid power cell")
  local subCable = AE.offset(ctx.roomCable, "up")
  AE.setBlock(cell, "ae2:creative_energy_cell", ctx.roomDimension)

  local chestSide, chest = freeSide(subCable, { down = true }, ctx.roomDimension)
  assert(chestSide ~= nil, "no free side beside the subnetwork cable for the storage chest")
  AE.setChestItems(chest, IRON, 2, "minecraft:chest", ctx.roomDimension)
  assert(
    AE.waitForBlock(chest, "minecraft:chest", ctx.roomDimension, 20),
    "the room-side storage chest did not appear"
  )

  AE.setBlock(
    subCable,
    AE.cable({ [chestSide] = "ae2:storage_bus" }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(subCable, "ae2:cable_bus", ctx.roomDimension, 20),
    "the subnetwork cable did not appear"
  )

  AE.setBlock(
    ctx.roomCable,
    AE.cable({
      [ctx.towardTunnel] = AE.p2pPart("ae2:me_p2p_tunnel", 1, true),
      up = AE.p2pPart("ae2:me_p2p_tunnel", 1, false),
    }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.roomCable, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable with direct P2P faces did not appear"
  )

  local outsideInterface = AE.offset(ctx.outsideCable, "north")
  local outsideCell = AE.offset(ctx.outsideCable, "east")
  AE.setBlock(outsideInterface, "ae2:interface", AE.OVERWORLD)
  AE.setBlock(outsideCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(ctx.outsideCable, AE.cable(), AE.OVERWORLD)
  assert(
    AE.waitForBlock(ctx.outsideCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside cable did not appear"
  )
  AE.setInterface(outsideInterface, IRON, 1, nil, AE.OVERWORLD)
  AE.tick(10)

  local stored = waitStorage(outsideInterface, IRON, 1, AE.OVERWORLD, 12)
  assert(
    stored == 1,
    "the direct P2P face on the room tunnel side did not transfer AE storage, stored "
      .. stored
  )
  local left = waitChest(chest, IRON, 1, ctx.roomDimension, 4)
  assert(left == 1, "the direct P2P face did not extract from the storage chest, left " .. left)
end)

IDEAL.unitTest(function()
  local ctx = setupTunnel()

  local roomInterfaceSide, roomInterface = freeSide(ctx.roomCable, { [ctx.towardTunnel] = true }, ctx.roomDimension)
  assert(roomInterfaceSide ~= nil, "no free side beside the room cable for the room interface")
  local roomCellSide, roomCell = freeSide(
    ctx.roomCable,
    { [ctx.towardTunnel] = true, [roomInterfaceSide] = true },
    ctx.roomDimension
  )
  assert(roomCellSide ~= nil, "no second free side beside the room cable for the room power cell")
  AE.setBlock(roomInterface, "ae2:interface", ctx.roomDimension)
  AE.setBlock(roomCell, "ae2:creative_energy_cell", ctx.roomDimension)
  AE.setBlock(ctx.roomCable, AE.cable(), ctx.roomDimension)
  assert(
    AE.waitForBlock(ctx.roomCable, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable did not appear"
  )
  AE.setInterface(roomInterface, IRON, 1, nil, ctx.roomDimension)

  local subCable = AE.offset(ctx.outsideCable, "north")
  local chest = AE.offset(subCable, "north")
  AE.setChestItems(chest, IRON, 2, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(chest, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside-side storage chest did not appear"
  )
  AE.setBlock(subCable, AE.cable({ north = "ae2:storage_bus" }), AE.OVERWORLD)
  assert(
    AE.waitForBlock(subCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside subnetwork cable did not appear"
  )

  local outsideCell = AE.offset(ctx.outsideCable, "east")
  AE.setBlock(outsideCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(
    ctx.outsideCable,
    AE.cable({
      south = AE.p2pPart("ae2:me_p2p_tunnel", 1, true),
      north = AE.p2pPart("ae2:me_p2p_tunnel", 1, false),
    }),
    AE.OVERWORLD
  )
  assert(
    AE.waitForBlock(ctx.outsideCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside cable with direct P2P faces did not appear"
  )
  AE.tick(10)

  local stored = waitStorage(roomInterface, IRON, 1, ctx.roomDimension, 12)
  assert(
    stored == 1,
    "the direct P2P face on the outside machine side did not transfer AE storage, stored "
      .. stored
  )
  local left = waitChest(chest, IRON, 1, AE.OVERWORLD, 4)
  assert(left == 1, "the outside direct P2P face did not extract from its chest, left " .. left)
end)

IDEAL.unitTest(function()
  local ctx = setupTunnel()

  local inputSide, hopper = freeSide(ctx.roomCable, { [ctx.towardTunnel] = true }, ctx.roomDimension)
  assert(inputSide ~= nil, "no free side beside the room cable for the item P2P input")
  AE.setHopperItems(
    hopper,
    AE.OPPOSITE[inputSide],
    IRON,
    1,
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(hopper, "minecraft:hopper", ctx.roomDimension, 20),
    "the room-side input hopper did not appear"
  )
  AE.setBlock(
    ctx.roomCable,
    AE.cable({ [inputSide] = AE.p2pPart("ae2:item_p2p_tunnel", 2, false) }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.roomCable, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable with the item P2P input did not appear"
  )

  local chest = AE.offset(ctx.outsideCable, "north")
  AE.setBlock(chest, "minecraft:chest", AE.OVERWORLD)
  assert(
    AE.waitForBlock(chest, "minecraft:chest", AE.OVERWORLD, 20),
    "the outside chest did not appear"
  )
  local outsideCell = AE.offset(ctx.outsideCable, "east")
  AE.setBlock(outsideCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(
    ctx.outsideCable,
    AE.cable({ north = AE.p2pPart("ae2:item_p2p_tunnel", 2, true) }),
    AE.OVERWORLD
  )
  assert(
    AE.waitForBlock(ctx.outsideCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside cable with the item P2P output did not appear"
  )
  AE.tick(10)

  local found = waitChest(chest, IRON, 1, AE.OVERWORLD, 12)
  assert(
    found == 1,
    "the item P2P parts spanning the AE tunnel did not transfer the ingot, found " .. found
  )
  assert(
    chestCount(hopper, IRON, ctx.roomDimension) == 0,
    "the hopper still held the ingot after the item P2P transfer"
  )
end)
