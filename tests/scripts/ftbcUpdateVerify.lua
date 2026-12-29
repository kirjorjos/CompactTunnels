minecheck.runScript("idealState.lua")
minecheck.runScript("ftbcUpdateHelpers.lua")

local function screenClass()
  local screen = minecheck.client.getScreen()
  return screen and tostring(screen.class) or "nil"
end

local function ftbScreenOpen()
  return screenClass() == "ScreenWrapper"
end

local failure = nil
local ok, err = pcall(function()
  FTBC_UPDATE.dismissLoadingScreen()

  minecheck.expect(
    minecheck.isModLoaded("compacttunnels"),
    "CompactTunnels is installed during the verification boot"
  )
  minecheck.expect(
    minecheck.isModLoaded("ftbchunks"),
    "FTB Chunks is loaded during the verification boot"
  )

  local legacy = FTBC_UPDATE.savedCounts()
  assert(legacy ~= nil, "saved legacy FTB Chunks team data is missing before joining")
  minecheck.expect(
    legacy.chunks == FTBC_UPDATE.expectedChunks,
    string.format(
      "before join the save still has %d individually claimed room chunks (expected %d)",
      legacy.chunks,
      FTBC_UPDATE.expectedChunks
    )
  )
  minecheck.expect(
    legacy.force_loaded_true == FTBC_UPDATE.expectedChunks,
    string.format(
      "before join the save still has %d force-loaded room chunks (expected %d)",
      legacy.force_loaded_true,
      FTBC_UPDATE.expectedChunks
    )
  )

  assert(
    minecheck.client.worldExists(FTBC_UPDATE.world),
    "the seeded update-path world does not exist"
  )
  minecheck.client.joinLocalWorld(FTBC_UPDATE.world, 1)
  minecheck.wait(1)
  if minecheck.client.clickGui("I know what I'm doing!", 0, 0) then
    minecheck.wait(1)
  end
  assert(
    minecheck.waitFor(minecheck.client.isInWorld, 300),
    "did not join the seeded update-path world"
  )
  minecheck.wait(2)

  IDEAL.half = "integrated"
  IDEAL.roomTemplate = FTBC_UPDATE.roomTemplate
  IDEAL.wallSearchRadius = 12
  IDEAL.stageY = IDEAL.surface()
  assert(IDEAL.stageY ~= nil, "the stage column is not loaded after joining")
  if not IDEAL.inRoom() then
    IDEAL.enterRoom()
  end
  assert(minecheck.waitFor(IDEAL.roomLoaded, 60), "the seeded room chunks did not load")
  minecheck.wait(3)

  local expectedSize = FTBC_UPDATE.expectedChunks
  local initial = FTBC_UPDATE.groupInfo()
  FTBC_UPDATE.checkGroupInfo("after update join", initial, {
    chunks = expectedSize,
    claimed = expectedSize,
    loaded = expectedSize,
    team_claim_cost = 1,
    team_force_cost = 1,
    team_claimed_chunks = expectedSize,
    team_force_chunks = expectedSize,
    display_w = 23,
    display_d = 23,
  })

  local player = minecheck.client.getPlayer()
  assert(player ~= nil, "no player in the room for map capture")
  local cx, cz = FTBC_UPDATE.assertCenterChunk(player, "update verify")
  local ay = math.floor(player.pos.y)
  local cornerX = (cx - 1) * 16 + 8
  local cornerZ = (cz - 1) * 16 + 8
  local oppositeX = (cx + 1) * 16 + 8
  local oppositeZ = (cz + 1) * 16 + 8

  minecheck.client.keyPress("m")
  assert(
    minecheck.waitFor(ftbScreenOpen, 15),
    "the FTB Chunks large map did not open after joining the seeded world"
  )
  minecheck.client.keyPress("c")
  minecheck.wait(2)
  assert(ftbScreenOpen(), "the FTB Chunks chunk screen did not open")
  minecheck.wait(4)
  local shot = IDEAL.shot("ftbc-chunks-update-path")
  assert(shot ~= nil, "the update-path map capture failed")
  minecheck.log("captured " .. tostring(shot.path))
  IDEAL.closeScreen()

  FTBC_UPDATE.runAtChunk(cornerX, ay, cornerZ, "ftbchunks unload")
  minecheck.wait(2)
  FTBC_UPDATE.checkGroupInfo("after corner unload", FTBC_UPDATE.groupInfo(), {
    chunks = expectedSize,
    claimed = expectedSize,
    loaded = 0,
    team_claim_cost = 1,
    team_force_cost = 0,
    team_claimed_chunks = expectedSize,
    team_force_chunks = 0,
  })

  FTBC_UPDATE.runAtChunk(oppositeX, ay, oppositeZ, "ftbchunks load")
  minecheck.wait(2)
  FTBC_UPDATE.checkGroupInfo("after opposite corner load", FTBC_UPDATE.groupInfo(), {
    chunks = expectedSize,
    claimed = expectedSize,
    loaded = expectedSize,
    team_claim_cost = 1,
    team_force_cost = 1,
    team_claimed_chunks = expectedSize,
    team_force_chunks = expectedSize,
  })

  FTBC_UPDATE.runAtChunk(cornerX, ay, cornerZ, "ftbchunks unclaim")
  minecheck.wait(2)
  FTBC_UPDATE.checkGroupInfo("after corner unclaim", FTBC_UPDATE.groupInfo(), {
    chunks = expectedSize,
    claimed = 0,
    loaded = 0,
    team_claim_cost = 0,
    team_force_cost = 0,
    team_claimed_chunks = 0,
    team_force_chunks = 0,
  })

  FTBC_UPDATE.runAtChunk(oppositeX, ay, oppositeZ, "ftbchunks claim")
  minecheck.wait(2)
  FTBC_UPDATE.checkGroupInfo("after opposite corner claim", FTBC_UPDATE.groupInfo(), {
    chunks = expectedSize,
    claimed = expectedSize,
    loaded = 0,
    team_claim_cost = 1,
    team_force_cost = 0,
    team_claimed_chunks = expectedSize,
    team_force_chunks = 0,
  })

  FTBC_UPDATE.runAtChunk(oppositeX, ay, oppositeZ, "ftbchunks load")
  minecheck.wait(2)
  FTBC_UPDATE.checkGroupInfo("after group reload", FTBC_UPDATE.groupInfo(), {
    chunks = expectedSize,
    claimed = expectedSize,
    loaded = expectedSize,
    team_claim_cost = 1,
    team_force_cost = 1,
    team_claimed_chunks = expectedSize,
    team_force_chunks = expectedSize,
  })

  IDEAL.leaveRoom()
  IDEAL.toStage()
  minecheck.wait(1)
  IDEAL.leaveWorld()
end)

if not ok then
  failure = tostring(err)
  minecheck.log("update verify failed: " .. failure, "error")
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
