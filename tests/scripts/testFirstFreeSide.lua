IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x + 1, y = machine.y, z = machine.z }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest outside the machine")

  IDEAL.enterRoom()
  IDEAL.placeTunnel()
  local second = IDEAL.placeTunnel()

  IDEAL.pushIngot(second)
  IDEAL.leaveRoom()

  local found = IDEAL.chestCount(chest, "minecraft:iron_ingot")
  assert(found == 1, "the second blank tunnel did not claim the first free side, found " .. found)
end)
