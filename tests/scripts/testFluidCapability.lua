IDEAL.unitTest(function()
  IDEAL.give(
    3,
    'mekanism:basic_fluid_tank[mekanism:side_config={config:{fluids:{side:{front:"input",back:"input",left:"input",right:"input",top:"input",bottom:"input"},eject:false}}}]'
  )

  local y = IDEAL.stageY or IDEAL.surface()
  local outside = { x = 0, y = y, z = -3 }

  IDEAL.placeOnGround("4", outside)
  assert(
    IDEAL.waitForBlock(outside, "mekanism:basic_fluid_tank", 30),
    "the tank outside the machine"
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

  local pipe = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  local tank = { x = pipe.x, y = pipe.y + 1, z = pipe.z }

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

  IDEAL.give(5, "mekanism:basic_mechanical_pipe")
  IDEAL.placeOnGround("6", pipe)
  assert(IDEAL.waitForBlock(pipe, "mekanism:basic_mechanical_pipe", 30), "the pipe against the tunnel")
  IDEAL.cmd(string.format(
    "data merge block %d %d %d {connection:[I;%d,%d,%d,%d,%d,%d]}",
    pipe.x, pipe.y, pipe.z,
    connection[1], connection[2], connection[3], connection[4], connection[5], connection[6]
  ))

  IDEAL.give(
    7,
    'mekanism:basic_fluid_tank[mekanism:side_config={config:{fluids:{side:{front:"input",back:"output",left:"output",right:"output",top:"output",bottom:"output"},eject:true}}}]'
  )
  IDEAL.placeOnGround("8", tank)
  assert(IDEAL.waitForBlock(tank, "mekanism:basic_fluid_tank", 30), "the tank above the pipe")

  IDEAL.give(8, "minecraft:water_bucket")
  minecheck.client.keyPress("9")
  assert(IDEAL.aim(tank.x + 0.5, tank.y + 0.5, tank.z + 0.5), "could not aim at the room's tank")
  minecheck.client.mousePress(1)
  IDEAL.closeScreen()

  local roomData = IDEAL.blockData(tank, IDEAL.dimension())
  assert(roomData ~= nil, "the room tank was not readable")

  IDEAL.step(200)
  IDEAL.resume()

  IDEAL.leaveRoom()

  local stored = IDEAL.fluidStored(outside, "minecraft:water")
  assert(stored ~= nil, "the tank outside the machine was not readable")
  assert(stored > 0, "no water crossed the tunnel, stored " .. stored)
end)
