# Changelog

## 0.99.9

Changes since 0.99.8

Minecraft 1.21.1 · NeoForge 21.1.234

### Important for old worlds
- Many machines have a new model and their ports are now at the back. Old machines that are already built are taken down when the world loads. The kit is in a chest next to them, together with the whole contents of the machine, in several chests if needed. Fluids in rebuilt machines are lost. Simply place them again.
- An old Bank Terminal is in the chest as an App Monitor block, a bank panel as a Login Monitor. The account balance stays.
- Power use of almost all machines doubled, ten large plants tripled. The power ports take in enough, even with all modules. One coal generator is no longer enough at the start.
- Old dial, bar, digit and multi displays turn themselves into the new Value Monitor or Control Room Monitor.
- If an old pipe filter is still in the side of a pipe, it is in a chest next to it with all its entries.
- Gas generators no longer take diesel, only ethylene or natural gas. Diesel left in the tank still burns off.
- Old wind turbines that stand too close together are placed once as a kit in a chest at the spot of the controller. The larger one stays.

### New

#### RBMK reactor
- New reactor type RBMK in three sizes: small (137 channels), medium (497) and large (1,877).
- Inserts as real columns: graphite, fuel channel, control rod, emergency rod, measuring channel. New material boron carbide.
- Its own simulation with neutron flux, xenon, steam voids and the rod tip effect at AZ-5. When it overheats, channels crack, the rods jump, then a steam explosion follows and the lid is thrown off. With water it can still be saved after the first cracks.
- Control room made of 9 single modules plus 2 monitors (core map, desks, instruments, recorders, alarm panel, pumps). Almost all switches, levers and lamps on the desk really work.
- RBMK assembly, RBMK disassembly and spent fuel pools in three sizes (25, 81 and 289 slots).
- The crane places inserts in the reactor and the pool. With the job list it works through marked channels on its own. The crane map shows channels and pool slots in color, plus how full the fuel channels are. Damaged channels blink.
- Book "RBMK Operating Procedures" with a checklist to tick off.
- Shift-click on the core map marks a whole rod group.
- Compendium: the reactor section is now split into PWR, RBMK and fusion, with its own RBMK pages.

#### Fuel
- New machines Fuel Rod Assembly Plant and Fuel Rod Disassembly Plant.
- 7 kinds of fuel: natural uranium, reprocessed uranium, uranium, uranium with boron, thorium, HALEU and MOX. Thorium ore is new.
- Spent fuel remembers its kind, reprocessing returns reprocessed uranium oxide.
- Bomb cores are separate from reactor fuel.
- New Isotope Centrifuge for lithium-6 and boron-10, up to 4 in a row.
- New cooling times for fuel rods: 24 h in air, 10 h in water, 2 h in the Spent Fuel Rack, 30 minutes with chilled water. 3 blocks of water shield the radiation.
- New Chiller supplies chilled water for the Spent Fuel Racks.

#### Chemistry and fluids
- New fluids: boric acid solution, radioactive wastewater, UF6 gas, nitrogen, argon, ammonia, natural gas and chilled water.
- Large Electrolyzer (7x5x7).
- Air Separation Unit, Ammonia Plant, Steam Reformer, Chlor-Alkali Electrolysis and Chlorinator (titanium via chlorine, hydrochloric acid, PVC).
- Blast Furnace 50 % faster with oxygen, titanium with hydrogen gives more ingots, Cracker with hydrogen gives more ethylene.
- The Distillation Column also gives natural gas.
- The Hydrotreater turns raw diesel and hydrogen into Desulfurized Diesel.
- The Emergency Diesel (16,000 FE/t) starts on its own when needed, thresholds adjustable.
- New Groundwater Pump (3x3, 4 blocks high) pumps 10,000 mB of water per second to 3 ports, using power.
- Every fluid has its own port color.
- Fluid pipes show the color of their contents, empty ones are gray.

#### Metals and ores
- New metals: bronze, aluminum, stainless steel, titanium, nickel, chromium, Inconel, titanium alloy, boron steel, tungsten, cobalt, manganese and silver, each as an ingot, most also as a sheet.
- New ores: bauxite, chromite, rutile, nickel, tungsten, cobalt, manganese, silver, thorium and rock salt. They do not spawn if another mod already provides the ore.
- The new metals are now also used in existing recipes, for example conductor wire, reinforced pipe, condenser, pressurizer, Cooling Tower XL and first-wall tile.
- New Ore Synthesizer (3x3x3) makes ore renewable: 1 dust and 1 cobblestone become 1 raw metal with water, acid and power.
- New Dense Glass.
- Make redstone in the Small Parts Assembler: 1 quartz + 1 cobblestone.
- New Ore Washer (5x3x3) washes gravel, sand, red sand and soul sand with water. This gives tailings and heavy mineral sand, with some iron, copper, gold, tin, quartz, redstone, clay, rutile and zircon.
- Leaching gets lead, lithium and nickel out of tailings. The Hammer Mill grinds granite into granite dust, and leaching turns it into uranium oxide.
- New Concrete Mixer: 4 sand, 4 gravel, 1 cement and water make 8 concrete, with dye in any color.
- The Hammer Mill grinds cobblestone into gravel, gravel into sand and cement clinker into cement. The Kiln burns cement clinker from limestone and clay.

