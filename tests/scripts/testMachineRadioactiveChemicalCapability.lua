IDEAL.unitTest(function()
  local y = IDEAL.stageY or IDEAL.surface()
  local tube = { x = 0, y = y, z = -3 }
  local sink = { x = 0, y = y + 1, z = -3 }

  IDEAL.give(3, "mekanism:basic_pressurized_tube")
  IDEAL.placeOnGround("4", tube)
  assert(
    IDEAL.waitForBlock(tube, "mekanism:basic_pressurized_tube", 30),
    "the pressurized tube outside the machine"
  )
  IDEAL.cmd(string.format(
    "data merge block %d %d %d {connection:[I;3,1,3,2,3,3]}",
    tube.x,
    tube.y,
    tube.z
  ))

  IDEAL.give(
    5,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )
  IDEAL.cmd(string.format("tp @s %.1f %d %.1f 180 0", tube.x + 0.5, tube.y, tube.z + 1.5))
  minecheck.wait(1)
  IDEAL.placeOnGround("6", sink)
  assert(
    IDEAL.waitForBlock(sink, "mekanism:basic_chemical_tank", 30),
    "the receiving chemical tank above the tube"
  )

  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel did not claim north"
  )

  local inward = IDEAL.inward(tunnel)
  local source = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  IDEAL.give(
    7,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("8", source)
  assert(
    IDEAL.waitForBlock(source, "mekanism:basic_chemical_tank", 30),
    "the source chemical tank inside the room"
  )
  IDEAL.fillChemicalTank(source, "mekanism:polonium", 1000)
  IDEAL.step(20)
  IDEAL.resume()

  IDEAL.setAllowRadioactiveChemicals(false)
  IDEAL.step(200)
  IDEAL.resume()

  IDEAL.leaveRoom()

  local blocked = IDEAL.chemicalStored(sink, "mekanism:polonium")
  assert(blocked ~= nil, "the receiving chemical tank was not readable")
  assert(
    blocked == 0,
    "radioactive polonium crossed the machine face while disallowed, stored " .. blocked
  )

  IDEAL.fillChemicalTank(sink, "mekanism:polonium", 1)
  IDEAL.enterRoom()
  IDEAL.setAllowRadioactiveChemicals(true)
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", source.x, source.y, source.z))
  minecheck.wait(1)
  IDEAL.give(
    7,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("8", source)
  assert(
    IDEAL.waitForBlock(source, "mekanism:basic_chemical_tank", 30),
    "the radioactive source tank inside the room"
  )
  IDEAL.fillChemicalTank(source, "mekanism:polonium", 1000)
  IDEAL.step(200)
  IDEAL.resume()

  IDEAL.leaveRoom()

  local crossed = IDEAL.chemicalStored(sink, "mekanism:polonium")
  assert(crossed ~= nil, "the receiving chemical tank was not readable")
  assert(
    crossed > 1,
    "radioactive polonium did not cross the machine face while allowed, stored " .. crossed
  )
end)
