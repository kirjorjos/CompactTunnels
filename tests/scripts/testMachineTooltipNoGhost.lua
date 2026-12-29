IDEAL.unitTest(function()
  local path = "config/compacttunnels-client.toml"
  local original = minecheck.files.read(path)
  assert(original ~= nil, "could not read " .. path)
  assert(
    original:find("ghost_block%s*=%s*true") ~= nil,
    "the config did not contain ghost_block = true"
  )

  local loaded = nil
  local restored = false
  local ok, err = pcall(function()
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
    IDEAL.cmd(string.format("setblock %d %d %d minecraft:air", chest.x, chest.y, chest.z))
    IDEAL.cmd(string.format(
      'setblock %d %d %d minecraft:chest{Items:[{Slot:0b,id:"minecraft:iron_ingot",count:1}]}',
      chest.x,
      chest.y,
      chest.z
    ))
    assert(IDEAL.waitForBlock(chest, "minecraft:chest", 30), "the chest inside the room")
    loaded = IDEAL.forceloadRoom(tunnel)

    local changed = original:gsub("ghost_block%s*=%s*true", "ghost_block = false", 1)
    assert(changed ~= original, "could not rewrite ghost_block = false")
    local written, writeErr = minecheck.files.write(path, changed)
    assert(written, "could not write the config: " .. tostring(writeErr))

    assert(
      minecheck.client.waitForConfigReload(30),
      "the client config did not reload"
    )

    IDEAL.leaveRoom()
    IDEAL.cmd(string.format("tp @s %.1f %d %.1f 0 0", machine.x + 0.5, machine.y, machine.z - 2.5))
    minecheck.wait(1)
    assert(
      IDEAL.aim(machine.x + 0.5, machine.y + 0.5, machine.z + 0.5),
      "could not look at the machine from the north"
    )
    IDEAL.step(10)
    assert(IDEAL.shot("tooltip-machine-no-ghost") ~= nil, "the capture failed")
    IDEAL.resume()

    local restoredOk, restoreErr = minecheck.files.write(path, original)
    assert(restoredOk, "could not restore the config: " .. tostring(restoreErr))
    restored = true
  end)

  if not restored then
    minecheck.files.write(path, original)
  end
  local reloaded = minecheck.client.waitForConfigReload(30)
  if loaded ~= nil then
    IDEAL.unforceloadRoom(loaded)
  end
  if not ok then
    error(err, 0)
  end
  assert(reloaded, "the client config did not reload after restoring it")
end)
