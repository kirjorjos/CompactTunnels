IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x, y = machine.y, z = machine.z - 1 }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-embedded") ~= nil, "the capture failed")
end)
