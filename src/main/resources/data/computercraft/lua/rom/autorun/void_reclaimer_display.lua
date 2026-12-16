-- Void Reclaimer: CC's monitors as displays of the global `display` ("help vr/display-api"). CC runs every file in /rom/autorun once
-- as a computer starts; this adds the monitors attached to the computer to display.list() and display.get(name), through the module
-- vr.display, which keeps each monitor's scene and draws it with the monitor's own term calls. term and the monitors themselves are
-- left as they are; a touch on an object a program put on a monitor also queues display_click.
if type(display) == "table" and type(peripheral) == "table" then
  require("vr.display").install(display, peripheral, os)
end
