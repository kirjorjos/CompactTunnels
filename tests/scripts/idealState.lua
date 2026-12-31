IDEAL = {}

IDEAL.half = nil
IDEAL.roomTemplate = "compactmachines:tiny"
IDEAL.wallSearchRadius = 3

local STAGE = { x = 0.5, z = 0.5 }
local MACHINE = { x = 0, z = -2 }
local YAW_NORTH = 180

local FORCELOAD = "-16 -16 16 16"

local spawnChunkRadius = 2
local roomSeed = 0

IDEAL.wallIds = {
  ["compactmachines:solid_wall"] = true,
  ["compactmachines:wall"] = true,
}

IDEAL.cmd = function(command)
  return minecheck.client.runCommand(command)
end

IDEAL.closeScreen = function()
  if minecheck.client.isScreenOpen() then
    minecheck.client.keyPress("escape")
    minecheck.waitFor(function()
      return not minecheck.client.isScreenOpen()
    end, 10)
  end
end

IDEAL.surface = function()
  return minecheck.client.groundHeight(STAGE.x, STAGE.z)
end

IDEAL.dimension = function()
  local player = minecheck.client.getPlayer()
  return player and player.dimension or nil
end

IDEAL.inRoom = function()
  local dimension = IDEAL.dimension()
  return dimension ~= nil and dimension ~= "minecraft:overworld"
end

IDEAL.blockId = function(pos)
  local block = minecheck.client.getBlock(pos)
  return block and block.id or nil
end

IDEAL.waitForBlock = function(pos, id, seconds)
  return minecheck.waitFor(function()
    return IDEAL.blockId(pos) == id
  end, seconds or 30)
end

local function chunksLoadedAround(px, pz, radius)
  for cx = math.floor((px - radius) / 16), math.floor((px + radius) / 16) do
    for cz = math.floor((pz - radius) / 16), math.floor((pz + radius) / 16) do
      if not minecheck.client.isChunkLoaded(cx, cz) then
        return false
      end
    end
  end
  return true
end

IDEAL.roomLoaded = function()
  local player = minecheck.client.getPlayer()
  if player == nil then
    return false
  end
  local px, pz = math.floor(player.pos.x), math.floor(player.pos.z)
  return chunksLoadedAround(px, pz, 3)
    and IDEAL.wallAtFeet() ~= nil
    and minecheck.client.getScreen() == nil
end

IDEAL.matchesBlock = function(pos, pattern)
  IDEAL.cmd("kill @e[type=minecraft:armor_stand]")
  minecheck.wait(1)
  IDEAL.cmd(
    string.format(
      "execute if block %d %d %d %s run summon minecraft:armor_stand ~ ~ ~",
      pos.x,
      pos.y,
      pos.z,
      pattern
    )
  )
  local found = minecheck.waitFor(function()
    return #minecheck.client.findNearbyEntities("minecraft:armor_stand") > 0
  end, 5)
  IDEAL.cmd("kill @e[type=minecraft:armor_stand]")
  return found
end

IDEAL.aim = function(x, y, z)
  IDEAL.closeScreen()

  for attempt = 1, 3 do
    minecheck.client.lookAt(x, y, z)
    if
      minecheck.waitFor(function()
        local hit = minecheck.client.getCrosshairBlock()
        return hit ~= nil
          and math.floor(hit.x) == math.floor(x)
          and math.floor(hit.y) == math.floor(y)
          and math.floor(hit.z) == math.floor(z)
      end, attempt == 1 and 10 or 20)
    then
      return true
    end
  end
  local player = minecheck.client.getPlayer()
  local hit = minecheck.client.getCrosshairBlock()
  minecheck.log(
    string.format(
      "aim failed: target %.1f %.1f %.1f (%s), player %s at %.1f %.1f %.1f, crosshair %s",
      x,
      y,
      z,
      tostring(IDEAL.blockId({ x = math.floor(x), y = math.floor(y), z = math.floor(z) })),
      player and "in world" or "missing",
      player and player.pos.x or 0,
      player and player.pos.y or 0,
      player and player.pos.z or 0,
      hit and string.format("%d,%d,%d", math.floor(hit.x), math.floor(hit.y), math.floor(hit.z)) or "nothing"
    ),
    "warn"
  )
  return false
end