#### Monitors
- All screens are now called monitor and can be connected into large screens. Wrench + right click separates or connects, Ctrl + right click sets the resolution.
- Every monitor comes as a full block and as a wall panel.
- The Network Monitor combines power, log and storage, the App Monitor combines bank, auction and more.
- The Value Monitor replaces the dial, bar and digit displays.
- The Control Room Monitor can show "All plants" or "One plant" with four values.
- New monitors: Alarm Board, Trend Recorder, Core Map, Radiation Map and Flow Diagram.

#### Bank and auction
- New bank app in the App Monitor with account, transfers, requests, loans and account statement.
- The App Monitor now has 8 views: bank, exchange, auction, mail, jobs, chat, ranking and games.
- Exchange with price history, order book and its own storage. Mail sends items to other players, with jobs you pay others to deliver.
- Games: Sword PvP, bow duel and Spleef in a separate arena, with a queue. Your inventory stays safe and comes back afterwards.
- The Bank Terminal is gone, everything runs through the App Monitor. The Bank Server is now called Terminal Server.
- Money only exists as an account balance. Withdrawing coins no longer works, old coins can still be deposited.
- Bank buyback: the bank buys 32 items, for at most 1,000 coins per player and game day. The price drops with large amounts and recovers again.
- New login with remaining attempts, "Stay logged in" and password change.
- Auction with search, filters and item pictures. A bid in the last 2 minutes extends it by 2 minutes.
- Goods you won can be collected at any Auction Monitor.
- Fixed price offers expire after 7 game days, the goods are then ready to collect. Overdue loans are collected.
- Block list for items that must not be traded, and the command /nuclearsq bank for OPs.

#### Zombies and weapons
- 23 kinds of irradiated zombies in contaminated areas, elsewhere rarely at night. Each kind hunts differently, for example Crawler, Clicker, Thrower, Whistler, Leaper and Colossus.
- Arms, legs and head can be shot and cut off. Without a leg a zombie keeps crawling.
- Many more zombies at night, at most 12 at once near a player. They do not push out normal monsters. How often they appear, health and damage are in the server config.
- Zombie difficulty in the server config: EASY, NORMAL, HARD and NIGHTMARE, plus separate factors for health, speed and damage.
- When a zombie sees a player, it calls others. Zombies roam in groups. Hordes can be turned off or weakened in the server config, range and group size are adjustable.
- Corpses in the world to search: zombies, survivors and dead in hazmat suits.
- Handmade weapons at the toolbench from handle, head, binding and extra, without any power. 8 heads from wooden club to chain flail.
- Every click is one hit, followed by a short pause depending on the speed of the weapon. The bar on the icon shows it.
- Every weapon has its own effect on hit, for example bleeding, slowing, stunning or piercing armor, plus a right click ability such as heavy blow, spear throw, shockwave or parry.
- The spear is really thrown and anyone can pick it up. The next one moves up from the inventory, a number on the icon shows how many are left. Enemies with at most 40 % health take double damage, against players at most 17.5.
- Handmade weapons can be repaired in the crafting grid with the material of their binding.
- No weapon hit kills a player with full health in one blow.

#### Mobs
- New models and animations for all Minecraft mobs: monsters, animals, water mobs, Nether and End, villagers and illagers. Can be turned off in the settings of the Tab menu under SQ Mob Models.
- Monsters have 4 looks each, cow, pig, sheep, chicken and wolf 20 each. Babies inherit the kind of their parents.
- Villagers and zombie villagers show their profession, wear clothes that match their biome and a badge for their level.
- Spiders and bees are half as big, endermen and ghasts are bigger.
- Slimes and magma cubes get their own kind depending on the biome, for example moss in the jungle or gold in the crimson forest. When they split, the small ones keep the kind of the big one.
- Creepers are rarer. Their explosion leaves a crater, and zombies climb out of it afterwards. Claims and mobGriefing are respected.

#### Conveyor belt and sorting
- Conveyor belt with curves and slopes, without power, in three tiers: normal 2, fast 4 and express 8 items per second. Items lie on the belt one by one. Players and mobs ride along.
- The Item Lift in the same three tiers carries items from the belt straight up or down. The wrench rotates it, sneak + right click switches the direction.
- The Item Extractor takes items out of chests or picks them up, with 8 filter slots and up to 32 items per second. In front of a belt it places items as fast as the belt runs.
- The Vacuum Hopper pulls in items above it, with 5 filter slots.
- Holding Alt with a conveyor belt, Item Lift or machine kit in hand opens a placement wheel for direction, rotation and anchor.

#### Gates and doors
- New code panel for wall, floor and ceiling: PIN with 4 to 8 digits, the right code gives redstone for 1 to 120 seconds. After 3 wrong codes it is locked for 30 seconds. A door with a code panel only opens through its code panels, the code can only be changed after entering the current one.
- Gate control with a new button "Redstone only": the gate then no longer opens with a right click.
- Gates in 11 colours and patterns, for example rusty, camouflage, signal red or concrete. Alt + right click cycles through them.

