IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()

  IDEAL.cmd("gamemode survival @s")
  minecheck.wait(1)
  IDEAL.cmd("item replace entity @s hotbar.8 with compacttunnels:capability_tunnel 2")
  minecheck.wait(1)

  local tunnel = IDEAL.placeTunnel("9")
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel did not claim north"
  )

  local hotbar = IDEAL.hotbar()
  local stack = hotbar[9]
  assert(
    stack ~= nil
      and stack.empty == false
      and stack.id == "compacttunnels:capability_tunnel"
      and stack.count == 1,
    "survival placement did not consume exactly one tunnel item"
  )
end)
