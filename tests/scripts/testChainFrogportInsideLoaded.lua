minecheck.runScript("chainTunnelFrogportHelpers.lua")

IDEAL.unitTest(function()
  local scene = CHAIN_FROGPORT.setup("inside")

  assert(
    CHAIN_FROGPORT.waitForOverworldLoaded(scene.outsideConveyor),
    "the overworld machine chunk should stay loaded for the loaded case"
  )
  assert(
    CHAIN_FROGPORT.waitForRoomLoaded(scene),
    "the room chunk should stay loaded for the loaded case"
  )

  CHAIN_FROGPORT.insertPackage(
    scene.insideFrogport,
    scene.roomDim,
    "outside"
  )

  assert(
    CHAIN_FROGPORT.waitForPackage(
      scene.outsideFrogport,
      "minecraft:overworld",
      35
    ),
    "a frogport package did not travel inside -> outside while loaded: "
      .. CHAIN_FROGPORT.describeFrogport(
        "inside",
        scene.insideFrogport,
        scene.roomDim
      )
      .. " | "
      .. CHAIN_FROGPORT.describeFrogport(
        "outside",
        scene.outsideFrogport,
        "minecraft:overworld"
      )
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor(
        "insideConveyor",
        scene.insideConveyor,
        scene.roomDim
      )
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor(
        "outsideConveyor",
        scene.outsideConveyor,
        "minecraft:overworld"
      )
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor("tunnel", scene.wall, scene.roomDim)
  )
  CHAIN_FROGPORT.cleanup(scene)
end)