#### Building and tools
- New Building Tool: build in many shapes (area, pillar, wall, stairs, grid, circle, disc, sphere and more), copy and paste up to 100 blocks per side, rotate, mirror, anchor and undo. Menu on key V, range 64 blocks. It has its own battery with 1,000,000 FE, every block costs 100 FE. With FTB Chunks it only builds in your own claim in survival.
- Building Tool: erase, replace and fill with the same shapes, plus cube, cylinder and line, hollow or solid.
- Building Tool: 5 memory slots for copies, redo, placing water and lava, building with animation.
- Machine kits show the machine half transparent while building. Alt keeps the preview in place, the mouse wheel rotates it, you can build up to 32 blocks away.
- Elevator on a vertical rail like the crane: power rail, one port rail per floor, cabin floor and terminal. Speed 1 to 20 blocks per second, call it by right click, redstone or data button.
- Three new vault doors: round vault door, high security vault door and armoured sliding door. The old vault door has been reworked.
- The pipe filter is now its own block between two item pipes.
- Two new power cable tiers: heavy power cable and Power Busbar.
- New Power Splitter: each side input, output or off, with an adjustable limit.
- Charging Station as a machine (2x2x2), charges battery powered tools and devices.
- Flow valve between fluid pipes or on a machine: flow only in the direction of the arrow, 0 to 16,000 mB/t, with redstone and data port.
- Flow upgrade for the extraction pump, large water treatment, steam separator and turbine: up to 4 pieces, each doubles throughput, tanks and power use.

#### Other
- Greenhouse: flowers multiply like melons. New Growth Upgrade up to 4 pieces.
- Greenhouse: auto harvest now also plants and harvests cactus, sugar cane and mushrooms.
- New Animal Pen (10x3x9) for cows, sheep, pigs or chickens: with power it feeds the animals and lets them have young. Once there are 10 adults, every further one is slaughtered, animals with a name tag or lead are spared. Eggs go into the output.
- New Sawmill: 1 log gives 6 planks and 1 sawdust, 1 bamboo block 3 planks, 1 plank 3 sticks. Wood from other mods works too. Walking in at the back hurts.
- From 4 sawdust the Plate Mill makes 1 paper and the Small Parts Assembler 1 wood briquette for fuel. The Composter takes sawdust too.
- The calculator shows all raw materials in total and which machines you already have.
- Search bar in the recipe window of the machines.
- Command /nuclearsq radiation clear <radius> for OPs and server option radiationEnabled.
- Own sounds for new machines, sirens and alarms.
- Huge battery as the fourth battery tier.
- New Tab menu with tickets, statistics, rankings, player count and a 3D world map, plus the pages Info and Settings. Info shows the changelog and information about the mod, a dot on the button shows new messages. The changelog has buttons to the CurseForge page and to the Discord. The Tab menu can be turned off with the client setting tabMenu.
- Larger inventory, can be turned off in the skin selection or in the settings of the Tab menu under SQ Inventory.
- Performance mode Low, Mid and High in the settings of the Tab menu. With Mid and Low, lights, moving parts, screens, greenhouses and mob models are simplified at a shorter distance. Machines stay visible.
- Skins for the windows, for example Pink, Sci-Fi and Signal, in the machine windows and in the App Monitor. They can be turned off with the client setting skins.
- Real starry sky with 8,404 stars, the Milky Way, shooting stars and a real moon, can be turned off with realStars. With Bliss the nights change between clear, a few clouds and cloudy.
- Pictures and GIFs from links in chat appear when you hover over them.
- If the chat is blocked, there is a button to reconnect.
- Own swing animations for pickaxe, axe and sword. The handmade weapons are balanced for PvP.
- Creative consumers for power and fluid, as the counterpart to the creative sources.
- Commands for OPs: /nuclearsq zombies clear, horde and spawn, and /nuclearsq radiation info.

### Changed

#### New look
- Almost all machines have new models in the new style: Coal Generator, Ingot Press, Hammer Mill, Plate Mill, furnaces and workshop, chemistry, uranium chain, reactor loop, Clean Room, Quantum Computer, Fuel Cell, Gas Generator, turbine, cooling towers, Substation, wind turbines, solar field, Composter, Waste Repository, batteries and all assemblers.
- The Distillation Column is twice as big, with walkways and a ladder.
- Exo Suit 3.1 with a new look, a glowing core and new inventory pictures, also on armor stands.
- Second look for the Exo Suit: Scrap, with gas mask, tire, stop sign and saw blade. Switch it with the Look button in the Exo Station.
- The Exo Suit has its own animations for standing, walking, running, sneaking and jumping. It has its own animation when walking sideways, and when flying the body leans forward. Both hands hold the weapon.
- 26 new item pictures: hard drives, SSD, NVMe, chips, control boards, circuits, Wi-Fi antennas and more.
- Radiation shielding blocks with new textures, each with and without a shielding insert.
- The Item Port is now a full block. The network pipe adapter has new textures.
- Greenhouse glass looks like one large pane, without a grid.
- Cooling towers have real water in the basin.
- Steam Turbine with a new control panel at the front and coloured ports.
- RTG and Grid Isolator in the new style, the RTG glows with a pulse.
- Pocket batteries are now 3D models, their cells glow in the dark.
- Lead glass connects into one pane and has 6 shapes, the wrench cycles through them.
- Well with a new 2x2 model and real water. It fills buckets with a right click, water for pipes comes from the new Groundwater Pump.
- Bank Modem with a new model.
- Floodlights glow weaker with shaders and without a rim.
- Atomic bomb and Tsar: the red sky blends smoothly into the horizon, the smoke is bigger and finer. A visible blast wave rolls towards you, the bang arrives later depending on the distance.
- Inventory pictures of monitors, Castor and large pipe fit the slot.

