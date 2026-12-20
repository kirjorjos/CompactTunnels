IDEAL.unitTest(function()
  local y = IDEAL.stageY or IDEAL.surface()
  local target = { x = 1, y = y, z = 1 }

  assert(IDEAL.blockId(target) == "minecraft:air", "the target is not air to start with")

  minecheck.client.keyPress("3")
  assert(IDEAL.aim(target.x + 0.5, target.y - 0.5, target.z + 0.5), "could not aim at the ground")
  minecheck.client.mousePress(1)
  minecheck.wait(1)

  assert(
    IDEAL.blockId(target) == "minecraft:air",
    "a tunnel was placed outside a compact dimension: " .. tostring(IDEAL.blockId(target))
  )
end)
