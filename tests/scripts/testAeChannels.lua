minecheck.runScript("aeHelpers.lua")

local IRON = "minecraft:iron_ingot"
local SMART_CABLE = "ae2:fluix_smart_cable"

local ORDER = { "north", "east", "south", "west", "up", "down" }

local function idAt(pos, dimension)
  local data = AE.blockData(pos, dimension)
  return data and data.id or nil
end

local function freeSide(pos, excluded, dimension)
  for _, side in ipairs(ORDER) do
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

local function placeOnFreeSide(pos, block, excluded, dimension)
  local side, candidate = freeSide(pos, excluded, dimension)
  assert(side ~= nil, "no free side beside " .. pos.x .. "," .. pos.y .. "," .. pos.z .. " for " .. block)
  AE.setBlock(candidate, block, dimension)
  assert(
    AE.waitForBlock(candidate, block:match("^[^%[{]+"), dimension, 20),
    block .. " did not appear beside " .. pos.x .. "," .. pos.y .. "," .. pos.z
  )
  excluded[side] = true
  return side, candidate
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
  local outsideExcluded = { south = true }
  return {
    machine = machine,
    tunnel = tunnel,
    roomDimension = roomDimension,
    roomCable = roomCable,
    towardTunnel = towardTunnel,
    outsideCable = outsideCable,
    outsideExcluded = outsideExcluded,
  }
end

local function placeSmartCable(pos, dimension, parts)
  AE.setBlock(
    pos,
    AE.cable(parts or {}, { cableId = SMART_CABLE }),
    dimension
  )
  assert(
    AE.waitForBlock(pos, "ae2:cable_bus", dimension, 20),
    "the smart cable did not appear"
  )
end

local function placeInterfacesAround(pos, count, excluded, dimension)
  for _ = 1, count do
    placeOnFreeSide(pos, "ae2:interface", excluded, dimension)
  end
end

IDEAL.unitTest(function()
  local ctx = setupTunnel()
  local roomExcluded = { [ctx.towardTunnel] = true }
  placeSmartCable(ctx.roomCable, ctx.roomDimension)
  placeSmartCable(ctx.outsideCable, AE.OVERWORLD)

  placeOnFreeSide(ctx.roomCable, "ae2:creative_energy_cell", roomExcluded, ctx.roomDimension)
  placeInterfacesAround(ctx.roomCable, 2, roomExcluded, ctx.roomDimension)
  placeInterfacesAround(ctx.outsideCable, 2, ctx.outsideExcluded, AE.OVERWORLD)
  AE.tick(40)

  local roomUsed = AE.probe(ctx.roomCable, ctx.roomDimension, "used")
  local outsideUsed = AE.probe(ctx.outsideCable, AE.OVERWORLD, "used")
  assert(roomUsed > 0, "the room smart cable reported no channels, used " .. roomUsed)
  assert(outsideUsed > 0, "the outside smart cable reported no channels, used " .. outsideUsed)
  assert(
    AE.probe(ctx.roomCable, ctx.roomDimension, "max") == 8,
    "the room smart cable did not report its 8-channel capacity"
  )
  assert(
    AE.probe(ctx.outsideCable, AE.OVERWORLD, "max") == 8,
    "the outside smart cable did not report its 8-channel capacity"
  )
  assert(
    AE.probe(ctx.tunnel, ctx.roomDimension, "max") == 32,
    "the AE tunnel did not report its dense 32-channel capacity"
  )
end)

IDEAL.unitTest(function()
  local ctx = setupTunnel()
  local roomExcluded = { [ctx.towardTunnel] = true }
  placeSmartCable(ctx.roomCable, ctx.roomDimension)
  placeSmartCable(ctx.outsideCable, AE.OVERWORLD)

  placeOnFreeSide(ctx.roomCable, "ae2:controller", roomExcluded, ctx.roomDimension)
  placeOnFreeSide(ctx.roomCable, "ae2:creative_energy_cell", roomExcluded, ctx.roomDimension)
  placeInterfacesAround(ctx.outsideCable, 3, ctx.outsideExcluded, AE.OVERWORLD)
  AE.tick(60)

  local roomUsed = AE.probe(ctx.roomCable, ctx.roomDimension, "used")
  local outsideUsed = AE.probe(ctx.outsideCable, AE.OVERWORLD, "used")
  assert(
    roomUsed == 3,
    "the room smart cable did not carry 3 channels from the room controller, used " .. roomUsed
  )
  assert(
    outsideUsed == 3,
    "the outside smart cable did not carry 3 channels from the room controller, used " .. outsideUsed
  )
end)