#### Controls
- Storage Crate and Quantum Crate: buttons to sort by name or value, store everything and take everything out.
- Data Terminal: turn machines on and off directly in each row, production filter with "All on" and "All off".
- Data lever and data button also go on floors and ceilings. Lever, button and slider come in 4 shapes, the wrench cycles through them.
- Guided start: switch between PWR and RBMK at the top, both paths run separately.
- Compendium: home page with tiles for PWR, RBMK and fusion, the search jumps to the match, machine pictures can be clicked, the profile lists all ports, tabs only when the text does not fit.
- Creative fluid source: right click opens a choice of all fluids with search.
- The jetpack flies more smoothly and no longer drifts on without a direction key.
- Nanobots find their way better and climb straight up. Right click opens a single window, the quick wheel is gone.
- Robo dog and robo cat lie and sit down more naturally and move out of your view while you build.
- The toy ball is a real ball, it bounces and rolls out.
- The Survey Drone flies smoothly, tilts in the direction of flight and has its own flight sound.
- Swords and axes, also from other mods, no longer charge up. Every hit does full damage, followed by a short pause.
- Knockback depends on the weapon and the size of attacker and target.
- Doors and gates: while opening and closing, the collision follows the door leaf. When closing, the gate stops as long as someone is in the way.
- The soldering animation lasts as long as the crafting.
- Greenhouses can be filled with a water bucket by right click, on the controller or on a port.

#### Values and recipes
- Power use x2, ten large plants x3, electrolysis stays the same.
- Reactors deliver much more power: 1 mB of steam gives 730 FE in the turbine instead of 256, superheated 1,095 FE instead of 384. Nine tier 1 fuel rods reach about 210,000 FE/t.
- The large battery handles 393,216 FE/t per port instead of 131,072.
- The Quarry needs more power.
- The crane needs more power, the load stays hanging when the storage is empty.
- Cheaper: Lead Shielding, Osmium Heat Plate, Obsidian Composite Plate, Control Board II and III, Atomic Hull Plate. Hardcore keeps the old values.
- Zirconium ingot from 2 dust instead of 8. Glass Seal from 1 Dense Glass + 8 clay instead of 30 glass + 8 clay.
- Leaching plant and acid plant: the controller needs 3 instead of 8 Zircaloy sheets. Hardcore keeps the old values.
- Radiation Shielding Concrete is cheaper: 1 gray concrete + 1 calcite gives 4 pieces.
- Storage Crate cheaper: 2 iron ingots, 1 Basic Circuit and 2 chests.
- The hardened power cable needs PVC instead of rubber.
- Iron, copper and gold ingots can no longer be ground to dust.
- Poor ore gives 1 nugget instead of 3 when smelted.
- In 18 machines the controller is now an ingredient of the kit recipe.
- The Survey Drone flies up to 300 blocks instead of 48.
- The blast wave of bombs and reactor explosions travels 100 instead of 160 blocks per second.
- Gates and hatches in the floor open in the direction you look. Gates lying flat have a frame on all four sides, when open they can be climbed with a ladder below.
- Gates can only be walked through once they are fully open.
- Guide and advancements: the Kiln now comes earlier, the Large Server Rack comes later.
- The Ore Mill is now called Ingot Press: 1 ore + 1 coke = 2 ingots.
- The Hammer Mill always grinds 1 into 2 dust. Speed modules each give a 12.5 % chance of one extra piece.
- The Foundry is now larger, 7x5x5 instead of 5x3x4. With argon every casting of titanium alloy and Inconel gives one more ingot.
- The Crafting Terminal only builds with a matching pattern (pattern card in the inventory or in the network).
- Command /nuclearsq testbuild for OPs: now 3 PWR and 3 RBMK, clustermachine is gone.
- Hard drives hold less: from 4 to 64 full chests (6,912 to 110,592 items) and 16 to 63 kinds.
- The Quantum Crate has 27 slots, 41 and 54 with space upgrades. Chests of any kind no longer fit inside.
- Large pipes move 5,120 instead of 640 mB/t per port.
- Wind turbines need distance from each other.
- /nuclearsq radiation clear also removes the radiation of corium, reactor debris and contaminated items on the ground.

#### Performance
- Greenhouses draw much faster.
- Camera monitors need less performance, a camera that stands still remembers its picture.
- Doors, Spent Fuel Racks and idle machines are recorded instead of being redrawn every frame.
- Bats are removed at built machines.
- The glow pictures of the machines need less graphics memory.
- Monitors more than 32 blocks away only show a simple picture.
- Idle armor stands with an Exo Suit are only prepared once.

### Fixed
- Bright slits at machine edges.
- Blotchy textures from a distance.
- Cable bend next to a camouflaged Conduit Frame.
- Joined greenhouses show the right struts on both sides.
- The Main Coolant Pump was listed twice in the advancement tree, the high-pressure pump now has its own name.
- Not all tanks were visible in the machine window and in the terminal.
- The recipe list in the assembler closed everything instead of going back to the machine window.
- Device commands only within range, auction with at most 100 open entries per player.
- The manual on Steam Dryer and Steam Separator now matches the game.
- The cooling tower no longer glows at night.
- Water ran back at the upper bend of large pipes.
- Crash while drawing joined greenhouses.
- "Format error" in item infos.
- After reloading, the last batteries on a cable line sometimes got no power.
- Sable ships: small blocks no longer drop twice when a ship is assembled, saved positions and rotations move along.
- The reactor containment sometimes reported "no power" although enough arrived.
- Several ways to duplicate items are closed.

