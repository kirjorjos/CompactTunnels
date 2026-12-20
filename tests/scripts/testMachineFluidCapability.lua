IDEAL.unitTest(function()
  local y = IDEAL.stageY or IDEAL.surface()
  local pipe = { x = 0, y = y, z = -3 }
  local sourceTank = { x = 0, y = y + 1, z = -3 }

  IDEAL.give(3, "mekanism:basic_mechanical_pipe")
  IDEAL.placeOnGround("4", pipe)
  assert(IDEAL.waitForBlock(pipe, "mekanism:basic_mechanical_pipe", 30), "the pipe outside the machine")
  IDEAL.cmd(string.format(
    "data merge block %d %d %d {connection:[I;3,2,3,0,3,3]}",
    pipe.x,
    pipe.y,
    pipe.z
  ))

  IDEAL.cmd(string.format("tp @s %.1f %d %.1f 180 0", pipe.x + 0.5, pipe.y, pipe.z + 1.5))
  minecheck.wait(1)
  IDEAL.give(
    5,
    'mekanism:basic_fluid_tank[mekanism:side_config={config:{fluids:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"output"},eject:false}}}]'
  )
  IDEAL.placeOnGround("6", sourceTank)
  assert(IDEAL.waitForBlock(sourceTank, "mekanism:basic_fluid_tank", 30), "the tank above the pipe")

  IDEAL.give(8, "minecraft:water_bucket")
  minecheck.client.keyPress("9")
  assert(IDEAL.aim(sourceTank.x + 0.5, sourceTank.y + 0.5, sourceTank.z + 0.5), "could not aim at the outside tank")
  minecheck.client.mousePress(1)
  IDEAL.closeScreen()

  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel did not claim north"
  )

  local inward = IDEAL.inward(tunnel)
  local sink = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  IDEAL.give(
    7,
    'mekanism:basic_fluid_tank[mekanism:side_config={config:{fluids:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )
  IDEAL.placeOnGround("8", sink)
  assert(
    IDEAL.waitForBlock(sink, "mekanism:basic_fluid_tank", 30),
    "the receiving tank inside the room"
  )

  IDEAL.step(200)
  IDEAL.resume()

  local stored = IDEAL.fluidStored(sink, "minecraft:water", IDEAL.dimension())
  assert(stored ~= nil, "the receiving tank was not readable")
  assert(stored > 0, "no water crossed the machine face into the room tank")
end)
