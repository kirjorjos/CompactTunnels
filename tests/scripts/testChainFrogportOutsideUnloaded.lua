minecheck.runScript("chainTunnelFrogportHelpers.lua")

IDEAL.unitTest(function()
  local scene = CHAIN_FROGPORT.setup("outside")

  IDEAL.leaveRoom()
  assert(
    CHAIN_FROGPORT.waitForRoomUnloaded(scene),
    "the compact room chunk did not unload"
  )
  assert(
    CHAIN_FROGPORT.waitForOverworldLoaded(scene.outsideConveyor),
    "the overworld machine chunk should stay loaded while sending outside -> inside"
  )

  CHAIN_FROGPORT.insertPackage(
    scene.outsideFrogport,
    "minecraft:overworld",
    "inside"
  )

  IDEAL.step(180)
  IDEAL.resume()
  assert(
    not CHAIN_FROGPORT.hasPackage(scene.insideFrogport, scene.roomDim),
    "the inside frogport caught a package while its chunk was unloaded"
  )

  IDEAL.enterRoom()
  local entered = CHAIN_FROGPORT.waitForPackage(
    scene.insideFrogport,
    scene.roomDim,
    35
  )
  assert(
    entered,
    "a frogport package did not arrive after the room chunk loaded: "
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
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor(
        "outsideConveyor",
        scene.outsideConveyor,
        "minecraft:overworld"
      )
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor(
        "insideConveyor",
        scene.insideConveyor,
        scene.roomDim
      )
      .. " | "
      .. CHAIN_FROGPORT.describeConveyor("tunnel", scene.wall, scene.roomDim)
  )
  CHAIN_FROGPORT.cleanup(scene)
end)
