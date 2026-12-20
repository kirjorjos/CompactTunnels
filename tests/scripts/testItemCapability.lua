IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x, y = machine.y, z = machine.z - 1 }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  IDEAL.pushIngot(tunnel)

  IDEAL.leaveRoom()

  local found = IDEAL.chestCount(chest, "minecraft:iron_ingot")
  assert(found == 1, "the ingot did not arrive in the chest, found " .. found)
end)
