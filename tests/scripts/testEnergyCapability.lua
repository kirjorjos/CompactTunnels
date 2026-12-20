IDEAL.unitTest(function()
  IDEAL.give(
    3,
    'mekanism:basic_energy_cube[mekanism:side_config={config:{energy:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )

  local y = IDEAL.stageY or IDEAL.surface()
  local outside = { x = 0, y = y, z = -3 }

  IDEAL.placeOnGround("4", outside)
  assert(
    IDEAL.waitForBlock(outside, "mekanism:basic_energy_cube", 30),
    "the battery outside the machine"
  )

  IDEAL.placeMachine()
  IDEAL.forceload()

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  local player = minecheck.client.getPlayer()
  local inward = { x = 0, z = 0 }
  if math.abs(player.pos.x - tunnel.x) >= math.abs(player.pos.z - tunnel.z) then
    inward.x = player.pos.x > tunnel.x and 1 or -1
  else
    inward.z = player.pos.z > tunnel.z and 1 or -1
  end

  local source = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }

  IDEAL.give(
    4,
    'mekanism:basic_energy_cube[mekanism:energy={energy_containers:[1000000]},mekanism:side_config={config:{energy:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("5", source)
  assert(
    IDEAL.waitForBlock(source, "mekanism:basic_energy_cube", 30),
    "the charged energy cube against the tunnel"
  )

  local charge = IDEAL.energyStored(source, IDEAL.dimension())
  assert(charge ~= nil, "the source cube was not readable")
  assert(charge >= 0, "the source cube read a negative charge, stored " .. charge)

  IDEAL.step(60)
  IDEAL.resume()

  IDEAL.leaveRoom()

  local stored = IDEAL.energyStored(outside)
  assert(stored ~= nil, "the battery outside was not readable")
  assert(stored > 0, "no energy crossed the tunnel, stored " .. stored)
end)
