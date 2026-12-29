local function screenClass()
  local screen = minecheck.client.getScreen()
  return screen and tostring(screen.class) or "nil"
end

local function ftbScreenOpen()
  return screenClass() == "ScreenWrapper"
end

local previousTemplate = IDEAL.roomTemplate
local previousWallSearchRadius = IDEAL.wallSearchRadius
IDEAL.roomTemplate = "compactmachines:soaryn"
IDEAL.wallSearchRadius = 26

local ok, err = pcall(IDEAL.unitTest, function()
  local machine = IDEAL.placeMachine()
  IDEAL.forceload()
  IDEAL.enterRoom()

  if IDEAL.half ~= "dedicated" then
    IDEAL.cmd("ftbteams party create Dev")
  end
  IDEAL.cmd("ftbteams party settings ftbteams:color blue")
  IDEAL.cmd("ftbchunks claim")
  minecheck.wait(2)
  assert(
    minecheck.isModLoaded("ftbchunks"),
    "FTB Chunks is not loaded in the dev runtime"
  )

  minecheck.client.keyPress("m")
  assert(
    minecheck.waitFor(ftbScreenOpen, 15),
    "the FTB Chunks large map did not open"
  )

  minecheck.client.keyPress("c")
  minecheck.wait(2)
  assert(ftbScreenOpen(), "the FTB Chunks chunk screen did not open")

  minecheck.wait(4)

  local tooltipX, tooltipY = 213, 118
  assert(
    minecheck.client.moveMouse(tooltipX, tooltipY),
    "could not move the cursor over the FTB Chunks map"
  )
  minecheck.wait(1)
  IDEAL.step(10)
  local shot = IDEAL.shot("ftbc-chunks-screen-hover")
  assert(shot ~= nil, "the capture failed")
  minecheck.log("captured " .. tostring(shot.path))

  IDEAL.resume()
  IDEAL.cmd("ftbchunks unclaim_all")
  minecheck.wait(1)
end)

IDEAL.roomTemplate = previousTemplate
IDEAL.wallSearchRadius = previousWallSearchRadius
if not ok then
  error(err, 0)
end
