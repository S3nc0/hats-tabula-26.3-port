# HAT_PLAN: 100 new hats

Status: **Accepted** (2026-11-21). Numbers come from `docs/HAT_AUDIT.md` (Step 0, reviewed by Opus).

## Tiers and split
`EnumRarity` has **5 tiers**: Common, Uncommon, Rare, Epic, Legendary (`hats/.../EnumRarity.java`). The split is the
default from the brief, **30 / 25 / 20 / 15 / 10 = 100**.

Every new hat forces its tier with a `hats-rarity:` note and gets its own `hats-pool:` (one hat per pool, so no new hat
changes another hat's tier). Mobs pick a tier first and then a pool inside it (`HatPools`, HAT_AUDIT 1.3), so adding hats
to a tier doesn't change how often each tier drops: **the tier weights stay 21/13/8/5/3** and tier rarity is exactly what
it was. What changes is how long a full tier takes to collect, because each tier holds more hats.

Expected kills of hat-wearing mobs (10 % of eligible mobs, 20 % for bosses) to collect every hat of a tier (coupon
collector, N·H(N)/share). "Before" counts the 145 seeded hats split by the weights plus the 68 Legendary contributor hats;
seeded tiers differ per world, so these are averages.

| Tier | Chance per hatted mob | Hats before | Hats after | Kills for the whole tier, before | after | Kills for one specific new hat |
|---|---|---|---|---|---|---|
| Common | 42 % | 61 | 91 | 682 | 1,104 | 217 |
| Uncommon | 26 % | 38 | 63 | 618 | 1,146 | 242 |
| Rare | 16 % | 23 | 43 | 537 | 1,169 | 269 |
| Epic | 10 % | 14 | 29 | 455 | 1,149 | 290 |
| Legendary | 6 % | 77 | 87 | 6,324 | 7,321 | 1,450 |

Decision: keep the weights. Full-tier collection takes about 1.6–2.5× longer below Legendary, which suits a set that has
grown by 100 hats; servers that want the old pace turn `bundledExtraHats` off.

## Detail by tier
| Tier | Cubes | Palette colours | Texture rules | Accessories |
|---|---|---|---|---|
| Common | 1–6 | 2–3 | solid, outline, simple stripes | none |
| Uncommon | 4–10 | 3–4 | + checker, gradient on one face | none |
| Rare | 8–18 | 4–6 | + noise, small pixel-art patterns | 0–1 |
| Epic | 14–30 | 5–7 | layered patterns, highlights | 1–2 |
| Legendary | 20–48 | 6–8 | most detailed, gradients + pixel art | 1–3 |

Hard limits for every hat (the validator enforces them, `HatLimits`):
- ≤ 48 cubes per model, and the tier ranges above for the hat itself.
- Every cube corner inside **x −12..12, y −8..24, z −12..12** (spec space: y up from the head top, head = x −4..4,
  y −8..0, z −4..4). The bundled hats' median footprint is x ±4.5, 7 px tall; their p95 is x ±9 and 19 px tall
  (HAT_AUDIT 2.4), so this leaves room for big Legendary hats without hats that float off the head.
- No cube hidden completely inside the head, no zero-size cube (no flat planes).
- Texture 32×32, 64×32, 64×64, 128×64 or 128×128 (91 % of bundled hats use 64×32; the renderer maps UVs by the
  project's texture size, HAT_AUDIT 2.2).

## Themes
Ten themes, ten hats each, and every theme appears in all five tiers: everyday, fantasy, nature, food, jobs, seasonal,
sci-fi, silly, mob-inspired (original designs, not masks of the mob), biome-inspired.

## Content rules (from the brief, checked at every batch review)
Original designs only: no characters, brands, logos, teams, film/TV/game/anime references, real people, real uniforms or
insignia (military, police, religious). Nothing offensive or mocking a culture; culturally significant headwear is left
out. Minecraft-style, readable at a distance, good on a 1×1-block head. No two hats share a silhouette and colour scheme,
and none repeats a bundled hat concept: top hat, crown, party hat, wizard hat, viking hat, cake, Santa hat, sombrero, fez,
ushanka, straw hat, hard hat, miner hat, bowler, mob masks, and the rest of `docs/HAT_AUDIT.md`.

## Pipeline
New Gradle module **`:hats-data`** (pure Java, depends on `:tabula-format`; no Minecraft).

- **Specs:** `hats-data/specs/<tier>/<id>.json`, one per hat (format in `HatSpec.java`). Fields: `id`, `tier`, `pools`,
  `worth` (optional; unset = the tier's default worth), `nameKey` and `descriptionKey` (lang keys `hats_port.hat.<id>` /
  `.desc` in `hats/.../lang/en_us.json`; the English name is also the hat's file name), `texture`
  `{ width, height, palette: {char: "#RRGGBB"}, faces: [...] }`, `cubes` (name, parent, origin, size, rotation, texture
  offset, `faces` fill rules: `solid`, `gradient`, `stripes`, `checker`, `noise` (seeded), `outline`, or `pixels` (rows
  of palette characters)), and an optional `accessories` list (each a nested cube list with its own name).
- **`generateHats`:** specs → `.tbl` + texture with the `tabula-format` writer, packed into the bundled
  `hats_extra.zip` in the Hats jar. Deterministic: sorted entries, fixed zip timestamps, seeded noise; the same specs give
  byte-identical output (tested).
- **`validateHats`** fails the build on: duplicate id or name, missing lang key, unknown tier, cube outside the bounding
  box, more than 48 cubes, texture size outside the allowed sizes, UV out of bounds, zero-area face, missing or circular
  parent, or a failed `tabula-format` round-trip.
- **`previewHats`:** software rasteriser (no game) that draws every hat on a reference head (a neutral generated texture,
  not Mojang's skin) in an isometric view and a front view, saved to `hats-data/previews/<tier>/<id>.png`, plus one
  contact sheet per tier, `hats-data/previews/sheet_<tier>.png`. The previews and sheets are committed so reviewers can see
  them in the PR.
- **Bundling:** `hats_extra.zip` is extracted into `config/hats/extra/` with its own marker (`extra.extracted`), so
  existing installs get the new hats without re-extracting the old ones. `/hats reextract hats` covers both zips.
- **Config:** server option `bundledExtraHats` (default on). Off = the loader skips `config/hats/extra/`, for servers
  that want only the original set.
- **Names in the GUI:** a hat's name and description come from its lang keys (new note `hats-lang-key:`) when the key
  exists, else from the file name and `hats-description:` as before. Old hats are unchanged.
- **Old saves:** owned hats are stored by name; the new hats only add names. A gametest loads player data written in the
  1.0.0-alpha.2 format and checks that nothing is lost or changed.

## Batches
Ten batches of ten. Each batch has 3 Common, 2 Rare and 1 Legendary, plus 3 Uncommon and 1 Epic (odd batches) or 2
Uncommon and 2 Epic (even batches). Batch N+1 starts only after batch N is merged. Opus looks over the whole set after
batches 5 and 10.

## The 100 hats
| # | Batch | id | Name | Tier | Theme | Silhouette |
|---|---|---|---|---|---|---|
| 1 | 1 | `mossy_cobble_cap` | Mossy Cobble Cap | Common | biome | cobblestone cap with moss tufts |
| 2 | 1 | `bucket_hat` | Bucket Hat | Common | everyday | low round crown, sloped all-round brim, two-tone stitched band |
| 3 | 1 | `apprentice_cone` | Apprentice Cone | Common | fantasy | short plain cone, no brim, one star stitch |
| 4 | 1 | `mangrove_crown` | Mangrove Crown | Uncommon | biome | arching roots with leaves |
| 5 | 1 | `newsboy_cap` | Newsboy Cap | Uncommon | everyday | soft paneled crown drooping forward over a short bill, button on top |
| 6 | 1 | `leafwoven_circlet` | Leafwoven Circlet | Uncommon | fantasy | band of overlapping leaves rising to a point at the front |
| 7 | 1 | `jungle_canopy` | Jungle Canopy | Rare | biome | layered big leaves with cocoa pods and a vine |
| 8 | 1 | `umbrella_hat` | Umbrella Hat | Rare | everyday | eight-panel canopy in alternating colours on a short post over a headband |
| 9 | 1 | `mushroom_island` | Mushroom Island | Epic | biome | tiny island with giant mushrooms on mycelium |
| 10 | 1 | `lush_grotto` | Lush Grotto | Legendary | biome | hollow cave dome with glow berries, dripleaf and a little axolotl |
| 11 | 2 | `cracked_eggshell` | Cracked Eggshell | Common | food | jagged half eggshell |
| 12 | 2 | `chefs_toque` | Chef's Toque | Common | jobs | tall pleated white cylinder with a puffy top |
| 13 | 2 | `slime_drip_cap` | Slime Drip Cap | Common | mob | green cap with drips over the edge |
| 14 | 2 | `cupcake_cap` | Cupcake Cap | Uncommon | food | fluted wrapper, swirl frosting, a cherry |
| 15 | 2 | `beekeepers_hat` | Beekeeper's Hat | Uncommon | jobs | wide round brim with a mesh veil hanging at the sides and back |
| 16 | 2 | `dragonhorn_helm` | Dragonhorn Helm | Rare | fantasy | scaled dome, brow ridge, two horns swept backwards |
| 17 | 2 | `fruit_basket` | Fruit Basket | Rare | food | woven basket with apples, grapes and a banana |
| 18 | 2 | `picnic_hat` | Picnic Hat | Epic | everyday | wide brim carrying a tiny picnic: checked blanket, basket, sandwich |
| 19 | 2 | `stargazers_hat` | Stargazer's Hat | Epic | fantasy | tall crooked cone with a crescent moon and star pieces orbiting it |
| 20 | 2 | `weekend_fedora` | The Weekend Fedora | Legendary | everyday | pinched-crown fedora with ribbon, feather, pin and a perched songbird accessory |
| 21 | 3 | `acorn_cap` | Acorn Cap | Common | nature | scaled brown dome with a short stem |
| 22 | 3 | `led_visor` | LED Visor | Common | scifi | single horizontal glowing visor strip |
| 23 | 3 | `jack_o_cap` | Jack-o'-Cap | Common | seasonal | small carved pumpkin cap with a stem |
| 24 | 3 | `phantom_wing_clips` | Phantom Wing Clips | Uncommon | mob | two membrane wings clipped to the sides |
| 25 | 3 | `toadstool_cap` | Toadstool Cap | Uncommon | nature | wide red dome with white spots |
| 26 | 3 | `robot_dome` | Robot Dome | Uncommon | scifi | riveted metal dome with two bolts and a small light |
| 27 | 3 | `deep_diver_helmet` | Deep Diver Helmet | Rare | jobs | round brass helmet with three porthole windows and bolts |
| 28 | 3 | `blaze_rod_crown` | Blaze Rod Crown | Rare | mob | upright glowing rods around a band with ember cubes |
| 29 | 3 | `tea_party_hat` | Tea Party Hat | Epic | food | saucer brim carrying a teapot, two cups and a sugar cube stack |
| 30 | 3 | `castle_in_the_clouds` | Castle in the Clouds | Legendary | fantasy | cloud base carrying a tiny turreted castle with flags and a drawbridge |
| 31 | 4 | `rubber_duck` | Rubber Duck | Common | silly | yellow duck sitting on the head |
| 32 | 4 | `lily_pad` | Lily Pad | Common | biome | flat lily pad with a small flower |
| 33 | 4 | `sun_visor` | Sun Visor | Common | everyday | open-top band with a long curved front bill |
| 34 | 4 | `firework_cap` | Firework Cap | Uncommon | seasonal | cap with a striped firework cone and fuse |
| 35 | 4 | `fishbowl_hat` | Fishbowl Hat | Uncommon | silly | round bowl with water and one fish |
| 36 | 4 | `busy_skep` | Busy Skep | Rare | nature | woven dome beehive with an entrance hole and three small bees |
| 37 | 4 | `rocket_helmet` | Rocket Helmet | Rare | scifi | round helmet with fins and a small exhaust flame at the back |
| 38 | 4 | `master_baker` | Master Baker | Epic | jobs | chef's toque overflowing with loaves, a rolling pin and flour puffs |
| 39 | 4 | `prismarine_spike_helm` | Prismarine Spike Helm | Epic | mob | prismarine helm with orange spikes and one eye gem |
| 40 | 4 | `chocolate_fountain` | Chocolate Fountain | Legendary | food | three-tier fountain with flowing chocolate (gradient) and strawberries |
| 41 | 5 | `copper_circlet` | Copper Circlet | Common | fantasy | thin band with one gem at the front |
| 42 | 5 | `pancake_stack` | Pancake Stack | Common | food | three flat discs with a butter pat |
| 43 | 5 | `painters_cap` | Painter's Cap | Common | jobs | short paper cap with paint flecks |
| 44 | 5 | `blossom_sprig` | Blossom Sprig | Uncommon | biome | branch with pink petals across the head |
| 45 | 5 | `beret` | Beret | Uncommon | everyday | flat disc tilted to one side, overhanging, tiny stalk on top |
| 46 | 5 | `plumed_cap` | Plumed Cap | Uncommon | fantasy | rounded cap with one long curling plume |
| 47 | 5 | `snow_globe` | Snow Globe | Rare | seasonal | glass dome with a tiny pine and snowman on a wooden base |
| 48 | 5 | `bubble_wand_hat` | Bubble Wand Hat | Rare | silly | cap with a bubble wand and floating bubbles |
| 49 | 5 | `coral_crown` | Coral Crown | Epic | nature | branching coral in three colours with a small fish accessory |
| 50 | 5 | `tinkerers_workshop` | Tinkerer's Workshop | Legendary | jobs | helmet carrying a tiny workbench: gears, a crane arm and a light bulb |
| 51 | 6 | `bone_hairpins` | Bone Hairpins | Common | mob | two crossed bones in the hair |
| 52 | 6 | `sprout` | Sprout | Common | nature | two round leaves on a short stem from the crown |
| 53 | 6 | `bleep_bulb` | Bleep Bulb | Common | scifi | headband with a bulb on a coiled spring |
| 54 | 6 | `noodle_bowl` | Noodle Bowl | Uncommon | food | bowl with noodles hanging over the rim and two chopsticks |
| 55 | 6 | `aviators_cap` | Aviator's Cap | Uncommon | jobs | leather cap with ear flaps and goggles on the brow |
| 56 | 6 | `ice_spike_peak` | Ice Spike Peak | Rare | biome | snowy peak with ice spikes |
| 57 | 6 | `garden_sun_hat` | Garden Sun Hat | Rare | everyday | very wide floppy brim, ribbon band, one fabric flower |
| 58 | 6 | `orbital_station` | Orbital Station | Epic | scifi | central hub with two solar-panel wings and a docking ring |
| 59 | 6 | `pumpkin_tower` | Pumpkin Tower | Epic | seasonal | three stacked carved pumpkins with candle glow |
| 60 | 6 | `dragon_wing_diadem` | Dragon Wing Diadem | Legendary | mob | black diadem with folded dark wings and a floating crystal |
| 61 | 7 | `snow_pile` | Snow Pile | Common | seasonal | lumpy heap of snow |
| 62 | 7 | `traffic_cone` | Traffic Cone | Common | silly | orange cone with white stripes |
| 63 | 7 | `cactus_tuft` | Cactus Tuft | Common | biome | small cactus in a sand mound |
| 64 | 7 | `pearl_circlet` | Pearl Circlet | Uncommon | mob | band holding a floating teal pearl |
| 65 | 7 | `birds_nest` | Bird's Nest | Uncommon | nature | twig nest with three speckled eggs |
| 66 | 7 | `flying_saucer` | Flying Saucer | Uncommon | scifi | disc saucer with a glass dome, hovering above the head |
| 67 | 7 | `crystal_tiara` | Crystal Tiara | Rare | fantasy | open band with a fan of faceted crystals, tallest in the centre |
| 68 | 7 | `tall_sandwich` | Tall Sandwich | Rare | food | bread, lettuce, tomato and cheese layers with a toothpick flag |
| 69 | 7 | `one_hat_band` | One-Hat Band | Epic | silly | hat carrying a drum, a horn and cymbals |
| 70 | 7 | `elder_grove` | Elder Grove | Legendary | nature | mossy stump crown with three mini trees, mushrooms and a glowing firefly lantern |
| 71 | 8 | `fluffy_earmuffs` | Fluffy Earmuffs | Common | everyday | two round puffs over the ears joined by a thin band over the top |
| 72 | 8 | `squires_cap` | Squire's Cap | Common | fantasy | quilted dome with short side flaps |
| 73 | 8 | `melon_helmet` | Melon Helmet | Common | food | half melon rind, green outside, red edge with seeds |
| 74 | 8 | `pinwheel_cap` | Pinwheel Cap | Uncommon | seasonal | cap with a four-blade pinwheel on a stick |
| 75 | 8 | `toaster_hat` | Toaster Hat | Uncommon | silly | toaster with two slices popping up |
| 76 | 8 | `clockmakers_loupe` | Clockmaker's Loupe | Rare | jobs | headband with stacked magnifying lenses on swing arms and small gears |
| 77 | 8 | `shulker_shell_helm` | Shell Helm | Rare | mob | purple shell dome slightly open, inside peeking out |
| 78 | 8 | `phoenix_crest` | Phoenix Crest | Epic | fantasy | flame-shaped feather crest rising from a gold band, red to yellow gradient |
| 79 | 8 | `sculk_crown` | Sculk Crown | Epic | mob | dark teal crown with ear-like horns and glowing flecks |
| 80 | 8 | `pocket_planetarium` | Pocket Planetarium | Legendary | scifi | sun sphere with four planets on orbit rings at different heights |
| 81 | 9 | `pencil_tuck` | Pencil Tuck | Common | jobs | headband with a pencil tucked over one ear |
| 82 | 9 | `cobweb_fascinator` | Cobweb Fascinator | Common | mob | small cobweb on one side with a spider charm |
| 83 | 9 | `daisy_chain` | Daisy Chain | Common | nature | ring of white-and-yellow daisies around the head |
| 84 | 9 | `amethyst_cluster` | Amethyst Cluster | Uncommon | biome | cluster of purple crystals |
| 85 | 9 | `sweatband` | Sweatband | Uncommon | everyday | terry headband with two stripes and knot tails at the back |
| 86 | 9 | `double_scoop` | Double Scoop | Uncommon | food | upturned cone with two melting scoops |
| 87 | 9 | `bonsai_pot` | Bonsai Pot | Rare | nature | shallow tray pot with a twisted miniature tree |
| 88 | 9 | `hologram_ring` | Hologram Ring | Rare | scifi | floating ring of translucent panels |
| 89 | 9 | `autumn_oak` | Autumn Oak | Epic | nature | little oak with an orange canopy and falling leaf pieces |
| 90 | 9 | `four_seasons_tree` | Four Seasons Tree | Legendary | seasonal | tree whose canopy quarters are blossom, summer green, autumn orange and snow |
| 91 | 10 | `dish_cap` | Dish Cap | Common | scifi | small cap with a tiny satellite dish |
| 92 | 10 | `leaf_pile` | Leaf Pile | Common | seasonal | heap of red, orange and yellow leaves |
| 93 | 10 | `lampshade` | Lampshade | Common | silly | pleated fabric lampshade |
| 94 | 10 | `lumberjacks_cap` | Lumberjack's Cap | Uncommon | jobs | red-check cap with folded-up ear flaps |
| 95 | 10 | `sock_nightcap` | Sock Nightcap | Uncommon | silly | a giant striped sock flopped over the head |
| 96 | 10 | `harvest_wreath` | Harvest Wreath | Rare | seasonal | ring of wheat, small gourds and leaves |
| 97 | 10 | `pogo_hat` | Pogo Hat | Rare | silly | little hat bouncing on a tall spring |
| 98 | 10 | `circuit_crest` | Circuit Crest | Epic | scifi | angular plated helmet with fin antennas and a glowing eye slit |
| 99 | 10 | `snowy_cabin` | Snowy Cabin | Epic | seasonal | little cabin with a snowy roof and chimney smoke puffs |
| 100 | 10 | `chain_reaction` | Chain Reaction Contraption | Legendary | silly | marble track, lever, bucket and bell in a chain |