IDEAL.give = function(slot, item)
  IDEAL.cmd("item replace entity @s hotbar." .. slot .. " with " .. item)
end

IDEAL.forceload = function()
  IDEAL.cmd("execute in minecraft:overworld run forceload add " .. FORCELOAD)
end

IDEAL.unforceload = function()
  IDEAL.cmd("execute in minecraft:overworld run forceload remove " .. FORCELOAD)
end

IDEAL.forceloadRoom = function(pos)
  local dim = IDEAL.dimension()
  assert(dim ~= nil and dim ~= "minecraft:overworld", "not in a compact room")
  local area = {
    dim = dim,
    x1 = pos.x - 16,
    z1 = pos.z - 16,
    x2 = pos.x + 16,
    z2 = pos.z + 16,
  }
  IDEAL.cmd(string.format(
    "execute in %s run forceload add %d %d %d %d",
    area.dim,
    area.x1,
    area.z1,
    area.x2,
    area.z2
  ))
  minecheck.wait(2)
  return area
end

IDEAL.unforceloadRoom = function(area)
  IDEAL.resume()
  IDEAL.cmd(string.format(
    "execute in %s run forceload remove %d %d %d %d",
    area.dim,
    area.x1,
    area.z1,
    area.x2,
    area.z2
  ))
  minecheck.wait(1)
end

IDEAL.setSpawnChunkRadius = function(radius)
  if spawnChunkRadius == radius then
    return
  end
  IDEAL.cmd("gamerule spawnChunkRadius " .. radius)
  spawnChunkRadius = radius
end

IDEAL.step = function(ticks_)
  if IDEAL.half == "dedicated" then
    minecheck.wait(ticks_ / 20)
  else
    minecheck.stepTicks(ticks_)
  end
end

IDEAL.resume = function()
  if IDEAL.half ~= "dedicated" then
    minecheck.resumeTicks()
  end
end

IDEAL.reset = function()
  IDEAL.closeScreen()
  local y = IDEAL.surface()
  assert(y ~= nil, "the stage column is not loaded")
  IDEAL.stageY = y

  IDEAL.cmd("clear @s")
  IDEAL.cmd("tp @s " .. STAGE.x .. " " .. y .. " " .. STAGE.z .. " " .. YAW_NORTH .. " 0")

  IDEAL.cmd(
    'give @s compactmachines:new_machine[compactmachines:room_template="' .. IDEAL.roomTemplate .. '"]'
  )
  IDEAL.cmd("give @s compactmachines:personal_shrinking_device")
  IDEAL.cmd("give @s compacttunnels:capability_tunnel 8")

  minecheck.wait(1)
end

IDEAL.setup = function(label)
  local cmd = IDEAL.cmd
  cmd("gamemode creative @s")
  cmd("gamerule sendCommandFeedback false")
  cmd("gamerule doDaylightCycle false")
  cmd("gamerule doWeatherCycle false")
  cmd("gamerule doMobSpawning false")
  cmd("gamerule doInsomnia false")
  cmd("gamerule doFireTick false")
  cmd("gamerule spawnChunkRadius 2")
  spawnChunkRadius = 2
  cmd("time set 6000")
  cmd("weather clear")
  cmd("kill @e[type=!player]")
  IDEAL.reset()

  minecheck.log("ideal state set: " .. label)
end

IDEAL.toStage = function()
  local y = IDEAL.stageY or IDEAL.surface()
  IDEAL.cmd("tp @s " .. STAGE.x .. " " .. y .. " " .. STAGE.z .. " " .. YAW_NORTH .. " 0")
  minecheck.wait(1)
end

IDEAL.clearStage = function()
  local y = IDEAL.stageY or IDEAL.surface()
  IDEAL.cmd("fill -6 " .. y .. " -8 6 " .. (y + 4) .. " 4 minecraft:air")
  IDEAL.cmd("kill @e[type=item]")
  minecheck.wait(2)
end

