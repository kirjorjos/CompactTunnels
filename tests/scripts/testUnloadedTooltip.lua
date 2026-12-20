IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.unforceload()
  IDEAL.setSpawnChunkRadius(0)

  local outside = { x = machine.x, y = machine.y, z = machine.z - 1 }

  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", outside.x, outside.y, outside.z))
  assert(IDEAL.waitForBlock(outside, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  local chunkX = math.floor(machine.x / 16)
  local chunkZ = math.floor(machine.z / 16)
  assert(
    minecheck.client.waitForChunkUnloaded(chunkX, chunkZ, "minecraft:overworld", 30),
    "the overworld machine chunk did not unload"
  )

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-unloaded") ~= nil, "the capture failed")
  IDEAL.setSpawnChunkRadius(2)
end)
