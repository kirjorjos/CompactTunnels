IDEAL.unitTest(function()
  IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()
  local tunnel = IDEAL.placeTunnel()

  IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", tunnel.x, tunnel.y, tunnel.z))
  IDEAL.step(5)
  IDEAL.resume()

  local restored = minecheck.waitFor(function()
    return IDEAL.wallIds[IDEAL.blockId(tunnel) or ""] == true
  end, 30)
  assert(
    restored,
    "the tunnel's hole was not restored to a wall, found " .. tostring(IDEAL.blockId(tunnel))
  )

  assert(IDEAL.aim(tunnel.x + 0.5, tunnel.y + 0.5, tunnel.z + 0.5), "the restored wall is not there")
end)
