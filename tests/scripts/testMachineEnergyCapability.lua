IDEAL.unitTest(function()
  IDEAL.give(
    3,
    'mekanism:basic_energy_cube[mekanism:energy={energy_containers:[1000000]},mekanism:side_config={config:{energy:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  local y = IDEAL.stageY or IDEAL.surface()
  local source = { x = 0, y = y, z = -3 }
  IDEAL.placeOnGround("4", source)
  assert(
    IDEAL.waitForBlock(source, "mekanism:basic_energy_cube", 30),
    "the source energy cube outside the machine"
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
  local sink = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  IDEAL.give(
    5,
    'mekanism:basic_energy_cube[mekanism:side_config={config:{energy:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )
  IDEAL.placeOnGround("6", sink)
  assert(
    IDEAL.waitForBlock(sink, "mekanism:basic_energy_cube", 30),
    "the receiving energy cube inside the room"
  )

  IDEAL.step(60)
  IDEAL.resume()

  local stored = IDEAL.energyStored(sink, IDEAL.dimension())
  assert(stored ~= nil, "the receiving energy cube was not readable")
  assert(stored > 0, "no energy crossed the machine face into the room cube")
end)
