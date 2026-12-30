minecheck.runScript("chainTunnelFrogportHelpers.lua")

IDEAL.unitTest(function()
  local scene = CHAIN_FROGPORT.setup("inside")

  IDEAL.unforceload()
  IDEAL.setSpawnChunkRadius(0)
  assert(
    CHAIN_FROGPORT.waitForOverworldUnloaded(scene.outsideConveyor),
    "the overworld machine chunk did not unload"
  )
  assert(
    CHAIN_FROGPORT.waitForRoomLoaded(scene),
    "the room chunk should stay loaded while sending inside -> outside"
  )

  CHAIN_FROGPORT.insertPackage(
    scene.insideFrogport,
    scene.roomDim,
    "outside"
  )

  IDEAL.step(120)
  IDEAL.resume()
  assert(
    not CHAIN_FROGPORT.hasPackage(
      scene.outsideFrogport,
      "minecraft:overworld"
    ),
    "the outside frogport caught a package while its chunk was unloaded"
  )

  IDEAL.leaveRoom()
  assert(
    CHAIN_FROGPORT.waitForPackage(
      scene.outsideFrogport,
      "minecraft:overworld",
      35
    ),
    "a frogport package did not arrive after the overworld chunk loaded: "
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
  )
  IDEAL.setSpawnChunkRadius(2)
  CHAIN_FROGPORT.cleanup(scene)
end)
