IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  IDEAL.cmd(
    string.format(
      "execute in minecraft:overworld run setblock %d %d %d minecraft:air",
      machine.x,
      machine.y,
      machine.z
    )
  )

  IDEAL.step(60)
  IDEAL.resume()

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-no-machine") ~= nil, "the capture failed")
end)
