IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel did not claim north"
  )

  local inward = IDEAL.inward(tunnel)
  local chest = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", chest.x, chest.y, chest.z))
  IDEAL.cmd(string.format(
    'setblock %d %d %d minecraft:chest{Items:[{Slot:0b,id:"minecraft:iron_ingot",count:1}]}',
    chest.x,
    chest.y,
    chest.z
  ))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest inside the room")
  local loaded = IDEAL.forceloadRoom(tunnel)

  IDEAL.leaveRoom()
  IDEAL.cmd(string.format("tp @s %.1f %d %.1f 0 0", machine.x + 0.5, machine.y, machine.z - 2.5))
  minecheck.wait(1)
  assert(
    IDEAL.aim(machine.x + 0.5, machine.y + 0.5, machine.z + 0.5),
    "could not look at the machine from the north"
  )
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-machine") ~= nil, "the capture failed")
  IDEAL.unforceloadRoom(loaded)
end)
