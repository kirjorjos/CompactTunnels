CHAIN_FROGPORT = {}

local OVERWORLD = "minecraft:overworld"

local function lowerKey(container, wanted)
  if type(container) ~= "table" then
    return nil
  end
  local wantedLower = string.lower(wanted)
  for key, value in pairs(container) do
    if string.lower(key) == wantedLower then
      return value
    end
  end
  return nil
end

CHAIN_FROGPORT.nbtValue = lowerKey

local function nonEmpty(value)
  if value == nil then
    return false
  end
  if type(value) == "table" then
    return next(value) ~= nil
  end
  return true
end

CHAIN_FROGPORT.nonEmpty = nonEmpty

local function listSize(value)
  if type(value) ~= "table" then
    return 0
  end
  local count = #value
  if count > 0 then
    return count
  end
  for _ in pairs(value) do
    count = count + 1
  end
  return count
end

local function commandIn(dimension, command)
  if dimension ~= nil then
    return "execute in " .. dimension .. " run " .. command
  end
  return command
end

local function setBlock(pos, block, dimension)
  IDEAL.cmd(string.format(
    commandIn(dimension, "setblock %d %d %d " .. block),
    pos.x,
    pos.y,
    pos.z
  ))
end

CHAIN_FROGPORT.setBlock = setBlock

local function placeMotor(conveyor, dimension, speed)
  local motor = { x = conveyor.x, y = conveyor.y + 1, z = conveyor.z }
  local block = "create:creative_motor[facing=down]"
  if speed ~= nil then
    block = block .. "{ScrollValue:" .. speed .. "}"
  end
  local cmd = string.format(
    commandIn(
      dimension,
      "setblock %d %d %d " .. block
    ),
    motor.x,
    motor.y,
    motor.z
  )
  IDEAL.cmd(cmd)
  minecheck.wait(1)
  local data = IDEAL.blockData(motor, dimension or OVERWORLD)
  assert(
    data ~= nil and data.id == "create:creative_motor",
    "the creative motor above " .. conveyor.x .. "," .. conveyor.y .. "," .. conveyor.z
  )
  return motor
end

CHAIN_FROGPORT.placeMotor = placeMotor

local function configureTarget(frogport, conveyor, filter, dimension)
  local relative = {
    x = conveyor.x - frogport.x,
    y = conveyor.y - frogport.y,
    z = conveyor.z - frogport.z,
  }
  local nbt = string.format(
    '{Target:{type:"create:chain_conveyor",relative_pos:[I;%d,%d,%d],chain_pos:0.0f,flipped:0b},AddressFilter:"%s",AcceptsPackages:1b}',
    relative.x,
    relative.y,
    relative.z,
    filter
  )
  IDEAL.cmd(string.format(
    commandIn(dimension, "data merge block %d %d %d " .. nbt),
    frogport.x,
    frogport.y,
    frogport.z
  ))
end

CHAIN_FROGPORT.configureTarget = configureTarget