IDEAL.placeMachine = function()
  roomSeed = roomSeed + 1
  local seedBase = IDEAL.half == "dedicated" and 1000 or 0
  IDEAL.cmd("compacttunnels dev seedroom " .. (seedBase + roomSeed))

  local y = IDEAL.stageY or IDEAL.surface()
  local pos = { x = MACHINE.x, y = y, z = MACHINE.z }
  IDEAL.cmd("tp @s " .. STAGE.x .. " " .. y .. " " .. STAGE.z .. " " .. YAW_NORTH .. " 0")
  minecheck.client.keyPress("1")
  assert(IDEAL.aim(MACHINE.x, y - 1, MACHINE.z), "could not aim at the stage's ground")
  minecheck.client.mousePress(1)
  assert(
    IDEAL.waitForBlock(pos, "compactmachines:new_machine", 30),
    "the unbound machine did not appear on the stage"
  )

  minecheck.client.keyPress("2")
  assert(IDEAL.aim(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5), "could not aim at the unbound machine")
  minecheck.client.mousePress(1)
  assert(
    minecheck.waitFor(function()
      return IDEAL.inRoom() or IDEAL.blockId(pos) == "compactmachines:machine"
    end, 30),
    "the machine did not bind to a room"
  )
  minecheck.waitFor(IDEAL.inRoom, 10)
  minecheck.wait(1)
  if IDEAL.inRoom() then
    IDEAL.leaveRoom()
  end
  IDEAL.toStage()
  assert(IDEAL.waitForBlock(pos, "compactmachines:machine", 30), "the bound machine is not on the stage")
  return pos
end

IDEAL.enterRoom = function()
  local y = IDEAL.stageY or IDEAL.surface()
  IDEAL.cmd("tp @s " .. STAGE.x .. " " .. y .. " " .. STAGE.z .. " " .. YAW_NORTH .. " 0")
  minecheck.wait(1)
  for attempt = 1, 2 do
    minecheck.client.keyPress("2")
    assert(IDEAL.aim(MACHINE.x + 0.5, y + 0.5, MACHINE.z + 0.5), "could not aim at the machine")
    minecheck.client.mousePress(1)
    if minecheck.waitFor(IDEAL.inRoom, attempt == 1 and 20 or 40) then
      assert(minecheck.waitFor(IDEAL.roomLoaded, 30), "the room chunks did not load")
      return
    end
    minecheck.log("enterRoom: the machine did not take the click, retrying", "warn")
  end
  error("did not get into the room", 0)
end

IDEAL.leaveRoom = function()
  local y = IDEAL.stageY or IDEAL.surface()
  IDEAL.cmd(
    "execute in minecraft:overworld run tp @s "
      .. STAGE.x
      .. " "
      .. y
      .. " "
      .. (STAGE.z + 4)
      .. " "
      .. YAW_NORTH
      .. " 0"
  )
  assert(minecheck.waitFor(function()
    return IDEAL.dimension() == "minecraft:overworld"
  end, 60), "did not get back out of the room")
  minecheck.wait(1)
end

IDEAL.wallAtFeet = function()
  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player in the room")
  local y = math.floor(player.pos.y)

  local px, pz = math.floor(player.pos.x), math.floor(player.pos.z)
  local radius = IDEAL.wallSearchRadius or 3
  for _, level in ipairs({ y, y + 1 }) do
    local best, bestDistance = nil, math.huge
    for dx = -radius, radius do
      for dz = -radius, radius do
        local pos = { x = px + dx, y = level, z = pz + dz }
        local id = IDEAL.blockId(pos)
        if id ~= nil and IDEAL.wallIds[id] then
          local distance = dx * dx + dz * dz
          if distance < bestDistance then
            best, bestDistance = pos, distance
          end
        end
      end
    end
    if best ~= nil then
      return best
    end
  end
  return nil
end

IDEAL.placeTunnelAt = function(wall, slotKey, blockId)
  blockId = blockId or "compacttunnels:capability_tunnel"
  minecheck.client.keyPress(slotKey or "3")
  assert(IDEAL.aim(wall.x + 0.5, wall.y + 0.5, wall.z + 0.5), "could not aim at the room wall")
  minecheck.client.mousePress(1)
  assert(
    IDEAL.waitForBlock(wall, blockId, 30),
    "the tunnel did not appear in the room wall"
  )
  return wall
end

IDEAL.placeTunnel = function(slotKey, blockId)
  local wall = IDEAL.wallAtFeet()
  assert(wall ~= nil, "no room wall at the player's feet to place a tunnel in")
  return IDEAL.placeTunnelAt(wall, slotKey, blockId)
end

