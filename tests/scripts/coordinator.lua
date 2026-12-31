local TESTS = {
  "testItemCapability.lua",
  "testFirstFreeSide.lua",
  "testCarriedSide.lua",
  "testAllSides.lua",
  "testPickupTunnel.lua",
  "testSurvivalPlacement.lua",
  "testTunnelNeighborUpdate.lua",
  "testMachineItemCapability.lua",
  "testBreakRestoresWall.lua",
  "testOutsidePlacement.lua",
  "testEmbededTooltip.lua",
  "testUnloadedTooltip.lua",
  "testChestInventoryTooltip.lua",
  "testEmptyTooltip.lua",
  "testNoMachineTooltip.lua",
  "testMachineTooltipConnected.lua",
  "testMachineTooltipDisconnected.lua",
  "testMachineTooltipNoGhost.lua",
  "testFluidCapability.lua",
  "testEnergyCapability.lua",
  "testMachineFluidCapability.lua",
  "testMachineEnergyCapability.lua",
  "testChemicalCapability.lua",
  "testMachineChemicalCapability.lua",
  "testRadioactiveChemicalCapability.lua",
  "testRotationTunnelBridge.lua",
  "testChainTunnelConnection.lua",
  "testChainTunnelVisuals.lua",
  "testChainFrogportInsideLoaded.lua",
  "testChainFrogportOutsideLoaded.lua",
  "testChainFrogportInsideUnloaded.lua",
  "testChainFrogportOutsideUnloaded.lua",
  "testFtbcChunksScreenHover.lua",
  "testAeTunnelUx.lua",
  "testAeGridBridge.lua",
  "testAeP2P.lua",
  "testAeCapabilityTunnel.lua",
  "testAeChannels.lua",
}

local TEST_SECONDS = 300
local VERIFY_SECONDS = 60
local TEST_EXPECTED_SECONDS = 15
local VERIFY_EXPECTED_SECONDS = 3
local PHASE_EXPECTED_SECONDS = {
  ["testUnloadedTooltip.lua"] = 40,
  ["testFluidCapability.lua"] = 30,
  ["testEnergyCapability.lua"] = 20,
  ["testMachineTooltipConnected.lua"] = 20,
  ["testMachineTooltipDisconnected.lua"] = 15,
  ["testMachineTooltipNoGhost.lua"] = 30,
  ["testMachineEnergyCapability.lua"] = 25,
  ["testMachineFluidCapability.lua"] = 30,
  ["testChemicalCapability.lua"] = 30,
  ["testMachineChemicalCapability.lua"] = 30,
  ["testRadioactiveChemicalCapability.lua"] = 60,
  ["testTunnelNeighborUpdate.lua"] = 20,
  ["testPickupTunnel.lua"] = 20,
  ["testSurvivalPlacement.lua"] = 20,
  ["testAllSides.lua"] = 20,
  ["testRotationTunnelBridge.lua"] = 40,
  ["testChainTunnelConnection.lua"] = 110,
  ["testChainTunnelVisuals.lua"] = 90,
  ["testChainFrogportInsideLoaded.lua"] = 90,
  ["testChainFrogportOutsideLoaded.lua"] = 90,
  ["testChainFrogportInsideUnloaded.lua"] = 90,
  ["testChainFrogportOutsideUnloaded.lua"] = 90,
  ["testFtbcChunksScreenHover.lua"] = 30,
  ["testAeTunnelUx.lua"] = 45,
  ["testAeGridBridge.lua"] = 90,
  ["testAeP2P.lua"] = 75,
  ["testAeCapabilityTunnel.lua"] = 100,
  ["testAeChannels.lua"] = 60,
}

local function phaseName(label, name)
  return label .. ": " .. name
end

local function testExpected(name)
  return PHASE_EXPECTED_SECONDS[name] or TEST_EXPECTED_SECONDS
end

local manifestPhases = {}
for _, label in ipairs({ "integrated", "dedicated" }) do
  for _, name in ipairs(TESTS) do
    manifestPhases[#manifestPhases + 1] = {
      name = phaseName(label, name),
      expectedSeconds = testExpected(name),
    }
    manifestPhases[#manifestPhases + 1] = {
      name = phaseName(label, "verifyIdealState after " .. name),
      expectedSeconds = VERIFY_EXPECTED_SECONDS,
    }
  end
end
minecheck.manifest({ phases = manifestPhases })

local function unitTest(label, name)
  minecheck.phase({
    name = phaseName(label, name),
    body = function()
      minecheck.runScript(name)
    end,
    expectedSeconds = testExpected(name),
    timeout = TEST_SECONDS,
  })

  minecheck.phase({
    name = phaseName(label, "verifyIdealState after " .. name),
    body = function()
      minecheck.runScript("verifyIdealState.lua")
    end,
    expectedSeconds = VERIFY_EXPECTED_SECONDS,
    timeout = VERIFY_SECONDS,
  })
end

local function runHalf(label)
  minecheck.log("half: " .. label)
  minecheck.runScript("idealState.lua")
  IDEAL.half = label
  IDEAL.setup(label)

  for _, name in ipairs(TESTS) do
    unitTest(label, name)
  end
end

local failure = nil
local ok, err =
  pcall(function()
    if minecheck.client.clickGui("Proceed to main menu", 0, 0) then
      minecheck.expect(
        minecheck.waitFor(minecheck.client.isOnTitleScreen, 30),
        "dismissed the mod-loading screen"
      )
    end

    if minecheck.client.worldExists("dev_minecheck") then
      assert(minecheck.client.deleteWorld("dev_minecheck"), "could not delete the previous dev world")
    end
    assert(
      minecheck.client.createWorld({
        name = "dev_minecheck",
        gamemode = "creative",
        difficulty = "normal",
        allowCheats = true,
        structures = false,
        mobSpawning = false,
        seed = 0,
        datapacks = { "mod/compactmachines:data/compactmachines/datapacks/basic_templates" },
      }),
      "could not create the dev world"
    )
    assert(
      minecheck.waitFor(minecheck.client.worldGenSettled, 180),
      "the dev world never finished generating"
    )

    runHalf("integrated")

    IDEAL.leaveWorld()
    IDEAL.startDedicatedServer("saves/dev_minecheck")
    runHalf("dedicated")
  end)

if not ok then
  failure = tostring(err)
  minecheck.log("suite stopped: " .. failure, "error")
end

pcall(function()
  if minecheck.client.serverStatus() ~= "stopped" then
    minecheck.client.stopServer(120)
  end
  if minecheck.client.isInWorld() then
    minecheck.client.disconnect(60)
  end
end)

if failure then
  minecheck.fail(failure)
end

minecheck.client.quit()