## 0.99.8

Changes since 0.99.7.1

Minecraft 1.21.1 · NeoForge 21.1.234

### Important for existing worlds
- Pumps, steam generators and the other loop machines now connect to the reactor through pipes instead of by range. Check your existing plants that every machine is piped to the reactor, otherwise no water arrives there.
- If a part is removed or gets a new recipe, a chest with the new part or its ingredients is placed where it used to be.
- Small Battery now stores only 500,000 FE. Batteries holding more are capped at 500,000 FE.

### Reactor and pipes
- Pumps, pressurizers, emergency cooling, feed injection, ion exchangers and steam generators now only find the reactor through connected pipes, the range is gone. Reason: all reactors behaved the same and there was no variety.
- Stronger rods and moderators need more pumps, steam generators, feedwater and extraction pumps.
- The limit on the drive port is gone, only the pipe tier limits the flow.
- Every connection shows "not connected" or the flow in mB/t.
- Pipe leak at the steam generator with a steam jet and hissing.
- New pipe filter for item pipes.
- Right-clicking the fuel rod drive or its terminal port opens its window again.
- The bars at the ports now show the flow, also at the extraction and feedwater pumps.
- Looking at a pipe with the wrench shows its content, direction and amount. The direction is shown as a yellow compass arrow, pointing up or down for vertical flow.
- Cables and pipes only snap to the middle when they run in the same line, no longer when crossing.
- The line outline now only appears with Ctrl + Wrench.
- The line outline no longer freezes the game on very long lines.

### Quarry
- Ports on the left and right.
- When refilling, the quarry rebuilds the terrain layer by layer from the bottom, exactly as before: dirt as dirt, the rest as cobblestone, caves stay open. You deliver the material yourself through its own filler input.
- Speed modules also work while the drill head travels.
- Refilling is an optional button after a finished run and is twice as fast as mining.
- New compendium images.

### Monitors and FPS
- Monitors faster and sharper, visible with Bliss, text also works with ImmediatelyFast.
- Camera range up to 128 blocks.
- Camera images are spread across all cameras and only show machines inside the camera area, which gives more FPS.
- FPS grid and chunk baking also with shaders, without flickering or gaps.
- Small machines are baked the same way as large ones.
- Machines outside your field of view no longer cost render time.
- Fixed black machines without shaders.
- Containment shell and fuel rod drive cast shadows with Sodium and shaders, the sun no longer shines through the wall.
- Cooling towers are no longer baked with shaders, so there is no more hole in the wall.
- Glass of machines and greenhouses is recorded once instead of being recalculated every frame, which gives more FPS.
- Containment shells and the clamps of the fuel rod slots are recorded as well, which gives more FPS.
- Fixed flickering on batteries, pumps and steam generators.

### Compendium
- Texts updated for the pipe coupling: loop machines connect to the reactor through pipes, no longer to the nearest fuel rod drive.
- Fixed wrong sizes, among them oil derrick, tall column, blast furnace and water treatment.
- Quarry pages match the ports in the game.
- Masts and connections added, wrench display, Ctrl outline and cable crossing described.

### Storage terminal
- Entries keep their position while Shift is held, so the list no longer jumps around while you take items.
- Left-click takes one item, right-click takes half a stack.

### Power masts
- The large mast is slimmer, the vertical rod on the arm is gone.
- Breaking a mast drops the mast as an item, its wires drop next to it.

### Greenhouse
- Window without overlapping text, harvest button with full text.
- No power use without plants.

### Recipes
- Small Battery can be made in the Small Parts Assembler: 2 copper coils, 2 steel sheets, 1 data cable, 2 redstone blocks.
- Small Battery now stores only 500,000 FE, the charge and discharge rate stays the same.
- Shielding: shielding insert from 1 lead ingot + 1 steel sheet gives 8, decorative shielding blocks from 1 base block give 4.
- Osmium heat plate is cheaper: 12 osmium + 5 steel sheets (was 30 + 8).
- Lead block in the blast furnace now needs 9 lead ingots (was 34).

### Items
- Yellowcake is edible. It barely fills you up and gives you a heavy dose of radiation (+2.0 Sv and full body contamination). The tooltip warns you.
- The toolbench drops only one item when broken (it dropped two before).

### Languages
- New translations: Spanish, French and Polish, including the full compendium.
- SQ-Nuclear is now available in 9 languages: English, German, Russian, Ukrainian, Simplified Chinese, Hungarian, Spanish, French and Polish.

## 0.99.7.1

Changes since 0.99.7

Minecraft 1.21.1 · NeoForge 21.1.234

### Fixes
- Greenhouse: glass no longer frayed or patchy, with and without shaders.
- Pickaxes: the yellow and black warning sign on the collar is centered and no longer cut off.
- Cables: they only sit in the middle when they run in the rack between other cables or pipes, a terminal box sits at the transition, pipe corners no longer get a double foot.
- The outline when looking at a cable or pipe shows the whole connected line, in yellow.