IDEAL.inward = function(pos)
  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player in the room")
  local inward = { x = 0, z = 0 }
  if math.abs(player.pos.x - pos.x) >= math.abs(player.pos.z - pos.z) then
    inward.x = player.pos.x > pos.x and 1 or -1
  else
    inward.z = player.pos.z > pos.z and 1 or -1
  end
  return inward
end

IDEAL.placeOnGround = function(slotKey, pos)
  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player")

  local dx = player.pos.x - (pos.x + 0.5)
  local dz = player.pos.z - (pos.z + 0.5)
  local distance = math.sqrt(dx * dx + dz * dz)
  if distance > 2.2 then
    if distance == 0 then
      dx, dz, distance = 0, 1, 1
    end
    IDEAL.cmd(
      string.format(
        "tp @s %.1f %d %.1f 0 0",
        pos.x + 0.5 + (dx / distance) * 2,
        pos.y,
        pos.z + 0.5 + (dz / distance) * 2
      )
    )
    minecheck.wait(1)
  end

  minecheck.client.keyPress(slotKey)
  assert(
    IDEAL.aim(pos.x + 0.5, pos.y - 0.5, pos.z + 0.5),
    string.format("could not aim at the ground below %d %d %d", pos.x, pos.y, pos.z)
  )
  minecheck.client.mousePress(1)
  minecheck.wait(2)
end

IDEAL.pushIngot = function(pos)
  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player in the room")
  local inward = { x = 0, z = 0 }
  if math.abs(player.pos.x - pos.x) >= math.abs(player.pos.z - pos.z) then
    inward.x = player.pos.x > pos.x and 1 or -1
  else
    inward.z = player.pos.z > pos.z and 1 or -1
  end

  local facing
  if inward.x == 1 then
    facing = "west"
  elseif inward.x == -1 then
    facing = "east"
  elseif inward.z == 1 then
    facing = "north"
  else
    facing = "south"
  end

  local hopper = { x = pos.x + inward.x, y = pos.y, z = pos.z + inward.z }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", hopper.x, hopper.y, hopper.z))
  IDEAL.cmd(
    string.format(
      'setblock %d %d %d minecraft:hopper[facing=%s]{Items:[{Slot:0b,id:"minecraft:iron_ingot",count:1}]}',
      hopper.x,
      hopper.y,
      hopper.z,
      facing
    )
  )
  assert(IDEAL.waitForBlock(hopper, "minecraft:hopper", 30), "the hopper beside the tunnel")
  IDEAL.step(40)
  IDEAL.resume()
end

IDEAL.toNear = function(pos)
  IDEAL.cmd(string.format("tp @s %.1f %d %.1f 90 0", pos.x + 2.5, pos.y, pos.z + 0.5))
  minecheck.wait(1)
end

IDEAL.chestCountHere = function(pos, id)
  assert(minecheck.client.openScreen("chest", pos, 30), "the chest did not open")
  local found = 0
  for slot = 0, minecheck.client.slotCount() - 1 do
    local stack = minecheck.client.getSlot(slot)
    if stack.empty == false and stack.id == id then
      found = found + stack.count
    end
  end
  IDEAL.closeScreen()
  return found
end

IDEAL.chestCount = function(pos, id)
  IDEAL.toNear(pos)
  return IDEAL.chestCountHere(pos, id)
end

local function nbtNumber(value)
  if type(value) == "number" then
    return value
  end
  if value == nil then
    return 0
  end
  return tonumber(tostring(value)) or 0
end

local nextBlockRequest = 0

local function dedicatedBlockData(pos, dimension)
  nextBlockRequest = nextBlockRequest + 1
  local request = nextBlockRequest
  assert(
    minecheck.sendPacket("compacttunnels:block_data_request", request, pos, dimension or ""),
    "could not request block data from the dedicated server"
  )
  local response = minecheck.waitForPacket(
    "compacttunnels:block_data_response",
    function(responseRequest)
      return responseRequest == request
    end,
    30
  )
  if response == nil or response.args[2] ~= true then
    return nil
  end
  return response.args[3]
end

IDEAL.blockData = function(pos, dimension)
  if IDEAL.half == "dedicated" then
    return dedicatedBlockData(pos, dimension)
  end
  if dimension == nil then
    return minecheck.client.getBlockData(pos)
  end
  return minecheck.client.getBlockData(pos, dimension)
