IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()

  local sides = { "north", "east", "south", "west", "up", "down" }
  local tunnels = {}
  for index, side in ipairs(sides) do
    local wall = IDEAL.placeTunnel()
    tunnels[index] = wall
    assert(
      IDEAL.matchesBlock(
        wall,
        "compacttunnels:capability_tunnel[side=" .. side .. "]"
      ),
      "tunnel " .. index .. " did not claim the " .. side .. " side"
    )
  end

  local anotherWall = IDEAL.wallAtFeet()
  assert(anotherWall ~= nil, "no spare room wall to try a seventh tunnel in")
  minecheck.client.keyPress("3")
  assert(IDEAL.aim(anotherWall.x + 0.5, anotherWall.y + 0.5, anotherWall.z + 0.5), "could not aim at the spare wall")
  minecheck.client.mousePress(1)
  minecheck.wait(2)

  assert(
    IDEAL.wallIds[IDEAL.blockId(anotherWall) or ""] == true,
    "a seventh tunnel was placed although every side was already claimed: " .. tostring(IDEAL.blockId(anotherWall))
  )
  assert(
    IDEAL.matchesBlock(tunnels[1], "compacttunnels:capability_tunnel[side=north]"),
    "the first tunnel changed side after a refused placement"
  )
end)
