-- desk
--
-- Saved with the log called "Manifest", beside manifest, dispatch, rota and stowage: the ship's librarian, who kept the sealed library while the purser kept the people.
--
-- The library had one rule and I kept it: nothing goes out without being written down, and nothing comes back without being looked at. The
-- desk had a book for the first. For the second it had my eyes, and in the last years my eyes were not what they had been. I wrote this to look
-- for me. A disk is put into a drive beside the computer, and the desk says what it is: which drive, its label, how many files and folders.
-- A disk taken out is said too, so that the book can be closed. I tried it the day I finished it, with the last disk in my coat. It told me every
-- time the disk came out, and not once that it had gone in. I put it in nine times. Then I was needed in the library.
--
-- What it was for: say what a disk is when it is put into a drive, and say when it is taken out. A disk that is already in a drive when the
-- desk starts is not said; take it out and put it back.
--
-- You need: a computer with a disk drive beside it, or on its wired network (a wired modem on the computer and on each drive).
--
-- Use:   desk
--
-- If it says nothing when a disk goes in, and says so when one comes out, the fault is one word, and the word is a name. The machine has its
-- own name for each thing it tells a program, and I never looked mine up. A program that prints whatever it is told,
-- while true do print(os.pullEvent()) end, will show you what it calls a disk going in.

-- The computer's own six sides, which a drive beside it is named by. A drive on the network has a name like "drive_0".
local sides = { top = true, bottom = true, left = true, right = true, front = true, back = true }

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function drive(name)
  if sides[name] then
    return "the " .. name .. " drive"
  end
  return name
end

-- What the disk in a drive holds: how many files and how many folders at the top of it.
local function holds(path)
  local files, folders = 0, 0
  for _, entry in ipairs(fs.list(path)) do
    if fs.isDir(fs.combine(path, entry)) then
      folders = folders + 1
    else
      files = files + 1
    end
  end
  local text = plural(files, "file")
  if folders > 0 then
    text = text .. " and " .. plural(folders, "folder")
  end
  return text
end

local function describe(name)
  local path = disk.getMountPath(name)
  -- A music disk has nothing to read, and a disk may be gone again before the desk looks.
  if not (disk.hasData(name) and path) then
    return ("Disk in %s: nothing to read on it."):format(drive(name))
  end
  local label = disk.getLabel(name)
  return ("Disk in %s: %s, %s."):format(drive(name), label and ('"' .. label .. '"') or "no label", holds(path))
end

print("Desk: watching the drives. Hold Ctrl+T to stop.")

while true do
  local event, name = os.pullEvent()
  if event == "disk_insert" then
    print(describe(name))
  elseif event == "disk_eject" then
    print(("Disk out of %s."):format(drive(name)))
  end
end
