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

local function readSpeed(pos, dimension)
  local block = IDEAL.blockData(pos, dimension)
  assert(block ~= nil, "block data was not readable at " .. pos.x .. "," .. pos.y .. "," .. pos.z)
  local speed = tonumber(nbtValue(block, "Speed")) or 0
  return speed
end

IDEAL.unitTest(function()
  local y = IDEAL.stageY or IDEAL.surface()
  local motor = { x = 0, y = y, z = -4 }

  IDEAL.cmd(string.format(
    "setblock %d %d %d create:creative_motor[facing=south]",
    motor.x,
    motor.y,
    motor.z
  ))
  assert(
    IDEAL.waitForBlock(motor, "create:creative_motor", 30),
    "the creative motor outside the machine"
  )

  IDEAL.placeMachine()
  IDEAL.forceload()

  IDEAL.enterRoom()
  local wall = IDEAL.wallAtFeet()
  assert(wall ~= nil, "no room wall at the player's feet")
  IDEAL.give(3, "compacttunnels:rotation_tunnel")
  minecheck.client.keyPress("4")
  assert(
    IDEAL.aim(wall.x + 0.5, wall.y + 0.5, wall.z + 0.5),
    "could not aim at the room wall"
  )
  minecheck.client.mousePress(1)
  assert(
    IDEAL.waitForBlock(wall, "compacttunnels:rotation_tunnel", 30),
    "the rotation tunnel did not appear in the wall"
  )

  local inward = IDEAL.inward(wall)
  local shaft = { x = wall.x + inward.x, y = wall.y, z = wall.z + inward.z }
  local axis = inward.x ~= 0 and "x" or "z"
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", shaft.x, shaft.y, shaft.z))
  IDEAL.cmd(string.format(
    "setblock %d %d %d create:shaft[axis=%s]",
    shaft.x,
    shaft.y,
    shaft.z,
    axis
  ))
  assert(IDEAL.waitForBlock(shaft, "create:shaft", 30), "the shaft against the tunnel")

  local sideShaft = { x = 0, y = y, z = -3 }
  IDEAL.cmd(string.format(
    "execute in minecraft:overworld run setblock %d %d %d minecraft:air",
    sideShaft.x,
    sideShaft.y,
    sideShaft.z
  ))
  IDEAL.cmd(string.format(
    "execute in minecraft:overworld run setblock %d %d %d create:shaft[axis=z]",
    sideShaft.x,
    sideShaft.y,
    sideShaft.z
  ))

  IDEAL.step(60)
  IDEAL.resume()

  local roomDim = IDEAL.dimension()
  local insideSpeed = readSpeed(shaft, roomDim)
  assert(
    math.abs(insideSpeed) > 0,
    "the inside shaft did not receive rotation across the tunnel"
  )

  IDEAL.leaveRoom()

  local outsideSpeed = readSpeed(sideShaft, "minecraft:overworld")
  assert(
    math.abs(outsideSpeed) > 0,
    "the outside shaft against the machine side did not receive rotation from the motor"
  )
end)