function CHAIN_FROGPORT.setup(motorSide, motorSpeed)
  local y = IDEAL.stageY or IDEAL.surface()

  IDEAL.placeMachine()
  IDEAL.forceload()

  IDEAL.enterRoom()
  local wall = IDEAL.wallAtFeet()
  assert(wall ~= nil, "no room wall at the player's feet")
  IDEAL.give(3, "compacttunnels:chain_tunnel")
  minecheck.client.keyPress("4")
  assert(
    IDEAL.aim(wall.x + 0.5, wall.y + 0.5, wall.z + 0.5),
    "could not aim at the room wall"
  )
  minecheck.client.mousePress(1)
  assert(
    IDEAL.waitForBlock(wall, "compacttunnels:chain_tunnel", 30),
    "the chain tunnel did not appear in the wall"
  )

  local inward = IDEAL.inward(wall)
  local insideConveyor = {
    x = wall.x + inward.x * 3,
    y = wall.y,
    z = wall.z + inward.z * 3,
  }
  local insideFrogport = {
    x = wall.x + inward.x * 2,
    y = wall.y,
    z = wall.z + inward.z * 2,
  }
  local playerSpot = {
    x = wall.x + inward.x,
    y = wall.y,
    z = wall.z + inward.z,
  }

  setBlock(insideConveyor, "minecraft:air")
  setBlock(insideConveyor, "create:chain_conveyor")
  assert(
    IDEAL.waitForBlock(insideConveyor, "create:chain_conveyor", 30),
    "the chain conveyor inside the room"
  )

  IDEAL.cmd(string.format(
    "tp @s %.1f %d %.1f 0 0",
    playerSpot.x + 0.5,
    playerSpot.y,
    playerSpot.z + 0.5
  ))
  minecheck.wait(1)

  IDEAL.give(4, "minecraft:chain")
  minecheck.client.keyPress("5")
  assert(
    IDEAL.aim(
      insideConveyor.x + 0.5,
      insideConveyor.y + 0.5,
      insideConveyor.z + 0.5
    ),
    "could not aim at the inside chain conveyor"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(2)
  assert(
    IDEAL.aim(wall.x + 0.5, wall.y + 0.5, wall.z + 0.5),
    "could not aim at the inside chain tunnel"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(5)

  local roomDim = IDEAL.dimension()
  assert(roomDim ~= nil and roomDim ~= OVERWORLD, "not in the compact room")
  local roomPlayer = minecheck.client.getPlayer()
  assert(roomPlayer ~= nil, "no player in the compact room")
  local roomChunk = {
    x = math.floor(roomPlayer.pos.x / 16),
    z = math.floor(roomPlayer.pos.z / 16),
  }
  local roomChunkDimension = roomDim
  local roomForceloadCommand = string.format(
    "execute in %s run forceload add %d %d",
    roomDim,
    roomChunk.x * 16,
    roomChunk.z * 16
  )
  IDEAL.cmd(roomForceloadCommand)
  minecheck.wait(1)
  local function connectionsAt(pos, dimension)
    local data = IDEAL.blockData(pos, dimension)
    assert(data ~= nil, "block data was not readable")
    return lowerKey(data.nbt, "Connections")
  end
  assert(
    nonEmpty(connectionsAt(insideConveyor, roomDim)),
    "the inside chain conveyor did not connect to the chain tunnel"
  )

  setBlock(insideFrogport, "create:package_frogport", roomDim)
  assert(
    IDEAL.waitForBlock(insideFrogport, "create:package_frogport", 30),
    "the frogport inside the room"
  )
  configureTarget(insideFrogport, insideConveyor, "inside", roomDim)

  local motor = nil
  if motorSide == "inside" then
    motor = placeMotor(insideConveyor, roomDim, motorSpeed)
  end

  IDEAL.leaveRoom()

  local outsideConveyor = { x = 0, y = y, z = -6 }
  local outsideFrogport = { x = 1, y = y, z = -6 }
  setBlock(outsideConveyor, "create:chain_conveyor")
  assert(
    IDEAL.waitForBlock(outsideConveyor, "create:chain_conveyor", 30),
    "the chain conveyor outside the machine"
  )

  IDEAL.cmd(string.format("tp @s 0.5 %d -5.0 180 0", y))
  minecheck.wait(1)
  IDEAL.give(4, "minecraft:chain")
  minecheck.client.keyPress("5")
  assert(
    IDEAL.aim(0.5, y + 0.5, -1.5),
    "could not aim at the machine's north face"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(2)
  assert(
    IDEAL.aim(
      outsideConveyor.x + 0.5,
      outsideConveyor.y + 0.5,
      outsideConveyor.z + 0.5
    ),
    "could not aim at the outside chain conveyor"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(10)
  assert(
    nonEmpty(connectionsAt(outsideConveyor, OVERWORLD)),
    "the outside chain conveyor did not connect to the machine face"
  )

  setBlock(outsideFrogport, "create:package_frogport")
  assert(
    IDEAL.waitForBlock(outsideFrogport, "create:package_frogport", 30),
    "the frogport outside the machine"
  )
  configureTarget(outsideFrogport, outsideConveyor, "outside", OVERWORLD)

  if motorSide == "outside" then
    motor = placeMotor(outsideConveyor, OVERWORLD, motorSpeed)
  end

  IDEAL.cmd(string.format(
    "execute in %s run forceload remove %d %d",
    roomDim,
    roomChunk.x * 16,
    roomChunk.z * 16
  ))
  minecheck.wait(1)
  IDEAL.enterRoom()
  IDEAL.step(60)
  IDEAL.resume()

  return {
    y = y,
    wall = wall,
    inward = inward,
    insideConveyor = insideConveyor,
    insideFrogport = insideFrogport,
    outsideConveyor = outsideConveyor,
    outsideFrogport = outsideFrogport,
    motor = motor,
    roomDim = roomDim,
    roomChunk = roomChunk,
    roomChunkDimension = roomChunkDimension,
  }
end

function CHAIN_FROGPORT.cleanup(scene)
  if not IDEAL.inRoom() then
    IDEAL.enterRoom()
  end
  setBlock(scene.wall, "minecraft:air", scene.roomDim)
  minecheck.wait(1)
end

function CHAIN_FROGPORT.insertPackage(frogport, dimension, address)
  local nbt = string.format(
    '{Inventory:{Size:18b,Items:[{Slot:0b,id:"create:cardboard_package_12x12",count:1,components:{"create:package_address":"%s"}}]}}',
    address
  )
  IDEAL.cmd(string.format(
    commandIn(dimension, "data merge block %d %d %d " .. nbt),
    frogport.x,
    frogport.y,
    frogport.z
  ))
end

function CHAIN_FROGPORT.packagesAt(frogport, dimension)
  local data = IDEAL.blockData(frogport, dimension)
  if data == nil then
    return {}
  end
  local inventory = lowerKey(data.nbt, "Inventory")
  local items = lowerKey(inventory, "Items")
  local packages = {}
  if type(items) ~= "table" then
    return packages
  end
  for _, item in pairs(items) do
    local id = lowerKey(item, "id")
    if type(id) == "string" and string.find(id, "package", 1, true) then
      packages[#packages + 1] = item
    end
  end
  return packages
end

function CHAIN_FROGPORT.hasPackage(frogport, dimension)
  return #CHAIN_FROGPORT.packagesAt(frogport, dimension) > 0
end

function CHAIN_FROGPORT.waitForPackage(frogport, dimension, seconds)
  return minecheck.waitFor(function()
    return CHAIN_FROGPORT.hasPackage(frogport, dimension)
  end, seconds or 30)
end

function CHAIN_FROGPORT.describeFrogport(label, frogport, dimension)
  local data = IDEAL.blockData(frogport, dimension)
  if data == nil then
    return label .. "=nil"
  end
  local target = lowerKey(data.nbt, "Target")
  local inventory = lowerKey(data.nbt, "Inventory")
  local items = lowerKey(inventory, "Items")
  local count = listSize(items)
  local targetType = type(target) == "table" and lowerKey(target, "type") or nil
  local filter = lowerKey(data.nbt, "AddressFilter")
  local animated = type(lowerKey(data.nbt, "AnimatedPackage")) == "table"
  return string.format(
    "%s filter=%s target=%s items=%d animated=%s",
    label,
    tostring(filter),
    tostring(targetType),
    count,
    tostring(animated)
  )
end

function CHAIN_FROGPORT.waitForOverworldUnloaded(machine)
  local cx = math.floor(machine.x / 16)
  local cz = math.floor(machine.z / 16)
  return minecheck.client.waitForChunkUnloaded(
    cx,
    cz,
    OVERWORLD,
    30
  )
end

function CHAIN_FROGPORT.waitForRoomUnloaded(scene)
  return minecheck.client.waitForChunkUnloaded(
    scene.roomChunk.x,
    scene.roomChunk.z,
    scene.roomChunkDimension,
    30
  )
end

function CHAIN_FROGPORT.describeConveyor(label, pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  if data == nil then
    return label .. "=nil"
  end
  local nbt = data.nbt
  local outside = lowerKey(nbt, "Outside")
  local outsideTravelling = lowerKey(outside, "TravellingPackages")
  local outsideLooping = lowerKey(outside, "LoopingPackages")
  local pendingInside = lowerKey(outside, "PendingInside")
  local connections = lowerKey(nbt, "Connections")
  local connectionCount = 0
  if type(connections) == "table" then
    connectionCount = #connections
    if connectionCount == 0 then
      for _ in pairs(connections) do
        connectionCount = connectionCount + 1
      end
    end
  end
  return string.format(
    "%s speed=%s conns=%d loop=%d trav=%d pendingInside=%d outsideLoop=%d outsideTrav=%d",
    label,
    tostring(lowerKey(nbt, "Speed")),
    connectionCount,
    listSize(lowerKey(nbt, "LoopingPackages")),
    listSize(lowerKey(nbt, "TravellingPackages")),
    listSize(pendingInside),
    listSize(outsideLooping),
    listSize(outsideTravelling)
  )
end

function CHAIN_FROGPORT.waitForOverworldLoaded(pos)
  return minecheck.waitFor(function()
    return IDEAL.blockData(pos, OVERWORLD) ~= nil
  end, 15)
end

function CHAIN_FROGPORT.waitForRoomLoaded(scene)
  return minecheck.waitFor(function()
    return IDEAL.blockData(scene.insideConveyor, scene.roomDim) ~= nil
  end, 15)
end
