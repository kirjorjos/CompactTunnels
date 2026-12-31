local function nbtValue(block, name)
  local nbt = block and block.nbt or {}
  local wanted = string.lower(name)
  for key, value in pairs(nbt) do
    if string.lower(key) == wanted then
      return value
    end
  end
  return nil
end

local function nestedValue(block, outer, inner)
  local container = nbtValue(block, outer)
  if type(container) ~= "table" then
    return nil
  end
  local wanted = string.lower(inner)
  for key, value in pairs(container) do
    if string.lower(key) == wanted then
      return value
    end
  end
  return nil
end

local function describe(pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  if data == nil then
    return dimension .. "@" .. pos.x .. "," .. pos.y .. "," .. pos.z .. "=nil"
  end
  return string.format(
    "%s@%d,%d,%d speed=%s stress=%s capacity=%s travel=%s loop=%s",
    dimension,
    pos.x,
    pos.y,
    pos.z,
    tostring(nbtValue(data, "Speed")),
    tostring(nestedValue(data, "Network", "Stress")),
    tostring(nestedValue(data, "Network", "Capacity")),
    tostring(#(nbtValue(data, "TravellingPackages") or {})),
    tostring(#(nbtValue(data, "LoopingPackages") or {}))
  )
end

local function nonEmpty(value)
  if value == nil then
    return false
  end
  if type(value) == "table" then
    return next(value) ~= nil
  end
  return true
end

local function connectionsAt(pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  assert(data ~= nil, "block data was not readable at " .. pos.x .. "," .. pos.y .. "," .. pos.z)
  return nbtValue(data, "Connections")
end

local function hasPackagesAt(pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  if data == nil then
    return false
  end
  return nonEmpty(nbtValue(data, "LoopingPackages"))
    or nonEmpty(nbtValue(data, "TravellingPackages"))
end

local function containsMirrorCoordinate(value, seen)
  if type(value) == "number" then
    return value > 500000
  end
  if type(value) ~= "table" then
    return false
  end
  seen = seen or {}
  if seen[value] then
    return false
  end
  seen[value] = true
  for _, item in pairs(value) do
    if containsMirrorCoordinate(item, seen) then
      return true
    end
  end
  return false
end

local function hasClientIncomingMirror(pos)
  local block = minecheck.client.getBlock(pos)
  return block ~= nil and containsMirrorCoordinate(block.nbt)
end

local function readSpeed(pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  assert(data ~= nil, "block data was not readable at " .. pos.x .. "," .. pos.y .. "," .. pos.z)
  return tonumber(nbtValue(data, "Speed")) or 0
end

local function placeMotor(conveyor, dimension)
  local motor = { x = conveyor.x, y = conveyor.y + 1, z = conveyor.z }
  local command = string.format(
    "setblock %d %d %d create:creative_motor[facing=down]",
    motor.x,
    motor.y,
    motor.z
  )
  if dimension ~= nil and dimension ~= "minecraft:overworld" then
    command = "execute in " .. dimension .. " run " .. command
  end
  IDEAL.cmd(command)
  minecheck.wait(1)
  local data = IDEAL.blockData(motor, dimension or "minecraft:overworld")
  assert(data ~= nil, "the creative motor above " .. conveyor.x .. "," .. conveyor.y .. "," .. conveyor.z)
end

local function removeMotor(conveyor, dimension)
  local motor = { x = conveyor.x, y = conveyor.y + 1, z = conveyor.z }
  local command = string.format(
    "setblock %d %d %d minecraft:air",
    motor.x,
    motor.y,
    motor.z
  )
  if dimension ~= nil and dimension ~= "minecraft:overworld" then
    command = "execute in " .. dimension .. " run " .. command
  end
  IDEAL.cmd(command)
  minecheck.wait(1)
end

IDEAL.unitTest(function()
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
  assert(
    not IDEAL.matchesBlock(wall, "compacttunnels:chain_tunnel[side=up]"),
    "the chain tunnel claimed the up side"
  )
  assert(
    not IDEAL.matchesBlock(wall, "compacttunnels:chain_tunnel[side=down]"),
    "the chain tunnel claimed the down side"
  )

  local inward = IDEAL.inward(wall)
  local insideConveyor = {
    x = wall.x + inward.x * 3,
    y = wall.y,
    z = wall.z + inward.z * 3,
  }
  local playerSpot = {
    x = wall.x + inward.x,
    y = wall.y,
    z = wall.z + inward.z,
  }
  IDEAL.cmd(string.format(
    "setblock %d %d %d minecraft:air",
    insideConveyor.x,
    insideConveyor.y,
    insideConveyor.z
  ))
  IDEAL.cmd(string.format(
    "setblock %d %d %d create:chain_conveyor",
    insideConveyor.x,
    insideConveyor.y,
    insideConveyor.z
  ))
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

  assert(
    nonEmpty(connectionsAt(insideConveyor, IDEAL.dimension())),
    "the inside chain conveyor did not connect to the chain tunnel"
  )

  local roomDim = IDEAL.dimension()
  IDEAL.leaveRoom()

  local outsideConveyor = { x = 0, y = y, z = -6 }
  IDEAL.cmd(string.format(
    "setblock %d %d %d create:chain_conveyor",
    outsideConveyor.x,
    outsideConveyor.y,
    outsideConveyor.z
  ))
  assert(
    IDEAL.waitForBlock(outsideConveyor, "create:chain_conveyor", 30),
    "the chain conveyor outside the machine"
  )

  IDEAL.cmd(string.format("tp @s 0.5 %d -5.0 180 0", y))
  minecheck.wait(1)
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
    nonEmpty(connectionsAt(outsideConveyor, "minecraft:overworld")),
    "the outside chain conveyor did not connect to the machine face stand-in"
  )

  -- Native Create must still reject vertical/steep chain conveyor connections.
  local nativeLow = { x = 4, y = y, z = -6 }
  local nativeHigh = { x = 7, y = y + 2, z = -6 }
  for _, pos in ipairs({ nativeLow, nativeHigh }) do
    IDEAL.cmd(string.format(
      "setblock %d %d %d create:chain_conveyor",
      pos.x,
      pos.y,
      pos.z
    ))
    assert(
      IDEAL.waitForBlock(pos, "create:chain_conveyor", 30),
      "the native test chain conveyor"
    )
  end
  IDEAL.cmd(string.format("tp @s 5.5 %d -9.5 0 0", y + 1))
  minecheck.wait(1)
  IDEAL.give(5, "minecraft:chain")
  assert(
    IDEAL.aim(nativeLow.x + 0.5, nativeLow.y + 0.5, nativeLow.z + 0.5),
    "could not aim at the lower native chain conveyor"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(2)
  assert(
    IDEAL.aim(nativeHigh.x + 0.5, nativeHigh.y + 0.5, nativeHigh.z + 0.5),
    "could not aim at the upper native chain conveyor"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(5)
  assert(
    not nonEmpty(connectionsAt(nativeLow, "minecraft:overworld")),
    "native Create accepted a too-steep chain conveyor connection"
  )
  assert(
    not nonEmpty(connectionsAt(nativeHigh, "minecraft:overworld")),
    "native Create accepted a too-steep chain conveyor connection"
  )

  IDEAL.cmd(string.format(
    "execute in %s run forceload add %d %d %d %d",
    roomDim,
    insideConveyor.x - 16,
    insideConveyor.z - 16,
    insideConveyor.x + 16,
    insideConveyor.z + 16
  ))
  placeMotor(insideConveyor, roomDim)
  IDEAL.step(20)
  IDEAL.resume()
  local insideSpeed = readSpeed(insideConveyor, roomDim)
  local outsideSpeed = readSpeed(outsideConveyor, "minecraft:overworld")
  assert(
    math.abs(insideSpeed) > 0,
    "the inside chain conveyor did not spin from its motor"
  )
  assert(
    math.abs(outsideSpeed) > 0 and math.abs(outsideSpeed - insideSpeed) < 0.01,
    "rotation did not cross the chain tunnel inside -> outside: inside="
      .. insideSpeed
      .. ", outside="
      .. outsideSpeed
  )

  removeMotor(insideConveyor, roomDim)
  placeMotor(outsideConveyor)
  IDEAL.step(20)
  IDEAL.resume()
  insideSpeed = readSpeed(insideConveyor, roomDim)
  outsideSpeed = readSpeed(outsideConveyor, "minecraft:overworld")
  assert(
    math.abs(insideSpeed) > 0 and math.abs(insideSpeed - outsideSpeed) < 0.01,
    "rotation did not cross the chain tunnel outside -> inside: inside="
      .. insideSpeed
      .. ", outside="
      .. outsideSpeed
  )

  removeMotor(outsideConveyor)
  IDEAL.step(20)
  IDEAL.resume()
  insideSpeed = readSpeed(insideConveyor, roomDim)
  outsideSpeed = readSpeed(outsideConveyor, "minecraft:overworld")
  assert(
    math.abs(insideSpeed) < 0.01 and math.abs(outsideSpeed) < 0.01,
    "rotation did not stop on both sides when the outside motor was broken: inside="
      .. insideSpeed
      .. ", outside="
      .. outsideSpeed
  )

  placeMotor(outsideConveyor)
  IDEAL.step(20)
  IDEAL.resume()
  insideSpeed = readSpeed(insideConveyor, roomDim)
  outsideSpeed = readSpeed(outsideConveyor, "minecraft:overworld")
  assert(
    math.abs(insideSpeed) > 0 and math.abs(insideSpeed - outsideSpeed) < 0.01,
    "rotation did not recover across the chain tunnel after replacing the outside motor: inside="
      .. insideSpeed
      .. ", outside="
      .. outsideSpeed
  )

  minecheck.wait(1)

  local inwardOffset = {
    x = -inward.x * 3,
    y = 0,
    z = -inward.z * 3,
  }
  IDEAL.cmd(string.format(
    'execute in %s run data merge block %d %d %d {TravellingPackages:[{Target:[I;%d,%d,%d],Packages:[{Position:0.0f,Item:{id:"minecraft:stone",count:1}}]}]}',
    roomDim,
    insideConveyor.x,
    insideConveyor.y,
    insideConveyor.z,
    inwardOffset.x,
    inwardOffset.y,
    inwardOffset.z
  ))
  assert(
    minecheck.waitFor(function()
      return hasPackagesAt(outsideConveyor, "minecraft:overworld")
    end, 20),
    "a package did not travel from inside the room across the tunnel: "
      .. describe(insideConveyor, roomDim)
      .. " | "
      .. describe(wall, roomDim)
      .. " | "
      .. describe(outsideConveyor, "minecraft:overworld")
  )

  IDEAL.cmd(string.format(
    'data merge block %d %d %d {TravellingPackages:[{Target:[I;0,0,3],Packages:[{Position:0.0f,Item:{id:"minecraft:stone",count:1}}]}]}',
    outsideConveyor.x,
    outsideConveyor.y,
    outsideConveyor.z
  ))
  assert(
    minecheck.waitFor(function()
      return hasPackagesAt(insideConveyor, roomDim)
    end, 20),
    "a package did not travel from outside across the tunnel into the room"
  )

  IDEAL.enterRoom()
  IDEAL.cmd(string.format(
    'execute in minecraft:overworld run data merge block %d %d %d {TravellingPackages:[{Target:[I;0,0,3],Packages:[{Position:0.0f,Item:{id:"minecraft:diamond",count:1}}]}]}',
    outsideConveyor.x,
    outsideConveyor.y,
    outsideConveyor.z
  ))
  local sawMirror = false
  for _ = 1, 300 do
    IDEAL.step(1)
    IDEAL.resume()
    if hasClientIncomingMirror(insideConveyor) then
      sawMirror = true
      break
    end
  end
  assert(
    sawMirror,
    "a package travelling from the overworld was not mirrored onto the interior chain conveyor"
  )

  IDEAL.cmd(string.format(
    "execute in %s run forceload remove %d %d %d %d",
    roomDim,
    insideConveyor.x - 16,
    insideConveyor.z - 16,
    insideConveyor.x + 16,
    insideConveyor.z + 16
  ))
  minecheck.wait(1)

  IDEAL.cmd(string.format(
    "execute in minecraft:overworld run setblock %d %d %d minecraft:air",
    outsideConveyor.x,
    outsideConveyor.y,
    outsideConveyor.z
  ))
  minecheck.wait(1)
  IDEAL.cmd(string.format(
    "execute in %s run setblock %d %d %d minecraft:air",
    roomDim,
    wall.x,
    wall.y,
    wall.z
  ))
  minecheck.wait(1)
  IDEAL.leaveRoom()
  minecheck.wait(2)
  local strayItems = minecheck.client.findNearbyEntities("minecraft:item")
  assert(
    #strayItems == 0,
    "removing the chain tunnel dropped " .. #strayItems .. " stale chain item(s)"
  )
end)
