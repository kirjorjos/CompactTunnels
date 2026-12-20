local RESPONSE = "compacttunnels:block_data_response"
local player = minecheck.playerName() or "Dev"

minecheck.onPacket("compacttunnels:block_data_request", function(request, pos, dimension)
  local data
  if dimension == nil or dimension == "" then
    data = minecheck.server.getBlockData(pos)
  else
    data = minecheck.server.getBlockData(pos, dimension)
  end
  if data == nil then
    minecheck.sendPacketTo(player, RESPONSE, request, false)
  else
    minecheck.sendPacketTo(player, RESPONSE, request, true, data)
  end
end)

while true do
  minecheck.wait(30)
end
