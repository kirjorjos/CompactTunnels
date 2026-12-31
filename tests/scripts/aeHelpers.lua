AE = {}

AE.OVERWORLD = "minecraft:overworld"

AE.DIRS = {
  north = { x = 0, y = 0, z = -1 },
  south = { x = 0, y = 0, z = 1 },
  east = { x = 1, y = 0, z = 0 },
  west = { x = -1, y = 0, z = 0 },
  up = { x = 0, y = 1, z = 0 },
  down = { x = 0, y = -1, z = 0 },
}

AE.OPPOSITE = {
  north = "south",
  south = "north",
  east = "west",
  west = "east",
  up = "down",
  down = "up",
}

function AE.offset(pos, side, distance)
  distance = distance or 1
  local delta = AE.DIRS[side]
  assert(delta ~= nil, "unknown direction: " .. tostring(side))
  return {
    x = pos.x + delta.x * distance,
    y = pos.y + delta.y * distance,
    z = pos.z + delta.z * distance,
  }
end

function AE.directionBetween(from, toPos)
  local dx, dy, dz = toPos.x - from.x, toPos.y - from.y, toPos.z - from.z
  for side, delta in pairs(AE.DIRS) do
    if delta.x == dx and delta.y == dy and delta.z == dz then
      return side
    end
  end
  return nil
end

function AE.k(container, wanted)
  if type(container) ~= "table" then
    return nil
  end
  local wantedLower = string.lower(wanted)
  for key, value in pairs(container) do
    if type(key) == "string" and string.lower(key) == wantedLower then
      return value
    end
  end
  return nil
end

function AE.nbt(data, wanted)
  return AE.k(data and data.nbt or {}, wanted)
end

function AE.number(value)
  if type(value) == "number" then
    return value
  end
  if value == nil then
    return 0
  end
  local number = tonumber(value)
  if number ~= nil then
    return number
  end
  number = tonumber(tostring(value))
  if number ~= nil then
    return number
  end
  if type(value) == "table" then
    for _, nested in pairs(value) do
      local converted = AE.number(nested)
      if converted ~= 0 then
        return converted
      end
    end
  end
  return 0
end

function AE.cmdIn(dimension, command)
  return IDEAL.cmd("execute in " .. dimension .. " run " .. command)
end

function AE.cmdAt(pos, dimension, command)
  return AE.cmdIn(dimension, string.format(
    command,
    pos.x,
    pos.y,
    pos.z
  ))
end

function AE.setBlock(pos, block, dimension)
  AE.cmdIn(dimension, string.format(
    "setblock %d %d %d %s",
    pos.x,
    pos.y,
    pos.z,
    block
  ))
end

function AE.waitForBlock(pos, id, dimension, seconds)
  return minecheck.waitFor(function()
    local data = IDEAL.blockData(pos, dimension)
    return data ~= nil and data.id == id
  end, seconds or 30)
end

function AE.blockData(pos, dimension)
  return IDEAL.blockData(pos, dimension)
end

function AE.itemStack(itemId, count)
  return string.format('{Slot:0b,id:"%s",count:%d}', itemId, count or 1)
end

function AE.genericStack(itemId, count)
  return string.format(
    '{"#t":"ae2:i",id:"%s","#":%dL}',
    itemId,
    count or 1
  )
end

function AE.genericList(itemId, count)
  return "[" .. AE.genericStack(itemId, count or 1) .. "]"
end

