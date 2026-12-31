IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x, y = machine.y, z = machine.z - 1 }
  IDEAL.cmd(string.format(
    'setblock %d %d %d minecraft:chest{Items:[{Slot:0b,id:"minecraft:iron_ingot",count:12},{Slot:1b,id:"minecraft:diamond",count:3},{Slot:2b,id:"minecraft:golden_apple",count:2}]}',
    chest.x,
    chest.y,
    chest.z
  ))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")
  minecheck.wait(1)
  IDEAL.step(10)
  assert(IDEAL.shot("tooltip-chest-inventory") ~= nil, "the capture failed")
end)
