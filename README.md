# Village Life

A Forge mod for **Minecraft 26.2** (Forge 65.1.10). Villagers work together like a real village: **Miners** dig up ores, **smiths** smelt them in furnaces and craft iron gear, and **Fighters** gear up and protect the village. Nothing gets spawned in out of nowhere: every sword a Fighter holds was mined, smelted and crafted by villagers.

## New jobs
### Miner
Workstation: **Mining Table**. The Miner works at the table for 30 seconds at a time, digging (you hear and see the stone breaking). Each trip brings up **2-4 raw iron and 1-3 coal**, often some **raw copper**, sometimes **raw gold**, and rarely a **diamond**. Then he walks to the nearest smith and **hands over the ores**. Miners also trade: they buy coal and cobblestone and sell ores, torches, redstone, lapis and more.

Place a Mining Table near an unemployed villager and it takes the job, just like vanilla workstations.

### Fighter
Fighters are the village guards, and they're a **different creature** from normal villagers: they keep the big villager head, but they have **player-style arms**. They hold a **sword or axe** in one hand and a **shield** in the other, and you can **see their armor**.
- **Gear:** they get it from the smiths' chest (weapons, shields and armor). Nothing is spawned in.
- **Helping:** when a villager nearby gets attacked, Fighters **come and help**. That includes players who hit villagers (but not in Creative).
- **Fighting back:** when a Fighter gets hit, it **attacks back** and calls other Fighters to help.
- **Monsters:** they hunt monsters near the village, day and night. Like iron golems, they leave creepers alone.
- **Shields:** a Fighter with a shield blocks some attacks that come from the front.
- **Becoming a Fighter:**
  - When a **baby villager grows up**, it has a **40% chance** to become a Fighter.
  - An **unemployed villager** near a **Weapon Rack** can become one too, but it's **rare** (it can take a few minutes).

**Recipes:**
- Mining Table: iron pickaxe on top, 3 planks in the middle, 3 cobblestone on the bottom
- Weapon Rack: two swords in the top corners, then stick, plank, stick, then planks in the bottom corners

## New village buildings
**Every village gets exactly one Miner's Home and one Military Base.** When you walk into a village, the mod checks whether it already has them (a Mining Table and a Weapon Rack). If not, it builds them on flat ground just outside the village, with the entrance facing the village. It fills the ground under them so they don't float. This also works for villages that were already in your world.
- **Miner's Home:** a cobblestone and oak house with **two Mining Tables**, two beds upstairs and a chest with mining loot (coal, raw iron, copper, gold, torches, a pickaxe and sometimes a diamond). **Two villagers** move in and become Miners.
- **Military Base:** a fenced training yard with **10 beds**, **10 Weapon Racks**, practice targets, armor stands and a **double chest** of gear (iron swords, shields, armor, food). **3 Fighters** live there from the start. It's the village **armory**: smiths bring the gear they make to this chest.

## Smiths actually work now
**Weaponsmiths, toolsmiths and armorers** (the "smiths") do real work during work hours:
1. **Smelting:** they take the raw ores and coal they got from Miners to a **furnace or blast furnace** near their workstation, put the ores in and add coal as fuel. The furnace smelts them normally.
2. **Collecting:** when the ingots are ready, they come back and take them out.
3. **Crafting:** at their workstation (you hear the anvil), they turn iron ingots into gear:
   - Weaponsmith: iron sword (2 iron), iron axe (3)
   - Toolsmith: iron pickaxe (3), shovel (1), hoe (2)
   - Armorer: **shield (1)**, iron helmet (5), chestplate (8), leggings (7), boots (4)

   They make what the chest doesn't have yet first, and only make extra copies when they have lots of iron.
4. **Storing:** finished armor, tools, weapons and shields go into the **armory**: a chest next to a **Weapon Rack** (like the **double chest in the Military Base**) within 48 blocks of the smith. If there's no armory, they use the chest or barrel nearest to their workstation (within 12 blocks). Things they don't use (gold ingots, copper ingots, diamonds) go in there too.

Fighters get their gear from that chest. You can take things out of it too, and put iron gear in to equip your Fighters faster.

**Tips:**
- A village blacksmith house already has a furnace and a chest. If yours doesn't, place a furnace and a chest near the smith's workstation.
- Smiths only use furnaces near their workstation that they filled themselves, so they won't take stuff out of your own furnaces.

## Building
The jar is built by GitHub Actions (`.github/workflows/build.yml`): open the **Actions** tab, then the newest run, and download **villagelife-jar**.
