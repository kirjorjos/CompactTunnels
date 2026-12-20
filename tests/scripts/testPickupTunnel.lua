IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.give(8, 'compacttunnels:capability_tunnel[compacttunnels:side="west"]')

  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel("9")
  assert(
    IDEAL.matchesBlock(tunnel, "compacttunnels:capability_tunnel[side=west]"),
    "the tunnel did not start on the west side"
  )

  IDEAL.cmd("item replace entity @s hotbar.2 with minecraft:air")
  IDEAL.cmd("item replace entity @s hotbar.8 with minecraft:air")
  minecheck.wait(1)
  minecheck.client.keyPress("5")
  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "could not look at the tunnel")

  local clicked = false
  local held = minecheck.client.press("key.sneak", function()
    if not clicked then
      clicked = true
      minecheck.client.mousePress(0)
      return false
    end
    return true
  end)
  assert(held.pressed, "could not hold sneak for the pickup click")
  minecheck.wait(2)

  assert(
    IDEAL.wallIds[IDEAL.blockId(tunnel) or ""] == true,
    "the wall was not restored after picking the tunnel up, found " .. tostring(IDEAL.blockId(tunnel))
  )
  local hotbar = IDEAL.hotbar()
  local pickedSlot = nil
  for index, stack in ipairs(hotbar) do
    if stack.empty == false and stack.id == "compacttunnels:capability_tunnel" then
      assert(pickedSlot == nil, "pickup left more than one tunnel stack in the hotbar")
      assert(stack.count == 1, "the picked tunnel stack has the wrong count")
      pickedSlot = index
    end
  end
  if pickedSlot == nil then
    local dump = {}
    for index, stack in ipairs(hotbar) do
      if stack.empty == false then
        dump[#dump + 1] = index .. ":" .. tostring(stack.id) .. "x" .. tostring(stack.count)
      end
    end
    error("the picked tunnel did not land in the hotbar: " .. table.concat(dump, ","))
  end

  local replacementWall = IDEAL.wallAtFeet()
  assert(replacementWall ~= nil, "no room wall to place the picked tunnel in")
  IDEAL.placeTunnelAt(replacementWall, tostring(pickedSlot))
  assert(
    IDEAL.matchesBlock(replacementWall, "compacttunnels:capability_tunnel[side=west]"),
    "the picked tunnel lost its west side"
  )
end)