IDEAL.unitTest(function()
  local ctx = setupTunnel()
  local roomExcluded = { [ctx.towardTunnel] = true }
  placeSmartCable(ctx.roomCable, ctx.roomDimension)
  placeSmartCable(ctx.outsideCable, AE.OVERWORLD)

  placeOnFreeSide(ctx.outsideCable, "ae2:controller", ctx.outsideExcluded, AE.OVERWORLD)
  placeOnFreeSide(ctx.outsideCable, "ae2:creative_energy_cell", ctx.outsideExcluded, AE.OVERWORLD)
  placeInterfacesAround(ctx.roomCable, 3, roomExcluded, ctx.roomDimension)
  AE.tick(60)

  local roomUsed = AE.probe(ctx.roomCable, ctx.roomDimension, "used")
  local outsideUsed = AE.probe(ctx.outsideCable, AE.OVERWORLD, "used")
  assert(
    roomUsed == 3,
    "the room smart cable did not carry 3 channels from the outside controller, used " .. roomUsed
  )
  assert(
    outsideUsed == 3,
    "the outside smart cable did not carry 3 channels from the outside controller, used " .. outsideUsed
  )
end)

local function genericStorage(pos, itemId, dimension)
  local data = AE.blockData(pos, dimension)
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
  local data = AE.blockData(pos, dimension)
  return AE.itemsCount(data, "Items", itemId)
end

IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  local stageY = IDEAL.stageY or IDEAL.surface()
  local energyCube = { x = machine.x - 2, y = stageY, z = machine.z - 1 }
  IDEAL.give(
    3,
    'mekanism:basic_energy_cube[mekanism:energy={energy_containers:[1000000]},mekanism:side_config={config:{energy:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("4", energyCube)
  assert(
    AE.waitForBlock(energyCube, "mekanism:basic_energy_cube", AE.OVERWORLD, 20),
    "the FE energy cube did not appear outside"
  )
  IDEAL.give(8, "compacttunnels:ae_tunnel")
  IDEAL.enterRoom()
  local ctx = {
    machine = machine,
    roomDimension = IDEAL.dimension(),
  }
  ctx.tunnel = IDEAL.placeTunnel("9", "compacttunnels:ae_tunnel")
  assert(
    IDEAL.matchesBlock(ctx.tunnel, "compacttunnels:ae_tunnel[side=north]"),
    "the AE tunnel for the energy acceptor test did not claim north"
  )
  local inward = IDEAL.inward(ctx.tunnel)
  ctx.roomCable = {
    x = ctx.tunnel.x + inward.x,
    y = ctx.tunnel.y,
    z = ctx.tunnel.z + inward.z,
  }
  ctx.towardTunnel = AE.directionBetween(ctx.roomCable, ctx.tunnel)
  ctx.outsideCable = { x = machine.x, y = machine.y, z = machine.z - 1 }

  local roomExcluded = { [ctx.towardTunnel] = true, up = true }
  local roomInterfaceSide, roomInterface = freeSide(ctx.roomCable, roomExcluded, ctx.roomDimension)
  assert(roomInterfaceSide ~= nil, "no free side beside the room cable for the interface")

  local roomChest = AE.offset(ctx.roomCable, "up")
  AE.setChestItems(roomChest, IRON, 1, "minecraft:chest", ctx.roomDimension)
  assert(
    AE.waitForBlock(roomChest, "minecraft:chest", ctx.roomDimension, 20),
    "the room chest did not appear"
  )
  AE.setBlock(roomInterface, "ae2:interface", ctx.roomDimension)
  assert(
    AE.waitForBlock(roomInterface, "ae2:interface", ctx.roomDimension, 20),
    "the room interface did not appear"
  )
  AE.setBlock(
    ctx.roomCable,
    AE.cable({ up = "ae2:storage_bus" }),
    ctx.roomDimension
  )
  assert(
    AE.waitForBlock(ctx.roomCable, "ae2:cable_bus", ctx.roomDimension, 20),
    "the room cable did not appear"
  )
  AE.setInterface(roomInterface, IRON, 1, nil, ctx.roomDimension)

  local energyAcceptor = AE.offset(ctx.outsideCable, "west")
  AE.setBlock(energyAcceptor, "ae2:energy_acceptor", AE.OVERWORLD)
  placeSmartCable(ctx.outsideCable, AE.OVERWORLD)
  AE.tick(60)

  local stored = waitGenericStorage(roomInterface, IRON, 1, ctx.roomDimension, 12)
  assert(
    stored == 1,
    "the energy acceptor did not power the room network across the tunnel, stored " .. stored
  )
  assert(
    chestCount(roomChest, IRON, ctx.roomDimension) == 0,
    "the room chest still held the ingot after the energy acceptor test"
  )
  assert(
    AE.probe(ctx.roomCable, ctx.roomDimension, "powered") == 1,
    "the room network did not report powered from the outside energy acceptor"
  )
end)
