IDEAL.unitTest(function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel did not claim north"
  )

  local inward = IDEAL.inward(tunnel)
  local chest = { x = tunnel.x + inward.x, y = tunnel.y, z = tunnel.z + inward.z }
  IDEAL.cmd(string.format("setblock %d %d %d minecraft:chest", chest.x, chest.y, chest.z))
  assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest inside the room")

  local hopper = { x = machine.x, y = machine.y, z = machine.z - 1 }
  IDEAL.cmd(string.format(
    'execute in minecraft:overworld run setblock %d %d %d minecraft:hopper[facing=south]{Items:[{Slot:0b,id:"minecraft:iron_ingot",count:1}]}',
    hopper.x,
    hopper.y,
    hopper.z
  ))
  minecheck.wait(2)
  IDEAL.step(40)
  IDEAL.resume()

  local found = IDEAL.chestCountHere(chest, "minecraft:iron_ingot")
  assert(found == 1, "the ingot did not enter the room chest through the machine face, found " .. found)
end)
