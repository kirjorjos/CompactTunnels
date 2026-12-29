minecheck.runScript("idealState.lua")
minecheck.runScript("ftbcUpdateHelpers.lua")

local failure = nil
local ok, err = pcall(function()
  FTBC_UPDATE.dismissLoadingScreen()

  minecheck.expect(
    not minecheck.isModLoaded("compacttunnels"),
    "CompactTunnels is absent during the legacy seed boot"
  )
  minecheck.expect(
    minecheck.isModLoaded("ftbchunks"),
    "FTB Chunks is loaded during the legacy seed boot"
  )
  assert(
    not minecheck.isModLoaded("compacttunnels"),
    "the legacy seed descriptor still contains CompactTunnels"
  )

  if minecheck.client.worldExists(FTBC_UPDATE.world) then
    assert(
      minecheck.client.deleteWorld(FTBC_UPDATE.world),
      "could not delete the previous update-path world"
    )
  end
  assert(
    minecheck.client.createWorld({
      name = FTBC_UPDATE.world,
      gamemode = "creative",
      difficulty = "normal",
      allowCheats = true,
      structures = false,
      mobSpawning = false,
      seed = 0,
      datapacks = { "mod/compactmachines:data/compactmachines/datapacks/basic_templates" },
    }),
    "could not create the update-path world"
  )
  assert(
    minecheck.waitFor(minecheck.client.worldGenSettled, 180),
    "the update-path world never finished generating"
  )

  IDEAL.half = "integrated"
  IDEAL.roomTemplate = FTBC_UPDATE.roomTemplate
  IDEAL.wallSearchRadius = 12
  IDEAL.setup("ftbc legacy seed")
  IDEAL.placeMachine()
  IDEAL.enterRoom()

  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player in the multi-chunk room")
  local cx, cz = FTBC_UPDATE.assertCenterChunk(player, "legacy seed")
  local ay = math.floor(player.pos.y)

  IDEAL.cmd("ftbteams party create Dev")
  IDEAL.cmd("ftbteams party settings ftbteams:color blue")
  minecheck.wait(1)

  FTBC_UPDATE.forEachRoomChunk(cx, cz, function(_, _, ax, az)
    FTBC_UPDATE.runAtChunk(ax, ay, az, "ftbchunks claim")
    minecheck.wait(0.5)
  end)
  minecheck.wait(2)

  FTBC_UPDATE.forEachRoomChunk(cx, cz, function(_, _, ax, az)
    FTBC_UPDATE.runAtChunk(ax, ay, az, "ftbchunks load")
    minecheck.wait(0.5)
  end)
  minecheck.wait(2)

  IDEAL.cmd("save-all")
  minecheck.wait(1)
  IDEAL.leaveRoom()
  IDEAL.toStage()
  minecheck.wait(1)
  IDEAL.leaveWorld()

  local saved = FTBC_UPDATE.waitForSavedCounts(FTBC_UPDATE.expectedChunks, 60)
  assert(saved ~= nil, "FTB Chunks team data was not written to the seeded world")
  minecheck.expect(
    saved.chunks == FTBC_UPDATE.expectedChunks,
    string.format(
      "legacy save has %d claimed room chunks (expected %d)",
      saved.chunks,
      FTBC_UPDATE.expectedChunks
    )
  )
  minecheck.expect(
    saved.force_loaded_true == FTBC_UPDATE.expectedChunks,
    string.format(
      "legacy save has %d force-loaded room chunks (expected %d)",
      saved.force_loaded_true,
      FTBC_UPDATE.expectedChunks
    )
  )
  minecheck.log(
    string.format(
      "seeded legacy FTB Chunks data: claimed=%d forceLoaded=%d",
      saved.chunks,
      saved.force_loaded_true
    )
  )
  minecheck.expect(true, "seeded the multi-chunk room with legacy FTB Chunks claims")
end)

if not ok then
  failure = tostring(err)
  minecheck.log("update seed failed: " .. failure, "error")
end

pcall(function()
  if minecheck.client.isInWorld() then
    minecheck.client.disconnect(60)
  end
end)

if failure then
  minecheck.fail(failure)
end

minecheck.client.quit()
