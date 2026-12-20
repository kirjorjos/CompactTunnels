IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()

  local chest = { x = machine.x, y = machine.y, z = machine.z - 1 }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the first chest outside the machine")

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  IDEAL.pushIngot(tunnel)

  IDEAL.cmd(string.format(
    'execute in minecraft:overworld run setblock %d %d %d minecraft:chest[facing=east]{Items:[{Slot:0b,id:"minecraft:diamond",count:1}]}',
    chest.x,
    chest.y,
    chest.z
  ))
  minecheck.wait(2)
  IDEAL.pushIngot(tunnel)

  IDEAL.leaveRoom()
  IDEAL.toNear(chest)
  assert(
    minecheck.client.openScreen("chest", chest, 30),
    "the replacement chest did not open, found " .. tostring(IDEAL.blockId(chest))
  )
  local found = 0
  local marker = 0
  for slot = 0, minecheck.client.slotCount() - 1 do
    local stack = minecheck.client.getSlot(slot)
    if stack.empty == false then
      if stack.id == "minecraft:iron_ingot" then
        found = found + stack.count
      elseif stack.id == "minecraft:diamond" then
        marker = marker + stack.count
      end
    end
  end
  IDEAL.closeScreen()
  assert(
    marker == 1,
    "the outside chest was not replaced with the marker chest, marker=" .. marker
  )
  assert(
    found == 1,
    "the replacement chest did not receive the second ingot: iron="
      .. found
      .. ", marker="
      .. marker
  )
end)
