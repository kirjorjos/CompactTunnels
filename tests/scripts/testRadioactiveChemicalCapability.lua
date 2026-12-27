IDEAL.unitTest(function()
  IDEAL.give(
    3,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )

  local y = IDEAL.stageY or IDEAL.surface()
  local outside = { x = 0, y = y, z = -3 }

  IDEAL.placeOnGround("4", outside)
  assert(
    IDEAL.waitForBlock(outside, "mekanism:basic_chemical_tank", 30),
    "the chemical tank outside the machine"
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

  local tube = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  local tank = { x = tube.x, y = tube.y + 1, z = tube.z }

  local connection = { 3, 2, 3, 3, 3, 3 }
  if inward.x == -1 then
    connection = { 3, 2, 3, 3, 0, 3 }
  elseif inward.x == 1 then
    connection = { 3, 2, 3, 3, 3, 0 }
  elseif inward.z == 1 then
    connection = { 3, 2, 0, 3, 3, 3 }
  elseif inward.z == -1 then
    connection = { 3, 2, 3, 0, 3, 3 }
  end

  IDEAL.give(5, "mekanism:basic_pressurized_tube")
  IDEAL.placeOnGround("6", tube)
  assert(
    IDEAL.waitForBlock(tube, "mekanism:basic_pressurized_tube", 30),
    "the pressurized tube against the tunnel"
  )
  IDEAL.cmd(string.format(
    "data merge block %d %d %d {connection:[I;%d,%d,%d,%d,%d,%d]}",
    tube.x, tube.y, tube.z,
    connection[1], connection[2], connection[3], connection[4], connection[5], connection[6]
  ))

  IDEAL.give(
    7,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("8", tank)
  assert(
    IDEAL.waitForBlock(tank, "mekanism:basic_chemical_tank", 30),
    "the chemical tank above the pressurized tube"
  )
  IDEAL.fillChemicalTank(tank, "mekanism:polonium", 1000)
  IDEAL.step(20)
  IDEAL.resume()

  IDEAL.setAllowRadioactiveChemicals(false)
  IDEAL.step(200)
  IDEAL.resume()

  IDEAL.leaveRoom()

  local blocked = IDEAL.chemicalStored(outside, "mekanism:polonium")
  assert(blocked ~= nil, "the chemical tank outside the machine was not readable")
  assert(
    blocked == 0,
    "radioactive polonium crossed the tunnel while disallowed, stored " .. blocked
  )

  IDEAL.fillChemicalTank(outside, "mekanism:polonium", 1)
  local prefill = IDEAL.chemicalStored(outside, "mekanism:polonium")
  assert(prefill == 1, "prefill failed, stored " .. tostring(prefill))
  IDEAL.enterRoom()
  IDEAL.setAllowRadioactiveChemicals(true)
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", tube.x, tube.y, tube.z))
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", tank.x, tank.y, tank.z))
  minecheck.wait(1)
  IDEAL.give(5, "mekanism:basic_pressurized_tube")
  IDEAL.placeOnGround("6", tube)
  assert(
    IDEAL.waitForBlock(tube, "mekanism:basic_pressurized_tube", 30),
    "the pressurized tube against the tunnel"
  )
  IDEAL.cmd(string.format(
    "data merge block %d %d %d {connection:[I;%d,%d,%d,%d,%d,%d]}",
    tube.x, tube.y, tube.z,
    connection[1], connection[2], connection[3], connection[4], connection[5], connection[6]
  ))
  IDEAL.give(
    7,
    'mekanism:basic_chemical_tank[mekanism:side_config={config:{chemicals:{side:{front:"output",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("8", tank)
  assert(
    IDEAL.waitForBlock(tank, "mekanism:basic_chemical_tank", 30),
    "the radioactive source tank inside the room"
  )
  IDEAL.fillChemicalTank(tank, "mekanism:polonium", 1000)

  local crossed = nil
  for _ = 1, 20 do
    IDEAL.step(20)
    IDEAL.resume()
    local stored = IDEAL.chemicalStored(outside, "mekanism:polonium", "minecraft:overworld")
    if stored ~= nil then
      crossed = stored
    end
    if crossed ~= nil and crossed > 1 then
      break
    end
  end

  IDEAL.leaveRoom()

  assert(crossed ~= nil, "the chemical tank outside the machine was not readable")
  assert(
    crossed > 1,
    "radioactive polonium did not cross the tunnel while allowed, stored " .. tostring(crossed)
  )
end)