function AE.cable(parts, options)
  options = options or {}
  local entries = {}
  if not options.noCable then
    entries[#entries + 1] = 'cable:{id:"' .. (options.cableId or "ae2:fluix_glass_cable") .. '"}'
  end
  for side, value in pairs(parts or {}) do
    if type(value) == "string" and value:sub(1, 1) == "{" then
      entries[#entries + 1] = side .. ":" .. value
    else
      entries[#entries + 1] = side .. ':{id:"' .. tostring(value) .. '"}'
    end
  end
  return "ae2:cable_bus{" .. table.concat(entries, ",") .. "}"
end

function AE.part(id, fields)
  local entries = { 'id:"' .. id .. '"' }
  if fields ~= nil then
    entries[#entries + 1] = fields
  end
  return "{" .. table.concat(entries, ",") .. "}"
end

function AE.p2pPart(id, frequency, output)
  return AE.part(
    id,
    string.format('freq:%ds,output:%s', frequency, output and "1b" or "0b")
  )
end

function AE.setInterface(pos, itemId, configCount, storageCount, dimension)
  local fields = {}
  if configCount ~= nil then
    fields[#fields + 1] = "config:" .. AE.genericList(itemId, configCount)
  end
  if storageCount ~= nil then
    fields[#fields + 1] = "storage:" .. AE.genericList(itemId, storageCount)
  end
  AE.cmdIn(dimension, string.format(
    "data merge block %d %d %d {%s}",
    pos.x,
    pos.y,
    pos.z,
    table.concat(fields, ",")
  ))
end

function AE.setPatternSend(pos, itemId, count, directionSide, dimension)
  local bytes = {
    down = 0,
    up = 1,
    north = 2,
    south = 3,
    west = 4,
    east = 5,
  }
  local byte = bytes[directionSide]
  assert(byte ~= nil, "unknown direction: " .. tostring(directionSide))
  AE.cmdIn(dimension, string.format(
    "data merge block %d %d %d {sendList:%s,sendDirection:%db}",
    pos.x,
    pos.y,
    pos.z,
    AE.genericList(itemId, count),
    byte
  ))
end

function AE.setChestItems(pos, itemId, count, extraBlockState, dimension)
  local block = (extraBlockState or "minecraft:chest") .. string.format(
    "{Items:[%s]}",
    AE.itemStack(itemId, count)
  )
  AE.setBlock(pos, block, dimension)
end

function AE.setHopperItems(pos, facing, itemId, count, dimension)
  local block = string.format(
    'minecraft:hopper[facing=%s]{Items:[%s]}',
    facing,
    AE.itemStack(itemId, count)
  )
  AE.setBlock(pos, block, dimension)
end

function AE.genericCount(data, field, itemId)
  local list = AE.nbt(data, field)
  if type(list) ~= "table" then
    return 0
  end
  local total = 0
  for _, entry in pairs(list) do
    if type(entry) == "table" and AE.k(entry, "id") == itemId then
      total = total + AE.number(AE.k(entry, "#") or AE.k(entry, "amount"))
    end
  end
  return total
end

function AE.itemsCount(data, field, itemId)
  local list = AE.nbt(data, field)
  if type(list) ~= "table" then
    return 0
  end
  local total = 0
  for _, entry in pairs(list) do
    if type(entry) == "table" and AE.k(entry, "id") == itemId then
      total = total + AE.number(AE.k(entry, "count") or AE.k(entry, "Count"))
    end
  end
  return total
end

function AE.tick(ticks)
  IDEAL.step(ticks or 40)
  IDEAL.resume()
end

function AE.probe(pos, dimension, stat)
  local y = IDEAL.stageY or IDEAL.surface()
  local probe = { x = 5, y = y, z = 0 }
  local existing = AE.blockData(probe, AE.OVERWORLD)
  if existing == nil or existing.id ~= "minecraft:comparator" then
    AE.setBlock(probe, "minecraft:comparator[facing=north]", AE.OVERWORLD)
    assert(
      AE.waitForBlock(probe, "minecraft:comparator", AE.OVERWORLD, 20),
      "the AE probe comparator did not appear"
    )
  end
  AE.cmdIn(AE.OVERWORLD, string.format(
    "data merge block %d %d %d {OutputSignal:-100}",
    probe.x,
    probe.y,
    probe.z
  ))
  IDEAL.cmd(string.format(
    "execute in %s store result block %d %d %d OutputSignal int 1 run compacttunnels dev aestats %s %d %d %d %s",
    AE.OVERWORLD,
    probe.x,
    probe.y,
    probe.z,
    dimension,
    pos.x,
    pos.y,
    pos.z,
    stat
  ))
  local ok = minecheck.waitFor(function()
    local data = AE.blockData(probe, AE.OVERWORLD)
    return AE.number(AE.nbt(data, "OutputSignal")) ~= -100
  end, 5)
  assert(ok, "the AE probe did not write " .. tostring(stat) .. " for " .. dimension)
  local data = AE.blockData(probe, AE.OVERWORLD)
  return AE.number(AE.nbt(data, "OutputSignal"))
end

function AE.wallIds()
  return IDEAL.wallIds
end
