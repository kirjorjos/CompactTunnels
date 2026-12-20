assert(minecheck.client.isInWorld(), "the ideal state is a world, and this is not one")
assert(IDEAL.dimension() == "minecraft:overworld", "left the overworld behind: " .. tostring(IDEAL.dimension()))
assert(IDEAL.inRoom() == false, "a room is still open")

local y = IDEAL.stageY or IDEAL.surface()
assert(y ~= nil, "the stage column is not loaded")

assert(
  minecheck.waitFor(function()
    return minecheck.client.getWorldTime() == 6000
  end, 20),
  "the world clock moved: " .. tostring(minecheck.client.getWorldTime())
)
assert(minecheck.client.getWeather() == "clear", "the weather changed: " .. tostring(minecheck.client.getWeather()))

local player = minecheck.client.getPlayer()
assert(player ~= nil, "no player")
assert(
  math.floor(player.pos.x) == 0 and math.floor(player.pos.z) == 0,
  string.format("the player is off the stage: %.1f, %.1f", player.pos.x, player.pos.z)
)

local strays = 0
for _, entity in ipairs(minecheck.client.findNearbyEntities()) do
  if entity.type ~= "minecraft:player" then
    strays = strays + 1
  end
end
assert(strays == 0, "entities were left behind: " .. strays)

local offender = nil
local clean = minecheck.waitFor(function()
  for x = -4, 4 do
    for z = -6, 4 do
      for level = y, y + 3 do
        local pos = { x = x, y = level, z = z }
        local id = IDEAL.blockId(pos)
        if id == nil then
          offender = string.format("the stage is not loaded at %d %d %d", x, level, z)
          return false
        end
        if id ~= "minecraft:air" then
          offender = string.format("%s was left at %d %d %d", id, x, level, z)
          return false
        end
      end
    end
  end
  return true
end, 30)
assert(clean, offender)

minecheck.expect(true, "ideal state intact")
