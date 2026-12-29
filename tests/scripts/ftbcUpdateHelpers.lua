FTBC_UPDATE = {
  world = "dev_minecheck",
  roomTemplate = "compactmachines:farming",
  roomChunkRadius = 1,
  expectedChunks = 9,
}

function FTBC_UPDATE.dismissLoadingScreen()
  if minecheck.client.clickGui("Proceed to main menu", 0, 0) then
    minecheck.expect(
      minecheck.waitFor(minecheck.client.isOnTitleScreen, 30),
      "dismissed the mod-loading screen"
    )
  end
end

function FTBC_UPDATE.assertCenterChunk(player, label)
  local cx = math.floor(player.pos.x / 16)
  local cz = math.floor(player.pos.z / 16)
  assert(
    cx == 0 and cz == 0,
    string.format(
      "%s: expected the multi-chunk room to start in chunk (0, 0), player was in chunk (%d, %d)",
      label,
      cx,
      cz
    )
  )
  return cx, cz
end

function FTBC_UPDATE.forEachRoomChunk(cx, cz, callback)
  local radius = FTBC_UPDATE.roomChunkRadius
  for dx = -radius, radius do
    for dz = -radius, radius do
      local ax = (cx + dx) * 16 + 8
      local az = (cz + dz) * 16 + 8
      callback(dx, dz, ax, az)
    end
  end
end

function FTBC_UPDATE.runAtChunk(ax, ay, az, command)
  IDEAL.cmd(string.format("execute positioned %d %d %d run %s", ax, ay, az, command))
end

function FTBC_UPDATE.countOccurrences(text, pattern)
  local count = 0
  for _ in string.gmatch(text, pattern) do
    count = count + 1
  end
  return count
end

local function readTeamText()
  local files = minecheck.files.list("saves/" .. FTBC_UPDATE.world .. "/ftbchunks")
  if type(files) ~= "table" then
    return nil
  end

  local text = ""
  for _, entry in ipairs(files) do
    local name = entry.name or ""
    if string.sub(name, -5) == ".snbt" then
      local content =
        minecheck.files.read("saves/" .. FTBC_UPDATE.world .. "/ftbchunks/" .. name)
      if content ~= nil then
        text = text .. "\n" .. content
      end
    end
  end
  return text
end

function FTBC_UPDATE.savedCounts()
  local text = readTeamText()
  if text == nil then
    return nil
  end
  return {
    chunks = FTBC_UPDATE.countOccurrences(text, "x:%s*%-?%d+"),
    force_loaded = FTBC_UPDATE.countOccurrences(text, "force_loaded:%s*%d+L"),
    force_loaded_true = FTBC_UPDATE.countOccurrences(text, "force_loaded:%s*[1-9]%d*L"),
  }
end

function FTBC_UPDATE.waitForSavedCounts(expectedChunks, attempts)
  local counts = nil
  for _ = 1, attempts or 60 do
    counts = FTBC_UPDATE.savedCounts()
    if
      counts ~= nil
      and counts.chunks == expectedChunks
      and counts.force_loaded_true == expectedChunks
    then
      return counts
    end
    minecheck.wait(0.5)
  end
  return counts
end

function FTBC_UPDATE.groupInfo()
  local path = "saves/" .. FTBC_UPDATE.world .. "/compacttunnels-dev-group.txt"
  if minecheck.files.exists(path) then
    minecheck.files.delete(path)
  end
  IDEAL.cmd("compacttunnels dev ftbc_group")
  assert(
    minecheck.waitFor(function()
      return minecheck.files.exists(path)
    end, 15),
    "the FTB group diagnostic file was not written"
  )

  local content = minecheck.files.read(path)
  assert(content ~= nil, "could not read the FTB group diagnostic file")
  local marker = "COMPACTTUNNELS_FTBC "
  local payload = nil
  for line in string.gmatch(content, "[^\r\n]+") do
    local index = string.find(line, marker, 1, true)
    if index ~= nil then
      payload = string.sub(line, index + #marker)
    end
  end
  assert(payload ~= nil, "no FTB group info in diagnostic file: " .. content)

  local info = {}
  for key, value in string.gmatch(payload, "([%w_]+)=([^%s]+)") do
    info[key] = value
  end
  return info
end

function FTBC_UPDATE.checkGroupInfo(label, info, expected)
  assert(info.error == nil, label .. ": group info reported error=" .. tostring(info.error))
  for key, value in pairs(expected) do
    local actual = tonumber(info[key])
    minecheck.expect(
      actual == value,
      string.format(
        "%s: expected %s=%d, got %s (info: chunks=%s claimed=%s loaded=%s costs=%s/%s team=%s/%s display=%s,%s/%sx%s)",
        label,
        key,
        value,
        tostring(info[key]),
        tostring(info.chunks),
        tostring(info.claimed),
        tostring(info.loaded),
        tostring(info.team_claim_cost),
        tostring(info.team_force_cost),
        tostring(info.team_claimed_chunks),
        tostring(info.team_force_chunks),
        tostring(info.display_x),
        tostring(info.display_z),
        tostring(info.display_w),
        tostring(info.display_d)
      )
    )
  end
end
