minecheck.runScript("aeHelpers.lua")

IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.give(8, "compacttunnels:ae_tunnel")
  IDEAL.enterRoom()

  local sides = { "north", "east", "south", "west", "up", "down" }
  local tunnels = {}
  for index, side in ipairs(sides) do
    local wall = IDEAL.placeTunnel("9", "compacttunnels:ae_tunnel")
    tunnels[index] = wall
    assert(
      IDEAL.matchesBlock(
        wall,
        "compacttunnels:ae_tunnel[side=" .. side .. "]"
      ),
      "AE tunnel " .. index .. " did not claim the " .. side .. " side"
    )
  end

  local anotherWall = IDEAL.wallAtFeet()
  assert(anotherWall ~= nil, "no spare room wall to try a seventh AE tunnel in")
  minecheck.client.keyPress("9")
  assert(
    IDEAL.aim(anotherWall.x + 0.5, anotherWall.y + 0.5, anotherWall.z + 0.5),
    "could not aim at the spare wall"
  )
  minecheck.client.mousePress(1)
  minecheck.wait(2)

  assert(
    IDEAL.wallIds[IDEAL.blockId(anotherWall) or ""] == true,
    "a seventh AE tunnel was placed although every side was claimed: "
      .. tostring(IDEAL.blockId(anotherWall))
  )
  assert(
    IDEAL.matchesBlock(tunnels[1], "compacttunnels:ae_tunnel[side=north]"),
    "the first AE tunnel changed side after a refused placement"
  )
end)

IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.give(8, 'compacttunnels:ae_tunnel[compacttunnels:side="east"]')

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel("9", "compacttunnels:ae_tunnel")
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:ae_tunnel[side=east]"),
    "the AE tunnel did not start on the carried east side"
  )

  assert(
    IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5),
    "could not look at the AE tunnel before scrolling"
  )
  local cycled = minecheck.client.pressCombination({ "left.control" }, function()
    minecheck.client.scroll(1, 0)
    return true
  end)
  assert(cycled.pressed, "could not hold control for the AE tunnel scroll cycle")
  minecheck.wait(2)
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:ae_tunnel[side=south]"),
    "the AE tunnel did not cycle from east to south on a forward scroll, found "
      .. tostring(IDEAL.blockId(tunnel))
  )

  local roomDimension = IDEAL.dimension()
  local tunnelData = IDEAL.blockData(tunnel, roomDimension)
  assert(tunnelData ~= nil, "could not read the AE tunnel after cycling")
  assert(
    AE.nbt(tunnelData, "room_node") ~= nil or AE.nbt(tunnelData, "outside_node") ~= nil,
    "the AE tunnel lost its grid node data after cycling sides"
  )

  IDEAL.cmd("item replace entity @s hotbar.2 with minecraft:air")
  IDEAL.cmd("item replace entity @s hotbar.8 with minecraft:air")
  minecheck.wait(1)
  minecheck.client.keyPress("5")
  assert(
    IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5),
    "could not look at the AE tunnel for pickup"
  )

  local clicked = false
  local held = minecheck.client.press("key.sneak", function()
    if not clicked then
      clicked = true
      minecheck.client.mousePress(0)
      return false
    end
    return true
  end)
  assert(held.pressed, "could not hold sneak for the AE tunnel pickup click")
  minecheck.wait(2)

  assert(
    IDEAL.wallIds[IDEAL.blockId(tunnel) or ""] == true,
    "the wall was not restored after picking the AE tunnel up, found "
      .. tostring(IDEAL.blockId(tunnel))
  )

  local hotbar = IDEAL.hotbar()
  local pickedSlot = nil
  for index, stack in ipairs(hotbar) do
    if stack.empty == false and stack.id == "compacttunnels:ae_tunnel" then
      assert(pickedSlot == nil, "pickup left more than one AE tunnel stack in the hotbar")
      assert(stack.count == 1, "the picked AE tunnel stack has the wrong count")
      pickedSlot = index
    end
  end
  assert(pickedSlot ~= nil, "the picked AE tunnel did not land in the hotbar")

  local replacementWall = IDEAL.wallAtFeet()
  assert(replacementWall ~= nil, "no room wall to place the picked AE tunnel in")
  IDEAL.placeTunnelAt(replacementWall, tostring(pickedSlot), "compacttunnels:ae_tunnel")
  assert(
    IDEAL.matchesBlock(replacementWall, "compacttunnels:ae_tunnel[side=south]"),
    "the picked AE tunnel lost its cycled south side"
  )
end)
