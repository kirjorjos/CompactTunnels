IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  local loaded = IDEAL.forceloadRoom(tunnel)
  IDEAL.leaveRoom()
  IDEAL.cmd(string.format(
    "tp @s %.1f %d %.1f 180 0",
    machine.x + 0.5,
    machine.y,
    machine.z + 2.5
  ))
  minecheck.wait(1)

  assert(
    IDEAL.aim(machine.x + 0.5, machine.y + 0.5, machine.z + 0.5),
    "could not look at the machine from the south"
  )
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-machine-disconnected") ~= nil, "the capture failed")
  IDEAL.unforceloadRoom(loaded)
end)