## 0.99.7

Changes since 0.99.6.2

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- Overhead crane with crane rail, trolley, hook, cable festoon, docker gripper head, control desk, remote and crane monitor (CRT style, clickable map and fields, large text, shows the spent fuel racks).
- Crane automation: grabbing picks up the fuel rod, releasing sets it down correctly.
- Security camera and camera monitor (up to 12x8 blocks, real models in the image, control fields, camera list with Shift+right click).
- Portal with dial device, 5 symbol addresses and address book, fixed addresses to the Tunnel world and the Meteor world (shaders off there, black sky).
- Pickaxes in three tiers with modules (Ore Chain, Yield, Tunneling, Collector, 3x3 Area Mining while ^ is held), tool bench to install and remove modules.
- Quarry (based on PR #10 by Zakharfsk) with gantry, carriage and drill head.
- Storage tanks small, large and huge (up to 6,144,000 mB) with round hitbox and fill level display, replacing the fluid buffer.
- Greenhouse in three sizes: walkable, growth x4 and x8, automatic harvest, plants and fells trees, rain once a day, removes snow.
- Greenhouse with Venlo sawtooth roof, lamps in the gables, outdoor lamp above the door, switch box, water line below the ridge and ports in two rows.
- Greenhouse coupling: up to 5 identical houses side by side, the inner walls disappear.
- Composter with agitator and sight glass turns plant waste into compost for the greenhouse.
- Well (2 blocks tall, ports in the base): supplies water to pipes, tanks and machines without power, right click with an empty bucket fills it.
- High voltage pylons 10, 25 and 100 blocks tall, with thick conductor cables, a wide cross arm and a warning sign on the large pylon.
- Large spent fuel rack 6x6 with 36 slots.
- Control room screen as wall panel, walls from 1x1.
- Shielding insert makes blocks radiation proof, plus 7 radiation shielding decoration blocks.
- Feet for pipes, item pipes and large pipe, large pipe with bends, pipes and cables stackable on a shared rack.
- ComputerCraft peripherals for machines, reactor, data network, displays and instruments, control room screen, logbook, power monitor, storage, controls, image monitor, bank, Power Grid and Create (full list below).

### Config
- Server config [compendium] noBookOnJoin: false (default) gives the SQ-Nuclear book on the first join as before, true gives no book and the welcome message names the recipe.
- Client config [menu] loadingPictures: false turns off the SQ-Nuclear loading pictures and menu background and shows the vanilla panorama, the logo stays.

### Changed
- Fuel rod drive is now a closed pressure vessel with open shafts, piston clamping jaws and a round top up to the containment, primary nozzles on level 5, terminal through the console. In old worlds, reconnect the primary pipes; fuel rods from old drives are placed in a chest next to them.
- Reactor explosion reworked: tumbling debris, parts of the fuel rod drive, a large debris pile with an elephant's foot at the crater bottom, stronger steam explosion with lingering steam, fallout and ash no longer pass through walls.
- Reactor steam as soft plumes instead of cloud dots and a smoke column.
- Main coolant pump in a new 3x5x3 shape. Old pumps are removed on load, their kit is placed in a chest next to them.
- Fuel rod docker: all tiers use the shape of the hardened docker with a bail handle for the crane.
- The breathing filter now goes into the protective helmet, the filter mask is removed.
- Nanobot menu simplified: quick wheel with start in the middle, window in steps, tidier tabs.
- Compendium reorganized: sections, chapters, titles and start texts. New machine page with summary box and 3D view, short texts in 6 languages, item search in All Items, new logo, adjustable size. The pages about the book and the materials are clearer, the Guided Start has collapsible steps.
- Compendium: industrial plant tier 1 and 2 on one page, controllers show as real items in recipes like in JEI.
- Compendium power tree: RTG below the gas generator, substation before the pylons, pictures for solar panel, collector and RTG.
- Recipe grid in the machine tooltip, reverse recipes hidden under "Made in".
- Resource calculator in the compendium: grid cards, resource checklist, collapsible recipes, only our own materials, no reverse recipes. The calculator item has been removed again.
- Unified item icons, new icons for module casing and reinforced reactor casing, new textures for CPU and RAM modules, nuggets in vanilla shape with ingot colors.
- Pipe and item pipe in industrial look, round splitters, cable splitter as a sleeve, data cable with junction box.
- Control room look for data, storage, crafting and bank terminals, crafting panel and wall panels, controller monitors easier to read.
- Storage tank fill level stays correct after filling from outside, the huge tank has a glowing display, the display is visible up to 224 blocks.
- Warning stripe concrete: stripes continue across matching neighbor blocks.
- Machine textures without the dirt edge at the bottom of plates.
- Blast furnace: melt in the ladle as a flat surface, lava flows the other way.
- Sounds: new machine sounds (also greenhouse, quarry, rain sound without thunder), Geiger counter clicks randomly, reactor core only during fission, wind turbine only while the rotor turns, quieter with distance and behind walls.
- Turbine balance: the largest reactor supplies 3 turbines.
- Costs: copper, iron and steel lowered, doors, gates and tool bench without steel, data cable from any wool, Conduit Frame 1 iron and 4 sticks, mini greenhouse cheap, larger ones more expensive, buckets instead of pumps in the greenhouse price.
- Heavy Assembler spreads ingredients evenly, Component Assembler with 5x5 template, JEI with Clean Room category and plus button for pattern and filling.
- Build preview stutters less, step bar wraps.
- No radiation in creative and spectator mode.

### Fixes and performance
- Containment and rod drive cast shadows with shaders, also outside the view, no more sky or sunlight through the roof, no gaps at the sloped wall plates.
- More FPS: containment and drive recorded once, cooling tower steam with half the faces, shader machines sent to Iris as one block.
- Greenhouse glass visible with shaders and without flickering, no z-fighting at the glass and gable corner, door wing no longer clips, walls no longer hide things when culling.
- No more z-fighting at the crane railing and turbine casing rings.
- Cranes no longer vanish after reloading (relink remotes once).
- Camera image complete with shaders.
- Storage tank shell without spots, large storage tank loads without errors.
- Greenhouse: glass with vanilla glass texture, ports further from the glass, pumpkins and melons only grow inside.
- Pylons: vanilla texture density on large pylons too, insulators no longer jump with Sodium.
- No more z-fighting at the containment, clamping jaws, docker and spent fuel rack, no shadow below the fuel rod drive.
- Solar collector: the turning panel is now visible as far as large machines (before it disappeared from 64 blocks).

### ComputerCraft peripherals
- `sqc_machine`: all large machines (controller and ports), turbine and turbine ports, solar panel, solar collector, radioisotope generator, large castor cask, decontamination shower, spot and area radiation sensor, contamination monitor, robot arm, Wi-Fi adapter, item port, network pipe adapter and storage crate. Read status, values, tanks, jobs and crafting, change settings, switch on and off, dump tanks (getInfo, getMachineType, getName, getStatus, getValues, getValue, getTanks, getJobs, getCraft, getSettable, set, setEnabled, isEnabled, dumpTank). Event `sqc_state` when the state changes.
- `sqc_reactor`: fuel rod drive controller and its signal and terminal ports. Formed, status, rod depth, power, fuel, heat, cooling and primary flow, set depth and SCRAM (isFormed, getStatus, getDepth, setDepth, scram, getPower, getMaxPower, hasRod, getFuel, getHeat, isOverheated, getCooling, getPrimaryFlow, getHotPrimaryStored). Event `sqc_overheat`.
- `sqc_network`: Data Terminal, Command Console, Control Desk (controller and terminal port), Multi Display, Needle Gauge, Bar Display, Digital Display, Control Room Screen and Storage Monitor, also as wall panels. Reads and controls every machine on the data network (list, count, getInfo, getStatus, getTanks, getValue, set, setEnabled, setThrottle, setDepth, scram, setRodTarget, setRodMode, setChannel, lockRod, setManual, dumpTank). Event `sqc_state` for every machine on the network.
- `sqc_logbook`: Logbook Monitor, read entries (count, get, getLast). Event `sqc_log` for new entries.
- `sqc_power`: Power Monitor, totals, history, producers, consumers and storages (status, history, producers, consumers, storages).
- `sqc_storage`: Storage Terminal and Crafting Terminal, also as wall panels. Racks, items, search, craftable items and crafting orders (getInfo, getRacks, getItemCount, list, find, getItem, getCraftables, order).
- `sqc_control`: Data Button, Data Lever and Data Slider (getKind, getValue, isBound). Event `sqc_control` when used.
- `sqc_image_monitor`: Image Monitor, pixel graphics, images and text in several sizes (getSize, getResolution, setResolution, clear, setPixel, getPixel, fill, drawPixels, drawImage, drawText, measureText, batch). Events `sqc_touch`, `sqc_resize` and keyboard and mouse input from the screen window.
- `sqc_bank`: Bank Terminal and Bank Modem. Account and balance, chat, deposit and withdraw, transfers, money requests, loans, market offers and the exchange (status, balance, transfer, requestMoney, offerLoan, listItem, search, buy, claim, exchangePlace and more).
- `sqc_grid_terminal` (with Power Grid): Grid Terminal, energy and capacity (getEnergy, getCapacity, getInfo).
- `sqc_shaft` (with Create): Create Shaft Output, speed and stress (getRpm, getStress, getInfo).

### Commands
Everyone:
- `/nsqtitle` lists your titles and your current streak, `/nsqtitle <id>` selects a title, `/nsqtitle none` removes it.
- `/nsqaccess list` shows owner and rights of the machine you are looking at.
- `/nsqaccess add player|team <name> use|admin` and `/nsqaccess remove player|team <name>` give or take rights on the machine you are looking at (needs the grant rights right).
- `/nsqteam create <team>`, `/nsqteam delete <team>`, `/nsqteam add <team> <player>`, `/nsqteam remove <team> <player>`, `/nsqteam list` manage groups for machine rights.
- `/nsqteam achievements [shared|individual]` (also `/nsqteam erfolge [geteilt|einzeln]`) shows or sets whether achievements are shared in your FTB team, only the team owner can change it.

Client only (no OP needed, only affects your own game):
- `/nsqperf chunk` toggles chunk baking until the game is restarted (helps with dark, flickering or overlapping textures).
- `/nsqperf baked` toggles baking of large machines.

Operators (permission level 2):
- `/nuclearsq debug radiation [on|off]` outlines radiating blocks within 32 blocks.
- `/nuclearsq account reset <player>` deletes a player's account for the app monitors.
- `/nuclearsq testbuild primary|extended|full|clustermachine` builds an example plant in front of you.

## 0.99.6.2

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- Compendium tab **Calculator**: raw material calculator for a whole list, including vanilla items.
- Crafting terminal as wall panel.
- Ores spawn in normal veins with 2 to 4 poor ore per vein. New poor ore blocks and nuggets, also for iron, copper and gold (new chunks only).
- New large turbine 19x9x42 with data port, spinning shaft and more detail.

### Changed
- Blast furnace smelts everything that becomes ingots (ores, raw blocks, zinc, modded ores).
- Doors render from a greater distance.
- Solar: movement reworked.
- Create shaft output and SU translator: 8 SU per FE/t.
- Old turbines are dismantled on load and refunded as a crate with their materials.

### Fixed
- Lost drill rigs and distillers: dismantled machines return the crate with the correct kit.
- Storage crate: item pipes pull all item types, not just the first.
- Item pipes: items no longer get stuck in the line, pipes no longer clog up with a single item type.
- Heavy Assembler: with a recipe template set, item pipes also fill empty grid slots.
- Missing port type texts (large water, acid, high voltage).
- Blast furnace lava flows down on the sides.
- Dark shadow after old turbines were removed.

## 0.99.5-beta.1

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- **Conduit Frame**: a wall feed-through for pipes and cables with a selectable look.
- Command `/nsqteam achievements shared|individual`: team members share achievements or keep their own.
- Test build commands `/nuclearsq testbuild primary`, `extended` and `full` place a ready primary loop, the extended primary loop or the full cycle. They run on a real battery and turbine, no creative blocks.
- Compendium: new pages for the extended primary loop and the full cycle.
- Optional EMC values for ProjectE.
- The extended test build has a Cooling Tower, the full one a Cooling Tower XL.
- Ukrainian translation by zakharfsk, Simplified Chinese translation by yhk037.
- 17 repainted ore textures by superhatosh.
- KubeJS support for recipes: ingredients are visible and all custom recipe types have schemas.
- Containment: hydraulic water and feedwater from the treatment plant now have their own ports to the left of the bunker door.

### Changed
- Power generators rebalanced:
  - Solar Field 2,400 FE/t with a 1,000,000 FE buffer, Solar Panel 69 FE/t, Solar Collector 312 FE/t. Panel and collector have a small buffer, collector and field follow the sun.
  - Small Wind Turbine, Wind Turbine and Wind Power Plant four times as strong: 352, 1,760 and 7,040 FE/t.
  - Coal Generator 720 FE/t (3,200 with output cards).
  - Fuel Cell 15,000 FE/t, Gas Generator 10,000 FE/t, Radioisotope Generator (RTG) 3,600, 6,400 and 9,000 FE/t.
- Power cables move four times as much: Basic 4,096, Reinforced 32,768, Hardened 524,288, Superconducting 33,554,432 FE/t.
- Power cables fill all connected devices at the same time instead of one after another.
- Batteries charge evenly in parallel and in series. Batteries in series now charge together and only give energy until they are balanced.
- Emergency Cooling runs permanently while it has power. Boron is only added on a trigger or in manual mode. It pumps 320 instead of 80 mB/t, and so does its Containment feed-through.
- Containment feed-throughs no longer have a throughput limit.
- The Containment power port shows the real throughput instead of its own consumption.
- The Main Coolant Pump reports the real amount it moves.
- Inner Containment ports moved one field inward. Pipes no longer sink into the wall.
- Doors open away from the player who placed them.
- Plate Mill is cheaper (1 control board, 4 reactor casings, 4 steel sheets, 1 brass bearing) and finishes a run in 40 instead of 100 ticks.
- Machines are cheaper without Create: brass bearing, andesite casing, copper coil, Quantum Module, Quantum Computer, reinforced and hardened pressure chambers, Fusion parts and kits that use pressure chambers.
- The HARDCORE preset keeps the old, higher costs. NORMAL and RELAXED use the new costs. Assembler, JEI and the Compendium show the costs from the server config.
- The Compendium raw material list now stops at ingots, coal and redstone instead of showing ores.
- Cables go straight over outer block edges instead of forming a junction box.
- Cable supports go to the ceiling when it is closer than the floor (up to 8 blocks).
- Cables that run out of a wall hang from the ceiling.
- Cable supports are at least 4 blocks apart.
- The Cooling Tower evaporates much less water (one twentieth). The dryer passes dry steam from the separator straight through.
- The missing computing power hint now appears in chat instead of the action bar, so it is no longer cut off.

### Fixed
- Pipes no longer send fluid into dead-end branches.
- The Compendium fits again at GUI scale 3 and 4.
- Cables running out of a wall no longer show extra wall brackets up to the ceiling.

## 0.99.0-beta.1

Hello and welcome to SQ-Nuclear!

This is the first public release of the mod for Minecraft 1.21.1 (NeoForge). It brings fuel rod driven reactors, turbines, cooling loops, radiation, a data network and much more.

This is a beta, so expect bugs and balance changes. Please report problems on GitHub or on our Discord.

Detailed changes will be listed here from the next version on.
