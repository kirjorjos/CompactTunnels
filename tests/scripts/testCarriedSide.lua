IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x + 1, y = machine.y, z = machine.z }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.give(8, 'compacttunnels:capability_tunnel[compacttunnels:side="east"]')

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel("9")

  IDEAL.pushIngot(tunnel)
  IDEAL.leaveRoom()

  local found = IDEAL.chestCount(chest, "minecraft:iron_ingot")
  assert(found == 1, "the carried side was not honoured, found " .. found)
end)
