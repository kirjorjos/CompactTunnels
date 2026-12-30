minecheck.runScript("chainTunnelFrogportHelpers.lua")

IDEAL.unitTest(function()
  local scene = CHAIN_FROGPORT.setup("outside")

  assert(
    CHAIN_FROGPORT.waitForOverworldLoaded(scene.outsideConveyor),
    "the overworld machine chunk should stay loaded for the loaded case"
  )
  assert(
    CHAIN_FROGPORT.waitForRoomLoaded(scene),
    "the room chunk should stay loaded for the loaded case"
  )

  CHAIN_FROGPORT.insertPackage(
    scene.outsideFrogport,
    "minecraft:overworld",
    "inside"
  )

  assert(
    CHAIN_FROGPORT.waitForPackage(
      scene.insideFrogport,
      scene.roomDim,
      35
    ),
    "a frogport package did not travel outside -> inside while loaded: "
      .. CHAIN_FROGPORT.describeFrogport(
        "outside",
        scene.outsideFrogport,
        "minecraft:overworld"
      )
      .. " | "
      .. CHAIN_FROGPORT.describeFrogport(
        "inside",
        scene.insideFrogport,
        scene.roomDim
      )
      .. "\n"
      .. CHAIN_FROGPORT.describeConveyor(
        "outsideConveyor",
        scene.outsideConveyor,
        "minecraft:overworld"
      )
      .. "\n"
      .. CHAIN_FROGPORT.describeConveyor(
        "insideConveyor",
        scene.insideConveyor,
        scene.roomDim
      )
      .. "\n"
      .. CHAIN_FROGPORT.describeConveyor(
        "tunnel",
        scene.wall,
        scene.roomDim
      )
  )
  CHAIN_FROGPORT.cleanup(scene)
end)
