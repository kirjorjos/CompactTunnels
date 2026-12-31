minecheck.runScript("aeHelpers.lua")

local IRON = "minecraft:iron_ingot"


local function roomChestCount(chest, roomDimension)
  local data = AE.blockData(chest, roomDimension)
  return AE.itemsCount(data, "Items", IRON)
end

local function interfaceStorage(pos)
  local data = AE.blockData(pos, AE.OVERWORLD)
  return AE.genericCount(data, "storage", IRON)
end

local function waitStorage(pos, expected, attempts)
  local found = interfaceStorage(pos)
  for _ = 1, attempts or 6 do
    if found == expected then
      return found
    end
    AE.tick(20)
    found = interfaceStorage(pos)
  end
  return found
end

local function setupBridge(firstIron)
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
  local roomChest = { x = roomCable.x, y = roomCable.y + 1, z = roomCable.z }
  AE.setChestItems(roomChest, IRON, firstIron or 1, "minecraft:chest", roomDimension)
  assert(
    AE.waitForBlock(roomChest, "minecraft:chest", roomDimension, 20),
    "the room chest did not appear"
  )
  AE.setBlock(
    roomCable,
    AE.cable({ up = "ae2:storage_bus" }),
    roomDimension
  )
  assert(
    AE.waitForBlock(roomCable, "ae2:cable_bus", roomDimension, 20),
    "the room cable did not appear"
  )

  local outsideCable = { x = machine.x, y = machine.y, z = machine.z - 1 }
  local outsideInterface = { x = outsideCable.x, y = outsideCable.y, z = outsideCable.z - 1 }
  local outsideCell = { x = outsideCable.x - 1, y = outsideCable.y, z = outsideCable.z }
  AE.setBlock(outsideInterface, "ae2:interface", AE.OVERWORLD)
  AE.setBlock(outsideCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(outsideCable, AE.cable(), AE.OVERWORLD)
  assert(
    AE.waitForBlock(outsideCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the outside cable did not appear"
  )
  AE.setInterface(outsideInterface, IRON, 1, nil, AE.OVERWORLD)
  AE.tick(10)

  return {
    machine = machine,
    tunnel = tunnel,
    roomDimension = roomDimension,
    roomCable = roomCable,
    roomChest = roomChest,
    outsideCable = outsideCable,
    outsideInterface = outsideInterface,
    outsideCell = outsideCell,
  }
end

IDEAL.unitTest(function()
  local bridge = setupBridge(2)
  local stored = waitStorage(bridge.outsideInterface, 1, 8)
  assert(
    stored == 1,
    "the room storage bus did not feed the outside interface through the AE tunnel, stored "
      .. stored
  )
  local chestLeft = roomChestCount(bridge.roomChest, bridge.roomDimension)
  assert(
    chestLeft == 1,
    "the room storage bus did not extract from the chest, left " .. chestLeft
  )

  AE.setBlock(bridge.tunnel, "minecraft:air", bridge.roomDimension)
  AE.tick(10)
  assert(
    IDEAL.wallIds[IDEAL.blockId(bridge.tunnel) or ""] == true,
    "the wall was not restored after breaking the AE tunnel, found "
      .. tostring(IDEAL.blockId(bridge.tunnel))
  )
  AE.setInterface(bridge.outsideInterface, IRON, 2, nil, AE.OVERWORLD)
  AE.tick(60)
  assert(
    interfaceStorage(bridge.outsideInterface) == 1,
    "the outside interface kept pulling after the AE tunnel was broken"
  )
  assert(
    roomChestCount(bridge.roomChest, bridge.roomDimension) == 1,
    "the broken bridge still moved items out of the room chest"
  )

  AE.setBlock(bridge.roomCable, "minecraft:air", bridge.roomDimension)
  AE.setBlock(bridge.roomChest, "minecraft:air", bridge.roomDimension)
  AE.tick(5)
  IDEAL.placeTunnelAt(bridge.tunnel, "9", "compacttunnels:ae_tunnel")
  AE.tick(10)
  AE.setChestItems(bridge.roomChest, IRON, 1, "minecraft:chest", bridge.roomDimension)
  assert(
    AE.waitForBlock(bridge.roomChest, "minecraft:chest", bridge.roomDimension, 20),
    "the room chest did not return after rebuilding the tunnel"
  )
  AE.setBlock(
    bridge.roomCable,
    AE.cable({ up = "ae2:storage_bus" }),
    bridge.roomDimension
  )
  assert(
    AE.waitForBlock(bridge.roomCable, "ae2:cable_bus", bridge.roomDimension, 20),
    "the room cable did not return after rebuilding the tunnel"
  )
  AE.tick(20)
  stored = waitStorage(bridge.outsideInterface, 2, 8)
  assert(
    stored == 2,
    "the rebuilt AE tunnel did not reconnect the bridge, stored " .. stored
  )
  assert(
    roomChestCount(bridge.roomChest, bridge.roomDimension) == 0,
    "the rebuilt bridge did not move the queued ingot"
  )

  AE.setBlock(bridge.roomCable, "minecraft:air", bridge.roomDimension)
  AE.setBlock(bridge.roomChest, "minecraft:air", bridge.roomDimension)
  AE.tick(5)
  assert(
    IDEAL.aim(
      bridge.tunnel.x + 0.5,
      bridge.tunnel.y + 0.5,
      bridge.tunnel.z + 0.5
    ),
    "could not aim at the AE tunnel to cycle its side"
  )
  local cycled = minecheck.client.pressCombination({ "left.control" }, function()
    minecheck.client.scroll(1, 0)
    return true
  end)
  assert(cycled.pressed, "could not hold control for the AE tunnel side cycle")
  minecheck.wait(2)
  assert(
    IDEAL.matchesBlock(bridge.tunnel, "compacttunnels:ae_tunnel[side=east]"),
    "the AE tunnel did not cycle to east"
  )

  local machine = bridge.machine
  local eastCable = { x = machine.x + 1, y = machine.y, z = machine.z }
  local eastInterface = { x = machine.x + 1, y = machine.y, z = machine.z + 1 }
  local eastCell = { x = machine.x + 2, y = machine.y, z = machine.z }
  AE.setBlock(eastInterface, "ae2:interface", AE.OVERWORLD)
  AE.setBlock(eastCell, "ae2:creative_energy_cell", AE.OVERWORLD)
  AE.setBlock(eastCable, AE.cable(), AE.OVERWORLD)
  assert(
    AE.waitForBlock(eastCable, "ae2:cable_bus", AE.OVERWORLD, 20),
    "the east outside cable did not appear"
  )
  AE.setInterface(eastInterface, IRON, 1, nil, AE.OVERWORLD)

  AE.setChestItems(bridge.roomChest, IRON, 1, "minecraft:chest", bridge.roomDimension)
  assert(
    AE.waitForBlock(bridge.roomChest, "minecraft:chest", bridge.roomDimension, 20),
    "the room chest did not return"
  )
  AE.setBlock(
    bridge.roomCable,
    AE.cable({ up = "ae2:storage_bus" }),
    bridge.roomDimension
  )
  assert(
    AE.waitForBlock(bridge.roomCable, "ae2:cable_bus", bridge.roomDimension, 20),
    "the room cable did not return"
  )
  AE.setInterface(bridge.outsideInterface, IRON, 3, nil, AE.OVERWORLD)
  AE.tick(10)

  stored = waitStorage(eastInterface, 1, 8)
  assert(
    stored == 1,
    "the new east face did not reconnect the bridge, stored " .. stored
  )
  AE.tick(40)
  assert(
    interfaceStorage(bridge.outsideInterface) == 2,
    "the old north face still pulled items after the side cycle"
  )
  assert(
    roomChestCount(bridge.roomChest, bridge.roomDimension) == 0,
    "the cycled bridge did not move the queued ingot to the east face"
  )
end)

IDEAL.unitTest(function()
  local bridge = setupBridge(2)
  local stored = waitStorage(bridge.outsideInterface, 1, 8)
  assert(stored == 1, "initial bridge transfer failed, stored " .. stored)

  IDEAL.leaveRoom()
  IDEAL.unforceload()
  IDEAL.cmd("execute in minecraft:overworld run tp @s 5000 100 5000")
  AE.tick(60)
  minecheck.wait(2)
  IDEAL.toStage()
  minecheck.wait(2)
  assert(
    AE.waitForBlock(
      { x = bridge.machine.x, y = bridge.machine.y, z = bridge.machine.z },
      "compactmachines:machine",
      AE.OVERWORLD,
      30
    ),
    "the bound machine did not load again after returning"
  )
  IDEAL.enterRoom()
  AE.tick(10)

  assert(
    roomChestCount(bridge.roomChest, bridge.roomDimension) == 1,
    "the room chest did not persist across unloaded chunks"
  )
  AE.setInterface(bridge.outsideInterface, IRON, 2, nil, AE.OVERWORLD)
  stored = waitStorage(bridge.outsideInterface, 2, 10)
  assert(
    stored == 2,
    "the AE tunnel did not reconnect after unloading both sides, stored " .. stored
  )
  assert(
    roomChestCount(bridge.roomChest, bridge.roomDimension) == 0,
    "the reloaded bridge did not move the second ingot"
  )
end)
