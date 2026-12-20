IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local outside = { x = machine.x, y = machine.y, z = machine.z - 1 }

  assert(IDEAL.blockId(outside) == "minecraft:air", "the tunneled side is not empty to start with")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-connected-empty") ~= nil, "the capture failed")
end)