end

IDEAL.energyStored = function(pos, dimension)
  local block = IDEAL.blockData(pos, dimension)
  if block == nil then
    return nil
  end

  local containers = block.nbt and block.nbt.energy_containers
  if containers == nil then
    return 0
  end

  local stored = 0
  for _, entry in ipairs(containers) do
    stored = stored + (type(entry) == "table" and nbtNumber(entry.stored) or nbtNumber(entry))
  end
  return stored
end

IDEAL.fluidStored = function(pos, fluid, dimension)
  local block = IDEAL.blockData(pos, dimension)
  if block == nil then
    return nil
  end

  local tanks = block.nbt and block.nbt.fluid_tanks
  if tanks == nil then
    return 0
  end

  local stored = 0
  for _, tank in ipairs(tanks) do
    local contents = type(tank) == "table" and tank.stored or nil
    if type(contents) == "table" and contents.id == fluid then
      stored = stored + nbtNumber(contents.amount)
    end
  end
  return stored
end

IDEAL.setAllowRadioactiveChemicals = function(allow)
  IDEAL.cmd(
    "compacttunnels dev config chemicals allow_radioactive " .. (allow and "true" or "false")
  )
  minecheck.wait(1)
end

IDEAL.fillChemicalTank = function(pos, chemical, amount)
  IDEAL.cmd(string.format(
    'data merge block %d %d %d {chemical_tanks:[{stored:{id:"%s",amount:%dL},tank:0b}]}',
    pos.x, pos.y, pos.z, chemical, amount
  ))
  minecheck.wait(1)
end

IDEAL.chemicalStored = function(pos, chemical, dimension)
  local block = IDEAL.blockData(pos, dimension)
  if block == nil then
    return nil
  end

  local tanks = block.nbt and block.nbt.chemical_tanks
  if tanks == nil then
    return 0
  end

  local stored = 0
  for _, tank in ipairs(tanks) do
    local contents = type(tank) == "table" and tank.stored or nil
    if type(contents) == "table" and contents.id == chemical then
      stored = stored + nbtNumber(contents.amount)
    end
  end
  return stored
end

IDEAL.hotbar = function()
  IDEAL.closeScreen()
  IDEAL.cmd("gamemode survival @s")
  minecheck.wait(1)
  assert(minecheck.client.openScreen("inventory", nil, 30), "the inventory screen did not open")

  local slots = {}
  for slot = 36, 44 do
    local stack = minecheck.client.getSlot(slot)
    slots[#slots + 1] = stack
  end

  IDEAL.closeScreen()
  IDEAL.cmd("gamemode creative @s")
  minecheck.wait(1)
  return slots
end

IDEAL.finish = function()
  IDEAL.resume()
  IDEAL.setAllowRadioactiveChemicals(false)

  IDEAL.closeScreen()
  if IDEAL.inRoom() then
    IDEAL.leaveRoom()
  end
  IDEAL.setSpawnChunkRadius(2)
  IDEAL.clearStage()
  IDEAL.toStage()
  IDEAL.unforceload()
  IDEAL.cmd("time set 6000")
  IDEAL.cmd("weather clear")
  minecheck.wait(1)
end

IDEAL.unitTest = function(body)
  IDEAL.reset()
  local ok, err = pcall(body)
  local cleaned, cleanupErr = pcall(IDEAL.finish)

  if not ok then
    error(err, 0)
  end
  if not cleaned then
    error(cleanupErr, 0)
  end
end

IDEAL.shot = function(name)
  for _ = 1, 3 do
    minecheck.wait(0)
  end
  local suffix = IDEAL.half == "dedicated" and "-dedicated" or ""
  return minecheck.client.captureScreenshot(name .. suffix)
end

IDEAL.leaveWorld = function()
  if minecheck.client.isInWorld() then
    assert(minecheck.client.disconnect(120), "could not leave the world before the server half")
  end
  minecheck.wait(5)
end

IDEAL.startDedicatedServer = function(setupDir)
  assert(
    minecheck.client.startServer({
      script = "server.lua",
      setupDir = setupDir,
      timeout = 240,
    }),
    "the dedicated server did not come up"
  )
  assert(minecheck.client.joinServer("localhost:25565", 300), "did not join the dedicated server")
end
