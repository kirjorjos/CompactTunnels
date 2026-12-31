minecheck.runScript("chainTunnelFrogportHelpers.lua")

local function readSpeed(pos, dimension)
  local data = IDEAL.blockData(pos, dimension)
  assert(data ~= nil, "block data was not readable at " .. pos.x .. "," .. pos.y .. "," .. pos.z)
  return tonumber(CHAIN_FROGPORT.nbtValue(data.nbt, "Speed")) or 0
end

IDEAL.unitTest(function()
  local scene = CHAIN_FROGPORT.setup("outside", 0)
  local wall = scene.wall
  local inward = scene.inward
  local side = { x = -inward.z, z = inward.x }
  local pinnedSpeed = readSpeed(scene.insideConveyor, scene.roomDim)
  assert(
    math.abs(pinnedSpeed) < 0.01,
    "the visual capture chain conveyor was not stopped: " .. tostring(pinnedSpeed)
  )

  local insideMidX = wall.x + inward.x * 1.5
  local insideMidZ = wall.z + inward.z * 1.5
  local insideViewX = insideMidX + side.x * 1.5
  local insideViewZ = insideMidZ + side.z * 1.5
  IDEAL.cmd(string.format(
    "tp @s %.2f %.2f %.2f 0 0",
    insideViewX + 0.5,
    wall.y + 1.0,
    insideViewZ + 0.5
  ))
  minecheck.wait(2)
  minecheck.client.lookAt(insideMidX + 0.5, wall.y + 0.5, insideMidZ + 0.5)
  minecheck.wait(1)
  IDEAL.step(10)
  local insideShot = IDEAL.shot("chain-tunnel-inside")
  assert(insideShot ~= nil, "the inside chain connection capture failed")
  minecheck.log("captured " .. tostring(insideShot.path))
  IDEAL.resume()

  IDEAL.leaveRoom()
  IDEAL.cmd(string.format(
    "tp @s 3.5 %d -4.5 0 0",
    scene.y + 1
  ))
  minecheck.wait(2)
  minecheck.client.lookAt(0.5, scene.y + 0.5, -4.5)
  minecheck.wait(1)
  IDEAL.step(10)
  local outsideShot = IDEAL.shot("chain-tunnel-outside")
  assert(outsideShot ~= nil, "the outside chain connection capture failed")
  minecheck.log("captured " .. tostring(outsideShot.path))
  IDEAL.resume()

  CHAIN_FROGPORT.cleanup(scene)
end)
