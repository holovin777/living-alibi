# Living Alibi

**First-person life simulation · Java · Spring Boot · SQLite · Godot 4**

> One city. Many lives. Your choices are yours; the world has a life of its own.

Living Alibi is an experimental open-world life simulator set in a fictional Lombard town inspired by Vigevano. Start as a child in an existing family, grow up, learn, find work, form relationships and decide what kind of life you want to live. Becoming a detective is one possible career, not the game's required objective.

Residents have independent routines, needs, relationships and economic responsibilities. The city continues to evolve across generations. The same world, people and history survive the end of a playable life.

**Status:** active development prototype. The current `main` branch contains experimental systems that still need integration, gameplay and balance testing. This is not a finished game or a public multiplayer service.

## Quick start — Linux / Arch Linux

Requirements: **JDK 21+**, **Maven 3.9+**, **Godot 4**, **curl**, **Python 3**, and Git. Maven downloads dependencies on the first build. Ollama is optional.

```bash
git clone https://github.com/holovin777/living-alibi.git
cd living-alibi
bash play.sh --check
bash play.sh
```

Already have a checkout? Close the game first:

```bash
git pull origin main
bash play.sh
```

The launcher builds the Java engine and Spring Boot server, starts the local API at `127.0.0.1:8091`, and opens the full Vigevano geographic scene. Closing the game stops the local server.

Your world is saved in `data/world.db`. **Do not delete this file to install updates.** Back it up with the game and server stopped. If startup fails, check the terminal and `data/vigevano-server.log`.

## Graphics and maps

The full Vigevano geographic city is the only supported gameplay map. The former `--wide` and `--map` options are aliases for the same launch, not different games. The older prototype remains in the source tree for regression tests; features not yet integrated into the geographic client remain incomplete.

```bash
prime-run bash play.sh
bash play.sh --preview-only
```

With Mesa/Nouveau, use `DRI_PRIME=1 bash play.sh`, not proprietary-driver prime-run. The launcher no longer selects NVIDIA automatically. External PRIME variables are inherited, and the geographic renderer enables bounded sun shadows when PRIME is requested unless `LIVING_ALIBI_SHADOWS=0` is set. OpenGL Compatibility remains the default. Use `LIVING_ALIBI_RENDERER=mobile` for experimental Vulkan rendering. NVIDIA driver and `prime-run` must already work on your system; the game does not install drivers. Check Godot's startup device or `nvidia-smi`.

The full map uses the existing `data/world.db` and cached `data/vigevano-wide.json`. Back up the save once before upgrading from the old small map, because district and facade coordinates may change. No save reset is performed. First map import requires an internet connection and Python 3.

## Your first life

On a new save, the current game intends to offer a choice of boy or girl, then links the player to a newborn in a real household. If a suitable birth is not available yet, the waiting menu advances time. Childhood, schooling and age-dependent interactions lead into adulthood. Choose a career, make friends, explore, or start a family.

Death is permanent. The world continues; after returning, the player explicitly chooses to continue, with an eligible existing child prioritized where available. Older saves may retain legacy visitor identities and family histories.

## Controls

| Key | Action |
| --- | --- |
| WASD / arrows | Move |
| Mouse | First-person look |
| Shift / Ctrl | Run / crouch when available |
| Space | Jump when available |
| E | Interact with doors, counters, entrances or travel points |
| F | Life choices / local actions |
| T | Talk to a nearby resident (or click the resident) |
| M | Map where available |
| P | Phone |
| H | Route home |
| G | Enter or exit a vehicle |
| Esc | Release the cursor / close menus |

Actions depend on age, location, health, available services and the current life phase. The active game scene is `godot/scenes/vigevano.tscn` with `godot/scripts/VigevanoPreview.gd`.

## Natural NPC conversation — optional local AI

The game includes deterministic dialogue and optional **Ollama** dialogue. A local model receives limited facts about the resident, their current mood, profession, known family links and conversation memory. It is not allowed to change game state directly.

Install Ollama separately, start its local service, then download a model:

```bash
ollama pull qwen2.5:3b
bash play.sh
```

For richer Italian and English conversations, try the larger model if your machine has sufficient memory:

```bash
ollama pull qwen2.5:7b
LIVING_ALIBI_OLLAMA_MODEL=qwen2.5:7b bash play.sh
```

The launcher checks installed models at `127.0.0.1:11434` and automatically uses qwen2.5:3b, qwen2.5:7b, qwen2.5:1.5b or qwen2.5:latest (in that order) unless explicitly overridden. It never downloads Ollama models automatically. If Ollama is installed but not running, start its service or run `ollama serve` in a separate terminal. Verify the connection with `ollama list`.

No paid API key is needed for local dialogue. Inference speed depends on your hardware. If the model cannot respond, the game falls back to scripted dialogue and logs warnings. AI replies may still be inaccurate; free-form language does not yet execute arbitrary gameplay actions. Introductions, money transfers, jobs and other world changes remain validated by Java.

## The living world

| Area | Current implementation / prototype |
| --- | --- |
| Generations | Birth, childhood, aging, permanent death, inheritance, succession, genealogy and family recognition |
| Daily life | Food, water, sleep, fatigue, health, weather, households, private spaces and expenses |
| Social life | Personality, relationships, memory, trust, parenting, family searches and dialogue |
| Work and education | Schools, qualifications, employment, engineering, maintenance and Java programming tasks |
| Economy | Shops, wages, debt, finite resources, factories, freight, businesses and property |
| Infrastructure | Water, electricity, gas, roads, transport, telecommunications and maintenance |
| Public institutions | Police, investigations, evidence, courts, municipal elections, budgets and experimental corruption audits |
| Health and wellbeing | Psychological metrics, abstract substance-related consequences, clinic appointments and chronic-condition follow-up |
| Personal interests | Religious convictions, sports clubs and competitions, creative skills and cultural fairs |
| Digital services | Phone systems and experimental Living Net portal, SIM subscriptions and local operator |

Some newer systems exist in the Java engine or the historical prototype but are **not yet fully accessible from the main Godot scene**. Named services, abstract activities and mathematical competitions are not necessarily complete physical buildings or playable activities. The map is fictional, not an exact reconstruction of Vigevano.

The Spring server currently defaults to **1,200 generated residents**, with an experimental cap of **24,000 living generated residents** (in addition to legacy named characters). The expanded city uses a 21 × 21 district grid. These settings are prototypes, not guarantees of performance or staffing coverage.

## Persistence and private server

Normal local play uses SQLite and bounded offline catch-up when reopened. The private persistent server can continue independently at the configured rate of **24 game hours per real hour**:

```bash
bash play.sh --server-only
# In another terminal, with the local server or an SSH tunnel to port 8091 available (use the same geographic map cache on both machines):
bash play.sh --client-only
```

The API binds to localhost by default. **Do not expose the current unauthenticated game-control API publicly.** Multi-account authentication, simultaneous multiplayer, account-owned family members and shared-world security are future work. Avoid running two processes against the same SQLite file.

## Architecture

```text
Godot 4 — first-person client, local visuals and interaction
    │ HTTP / JSON
Spring Boot — authoritative action validation and game session
    │
Java simulation — residents, calendar, economy, institutions
    │
SQLite — persistent world, identities, transactions and history

Optional Ollama — local dialogue generation (no authority over world state)
```

| Directory | Purpose |
| --- | --- |
| `src/main/java/` | Core Java simulation |
| `src/test/java/` | Core smoke tests |
| `server/` | Spring Boot API and integration tests |
| `godot/` | 3D first-person client |
| `docs/` | Design notes and subsystem documentation |

## Development and validation

```bash
mvn clean test
mvn -DskipTests install
mvn -f server/pom.xml test
```

The launch script builds the game but does not run the entire regression suite. Test results, client integration and performance must be verified separately. Current priorities are fixing startup and UI regressions, ensuring consistent family and resident state, validating persistence, improving buildings and NPC navigation, and connecting all new engine systems to the active scene.

Further reading: [Godot client](godot/README.md), [city expansion](docs/CITY_EXPANSION.md), [economy](docs/ECONOMY.md), [industry](docs/INDUSTRY.md), [dialogue](docs/REALISTIC_DIALOGUE.md), [roadmap](docs/ROADMAP.md). Older subsystem documents describe earlier development stages and may not reflect the latest implementation.

English and Italian are the supported interface languages; some text is still untranslated. Earlier development notes and version history are available in the [previous README](https://github.com/holovin777/living-alibi/blob/a84daf56bceaf904185ade64ed729e5e712d51a7/README.md) and Git history.

## Project vision

Build a believable, persistent city in which residents have their own lives and the player is not the center of the world. Improve realism gradually without taking away important personal decisions from the player.

No open-source license has been selected; see the repository for its current licensing status.


### A lost child can ask for help

When playing a linked child aged 3–17, tell a nearby resident in Italian
`Mi sono perso` or `Non trovo i miei genitori` (English: `I'm lost`).
Safety requests bypass ordinary NPC conversation limits. Most adults,
including police, help and report a missing child; a few may be unwilling or
unable to assist and direct the child to someone else. Reports start the
existing parent/police search. An actual sighting provides a last-known district,
not a live position. After an officer finds a child, the case remains in
`WAITING_FOR_FAMILY` until a parent physically arrives in the same simulated
space. Available parents can interrupt work and travel to the reported district.
The officer stays assigned during the reunion phase, and the arriving parent
has a short reunion window. No character is teleported. A previous incorrectly
closed report can be reopened by asking for help again.

### Medical counter conversations

On-duty pharmacists, doctors and nurses offer a greeting to nearby customers.
Italian requests such as `Voglio le pastiglie` prompt clarification; fictional
recovery kits and existing medical services can be requested in dialogue.
Explicit confirmation (`confermo il kit`, `confermo assistenza`, or
`confermo la visita`) uses the existing eligibility, cost and time rules.
The game does not prescribe real medicine. No purchase follows a vague request.

### More natural conversations

Residents allow longer exchanges based on sociability, friendship, family,
work and urgent needs. Public-facing staff can initiate a greeting and have
longer service conversations. A willing resident may finish a brief reply
before resuming their schedule, without erasing their work activity.
Ollama is still optional and cannot change the authoritative world state.

### Physical bus approaches

Municipal bus stops now use collision-checked local through lanes. A visible
bus approaches and departs over several seconds, with a stationary boarding
phase and a moving collision footprint. If no clear lane fits, the kiosk
service remains instead of placing a vehicle in an isolated parking bay.
These are local street segments, not yet continuous cross-district bus routes.

### Street traffic presentation

Traffic cars have four compact body styles, more paint colors, rolling wheel
rims and smoother acceleration. They yield to visible municipal buses.
Lightweight road-edge state is retained during local chunk streaming; cars
on unloaded roads are not yet simulated continuously or saved to SQLite.
Core streets still use bounded loops where no safe through junction exists.

### Imported vehicle models

The main Godot city scene uses four bundled Kenney Car Kit glTF models (sedan,
sport hatchback, van, SUV), with animated wheel nodes and a revised first-person
dashboard. The original models are CC0; see `godot/assets/vehicles/CREDITS.md`.
No network download is required at launch. These are stylized game assets, not
photorealistic vehicle interiors. Driving still uses the existing road-leg system.

### Driving in a born life

A linked adult can buy the existing used car at the workshop for 180 EUR,
using their own savings, and enter it with E near the parked vehicle. F opens
purchase, fuel and service choices. Choose an adjacent road with number keys
while seated, then W/S, A/D and Space. Children cannot use the car system.
The same fuel/condition rules apply; the legacy visitor remains inactive.
Driving is still a short lane preview with a server-confirmed district arrival.

The first real-map launch needs OpenStreetMap data. Wide mode downloads 16 tiles sequentially, trying three public Overpass endpoints (including ovp.dresel.systems for Europe) and subdividing failed tiles at most twice. Completed tiles are cached under data/*.tiles-v2 and reused for up to seven days on retry; a completed map is never replaced by a partial extract. A valid cached map is reused offline; a failed first download never resets SQLite. `bash play.sh` always opens the full map; the smaller map is no longer selected by the launcher.

Offline alternative for map preparation: obtain a regional OSM PBF from https://download.geofabrik.de/europe/italy/nord-ovest.html (or another extract covering the full bounding box). With osmium-tool already installed, run `LIVING_ALIBI_OSM_PBF=/path/to/region.osm.pbf bash play.sh`. The clip is converted using the same importer. The game never downloads the large regional PBF or installs system packages automatically.

Geographic mode: Esc opens the local game menu while on foot. The world keeps running. The menu includes character, actions, phone, outdoor map, master volume saved locally, and exit. Synthesized footsteps, door effects and nearby ambient sounds reuse the original TownAudio sound engine; no additional downloads. NPC speech is not yet voiced in this mode.

Geographic HUD shows authoritative health, hunger, thirst, fatigue and hygiene. Hunger/thirst/fatigue increase as needs worsen. F3 toggles the original diagnostics. T opens a conversation panel with per-resident session history, optional system Italian TTS, and bounded attention. Procedural rounded resident models use shared low-poly meshes and hip/shoulder pivots; no new downloads.

Geographic dialogue uses immediate state-aware replies for simple recognized greetings, with optional Ollama for more complex conversation. The default model request budget is 90 seconds (override with LIVING_ALIBI_DIALOGUE_TIMEOUT, 3–120), output is limited to 128 tokens, and Ollama is asked to keep the model loaded for 15 minutes. The server logs dialogue duration without recording the text in the log. NPC farewells explicitly end the conversation.

Geographic controls: E interacts with buildings; G interacts with parked motor vehicles for adults, including linked/reborn adults. Near a parked vehicle the HUD shows the control and E no longer silently enters a district unless a known facade entrance is within reach.

### Adult test world
`bash play.sh --test-adult` starts the legacy adult directly in an isolated SQLite save (`data/test-adult.db`), reusing the cached geographic map. This is a development aid for testing transport and the existing adult interactions; normal life still uses `data/world.db`. Death and subsequent rebirth can still occur in this test save. It is not a fix for feature parity between life modes.

Linked adult geographic driving uses the existing vehicle and police systems with the living citizen's location, health and wallet. Children cannot use this adult driving path. This change does not add purchase, licensing or passenger menus for linked adults.

Geographic driving remains road-graph assisted: A/D queues the next available left/right junction rather than steering freely off-road. Custody now has a dedicated provisional interior and F wait action for both adult modes. An empty message in an otherwise valid drive response is normal.

Geographic manual vehicles now use continuous steering in the map's metric coordinates, independent of directed road edges. Java checks swept vehicle footprints against exported OSM building polygons and map bounds. NPC routing still uses the road graph. This is a simplified planar model (no suspension, terrain elevation, water physics or full traffic collision yet). Map detail v9 regenerates from cached OSM XML and renders explicitly mapped pedestrian areas as paved polygons. Building facades, missing heights and fictional district assignments remain approximate; the map is not a photorealistic or surveyed replica.

The city map (M) also displays approximate geographic latitude/longitude calculated using the import projection and selected named OSM landmarks. Compare these coordinates with OpenStreetMap to identify discrepancies. The map is still not a surveyed replica; the road graph and gameplay districts are separate.

Custody allows walking inside the enclosed cell, including for linked adults, while the authoritative server continues to forbid exiting. The cell has solid walls, ceiling, bars and furnishings; F still opens the custody wait action.

Custody activities (F): meals, drinking, washing, resting, reading and exercise affect the living character's needs and use game time in local mode. Availability uses persisted game-clock cooldowns. T asks the duty desk about the current sentence stage; an existing on-duty officer is visible in the corridor if present at the office. Replies are scripted, not Ollama conversation; other prisoners, full court and prison routines remain future work.

Context actions: geographic F limits selected service actions to the appropriate interior (home, cafe, clinic, office). More life actions expands administrative and travel options. I shows carried items and permanent tattoo records. Fictional tattoo studio at PORTICI offers salon designs; prison sentence offers fictional prison-only designs. Linked adult exposure actions now require and consume a carried item. Market purchases supply caffeine, alcohol and nicotine. A separate abstract fictional encounter may offer one generic contraband item; no real substance or sourcing is modeled. All player exposure requires possession. No free player exposure via the garden endpoint. Tattoo marks are saved text records, not rendered body textures yet.

The geographic HUD displays positive needs: Satiety = 100 − hunger, Hydration = 100 − thirst, Energy = 100 − fatigue. Java simulation values and saves are unchanged. Esc → Language chooses English or Italiano, persisted with the existing language settings. The status HUD, pause menu and custody action labels are localized; older geographic panels and some server messages still require translation migration.

Geographic navigation: M opens a centered, zoomable city map; wheel zooms, drag pans, click selects walking route, C centers player, O fits whole city. N toggles the north-up minimap; it shows nearby OSM buildings, roads, rail, water and route, with an oriented player arrow. The map reads cached chunk geometry and suppresses overlapping labels. Historic-center facade trim and shutter colors are procedural approximations; actual building footprints and heights remain unchanged.

Fictional Piccolini prison: ordinary simulated sentences use distinct cell and recreation yard scenes. F/E admits the player during fictional recreation periods 09:00–11:00 and 15:00–17:00, F can wait until the next period, and E returns to the cell. The yard permission is stored with the sentence and ends when the period or sentence ends. Existing convicted NPCs can appear in the yard; no inmates are invented to fill it. Temporary detention uses the office anchor; prison and subsequent release use the fictional Borgo Sud district anchor, not the real prison coordinates or a surveyed facility.

Custody conversations: approach an on-duty officer or a fictional institutional duty actor, or a sentenced resident in the yard, and press T. Distance and actor availability are checked server-side. Inmate conversation uses optional grounded Ollama with scripted fallback and saved conversation history; duty-officer answers are scripted. Prison cell menu adds abstract book delivery and paid chores; these are timed menu actions, not separate library or workshop interiors yet. No fictitious convicted citizens are added to fill an empty yard.

Duty officers now use grounded optional Ollama for non-scripted conversation, with contextual offline responses and authoritative sentence information. Custody speech provides a separate speaker field and spoken text so the name is not read aloud. The fallback institutional officer has a police outfit, not a civilian shirt. The fallback actor remains a fictional service role, not a persistent full citizen.

Custody introductions: an officer or prisoner is anonymous until introduced; the service actor has a stable fictional identity and uses the saved introduction flag. Reopening chat preserves the learned speaker label. Narrow sentence and yard intents no longer intercept everyday work questions; ordinary conversations use Ollama when available. Custody Ollama HTTP status and elapsed time are logged without dialogue content.

Dialogue troubleshooting: default Ollama request budget is 90 seconds (configurable via LIVING_ALIBI_DIALOGUE_TIMEOUT, capped at 120); Godot waits 145 seconds. Custody prompts use a smaller context and shorter history. A failed model reply produces a retryable system error rather than pretending the NPC misunderstood. Test actual generation independently with `ollama run qwen2.5:7b 'Rispondi in italiano: come stai?'`; inspect `grep -i ollama data/vigevano-server.log`. Model selection at launch only checks installed models, not inference. The synchronized game session can still pause server ticks while waiting for inference.

Prison recreation update: the fictional yard is now 34 × 26 metres with a garden, benches, a marked exercise court and a covered reading/work area. F offers reading and paid chores in the yard as well as existing activities; these remain menu actions rather than animated jobs. In prison, F shows a dedicated €5 tattoo section with cash balance, available designs and permanent-mark warning; I lists saved tattoos. Separate library, canteen, workshop and visiting-room interiors are not yet implemented.

Dialogue and body preview: length-limited Ollama replies retain only complete sentences, or return an unavailable response if none is complete. System TTS selects a stable voice, pitch and speaking rate by resident ID for the selected language; different residents can still share an installed voice. F shows tattoo sketches before permanent purchase; I lists saved marks with an illustrated forearm, placement, origin, quality and day. These are individual 2D previews, not a rendered 3D body or combined skin texture.

B toggles a first-person raised-forearm inspection with decals from saved tattoos; I also has an inspection button. This is a camera-attached 3D inspection model with illustrative skin and automatic display slots, not a full articulated body or saved left/right placement. Local tattoo actions advance up to 20 game minutes in custody or 30 in the salon; persistent-world actions remain immediate. Prison yard illumination is reduced and inmate recreation rotates between walking, exercise and rest by game time. Artist appointments, selectable tattoo placement and mirrors are still pending.

Exterior district and intercom labels are now contextual HUD prompts rather than floating world text; property and construction signs are fixed boards. Geographic HTTP errors report the endpoint/action and server reason without logging player dialogue. Piazza Ducale uses the mapped OSM square polygon for stone paving and decorative arcade relief on nearby facing facades; existing walls and collisions remain unchanged (not walkable arcades or a landmark reconstruction yet). At night the sun halo is suppressed and active nearby fire smoke is identified in the HUD.

Justice and population: new player cases require witnessed evidence and corroboration before detention and conviction. Named testimony persists in the existing save ledger. Geographic vehicle incidents use nearby simulated outdoor witnesses and approximate building occlusion; other legacy actions still use scene-level observations. This is a fictional simplified evidence model, not a full court or camera system. Adult residents now have individual sleeping schedules and some take late-evening outings. The prison menu reports actual sentenced residents, with up to 12 other inmates in the recreation area; no inmates are fabricated merely to fill the yard. The increased population target is an experimental one-time expansion of existing saves, not a guarantee of frame rate or simulation speed.

City exploration: P opens a smartphone home screen, Luoghi lists 15 simulated destinations and their approximate distance, and Indicazioni sets a walking route. The map marks those destinations; mapped nearby facades may receive fixed signboards. An adult linked character can now enter a service or register arrival at a public destination after walking to its anchor and pressing E, without a separate abstract travel action. Bar Centrale has opening hours 07:00–21:00, cafe furniture and a focused F ordering menu. These are simulation venues and approximate map anchors, not a verified directory of actual Vigevano businesses. The population target is now 5,000 persistent residents, configurable via LIVING_ALIBI_POPULATION on either launcher up to an experimental 24,000 live-resident ceiling (20,000 target leaves birth headroom); existing worlds receive one-time immigration. Nearby outdoor projection allows up to 96 genuine actors, with more varied daytime outings and collision-aware dispersion. Performance and full-city population scaling remain unverified; no decorative crowd is used.

### Commercial venues and historic centre

The city directory now includes seven independent fictional venues: pizzeria, gelateria, restaurant, pharmacy, barbershop, supermarket and hotel. Their place IDs are appended to preserve older ordinal-based save data. Existing eligible workers migrate to their relevant workplaces; staffing and staggered shifts determine service availability. The local F menu checks actual staff, opening hours, cash and shared inventory. The hotel is currently a reception/rest service with eight daily room slots, not separate overnight bedrooms. Restaurant food and supermarket supplies use the existing retail ledger; there is no separate supply-chain inventory per building yet. Barber changes are saved in the existing appearance-service ledger; visible hair changes on the linked body are not implemented. The pharmacy offers a limited fictional basic-care service; the full clinic prescription workflow is not yet migrated.

Street names use small wall-mounted plaques where a suitable nearby mapped facade exists; no street-name poles are generated. Piazza Ducale uses richer decorative arcade relief, columns, cornices, window pediments, lanterns and a world-aligned ornamental pebble paving shader. Mapped church walls facing the plaza receive an approximate Baroque frontage. This is an artistic procedural interpretation, not a surveyed reconstruction; existing walls still block passage through the decorative arcades. Actual landmarks, exact historic frescoes, the bell tower and full cathedral model are still pending.

Map detail v10 reconciles routing edges against solid building footprints. Explicit straight `tunnel=building_passage` ways through suitable convex buildings receive an open ground-level passage and an upper-floor bridge; other conflicting graph edges are disabled. The launcher reimports cached XML automatically. Private homes no longer display room-name wall text; F prioritizes food, water, rest, waking and leaving, and the client waits for refreshed household state after actions. Manual waking now follows each adult's actual sleep window. The geographic launcher checks core scripts before starting Java. Full verification in Godot remains pending.

### Grocery bag and home storage

For linked adult characters, K opens the grocery bag (12 item units), also accessible through I or the home F menu. Supermarket purchases go into the bag without immediately satisfying hunger. At your own home, unload all or move individual items between the bag and fridge/pantry. Existing food and water counts are retained as household supplies; extra ingredients are saved by resident and home unit in the persistent ledger. Recipes appear when all ingredients are present. Automatic basic meals still operate at home to support offline life. The bag is provided by default, without a separate purchase, and the refrigerator is a static 3D model with menu-based storage, not an animated container. No spoilage, weight or individual packaging simulation yet.

### Free-driving controls
W/up accelerates, S/down brakes before reverse, A/D or left/right steers continuously, Space is the service brake, Shift is the handbrake, G exits when stopped. Steering recenters when released and has less travel at higher speed; wheelbase differs for cars, heavy vehicles and two-wheelers. The authoritative server uses swept oriented vehicle footprints against mapped buildings. The Godot client targets 10 input requests per second (actual rate depends on server latency) and interpolates confirmed poses without extrapolating through walls. Nearby traffic snapshots no longer need to be canceled on every drive input. World persistence occurs on district changes, fuel consumption, damage, and motion checkpoints about every two seconds, rather than every input. This is a kinematic free-driving prototype; suspension, tire-slip physics, exact parked position persistence, and full authoritative moving-vehicle collision response remain incomplete. Existing saves need no reset.

Arcade handling update: free-driving inputs now integrate longitudinal speed, steering, yaw and lateral slip in small physics steps (up to 120 substeps per second of simulated motion). Space brakes; Shift with steering allows a controlled slide. Vehicle-specific acceleration, braking, wheelbase and visual chassis roll/pitch are included. Fresh nearby traffic snapshots provide approximate oriented vehicle collision obstacles; the system does not yet exchange collision impulses with moving NPCs. Still first-person and Java-authoritative. No external mod is required. This is not a full tire/suspension rigid-body simulation; performance and play feel require validation on the actual client.

Occupied civilian cars: in first-person view, G selects a nearby visible resident-driven `npc-car` in front of the player. Java revalidates the real driver, car and proximity; the driver leaves the trip, keeps their identity, and becomes a witness under existing justice rules. The vehicle retains its fuel and condition. The displaced driver remains at the roadside for five simulated minutes before resuming life. This is a fictional immediate seat transfer, not a door-opening or physical ejection animation. Buses, service vehicles and police vehicles are not covered by this new action. Client interpolation can temporarily disagree with the server's position; a rejected interaction does not transfer the car. Existing saves are retained.

### Pedestrian traffic and emergency response

Traffic injuries can end a resident or player life through the existing permanent-life system. Generated residents with sufficiently low health are queued for a municipal ambulance; linked adult players can also be transported. One crew responds using fuel and municipal funds, travels to the incident district and returns to the clinic with the patient. Waiting cases expire if no crew becomes available. Marked OSM crossings are exported to Java; careful adults avoid unmarked road intersections on short leisure walks while less careful residents can cross them. Nearby fallen models use a five-body rigid-body proxy with pin joints and a stylized blood stain, with a lightweight animation for distant residents. F8 toggles background music; F9 while driving cycles three original synthesized tracks (Ambient, City Jazz, Night Drive). No downloaded assets or mods required. Traffic injury checks still use periodic authoritative positions, not a fully synchronized multiplayer rigid-body world. Ambulance pickup is district-level, not an animated stretcher or hospital interior admission. The ragdoll is a procedural proxy, not a fully rigged human skeleton. Runtime and test verification is required.

### Vehicle presentation and controls

H plays an original synthesized horn. L cycles automatic/on/off headlights; Z and C toggle left/right indicators, X toggles hazards. The cockpit displays the indicator and engine warnings. Moving NPC traffic has emissive front, brake, reverse and turn lamps, with braking inferred from rendered speed and turning inferred from rendered heading; imported wheels with supported wheel node names rotate with travel. Low-condition vehicles emit stylized smoke when their condition is available. Player headlamps illuminate the road; NPC lamps are emissive mesh proxies to limit GPU cost. The horn, light and indicator switches are local client effects, not yet persistent server state or NPC reaction triggers. No mesh deformation is included. Smoke test: `godot --headless --path godot --script res://tests/GeoVehicleEffectsSmoke.gd`.

Vehicle damage now changes arcade acceleration, maximum speed, braking and lateral grip using the saved condition; at condition below 35, the cockpit shows stylized windshield cracks and engine smoke. A confirmed collision plays an original procedural impact sound. Nearby pedestrians briefly turn toward horns or accident scenes and gesture; this is a client presentation reaction, not a server-side change to their life schedule or an automatic police report. Damage is aggregate rather than per-panel or per-tire; no independent punctures, mesh deformation, explosions or physical suspension are included in this update. Regression tests were added for degraded driving and cockpit repair reset; execution remains to be verified.

### Component damage and exact parking

Java stores separate front/rear/left/right body damage, windshield damage and four tire puncture flags in the persisted ledger. Component damage follows owned-car, resident-car or reserve-vehicle identity; heavy vehicles use four abstract wheel positions, and two-wheelers remain on the aggregate model. A collision assigns damage approximately using direction and steering (not per-mesh contact). Punctured tires reduce grip, braking and maximum speed. The existing owned-car workshop service clears component flags. Godot displays tire warnings and glass damage in the cabin and stylized panel/flat tire proxies on parked owned cars. These proxies are not actual mesh deformation. The geographic owned compact car now saves its exact x/z/heading at parking and periodic driving checkpoints; legacy saves without a pose use the district fallback. Stolen vehicles still follow the existing recovery-on-exit rule, and buses/motorcycles retain district parking. Tests cover ledger copies, repair reset, wheel grip and parking pose; runtime verification is pending.

### Arcade suspension and boarding

The Java drive model now integrates four independent damped spring states at its existing physics substeps. Acceleration, braking, lateral load, collision impulses and punctured tires change the chassis pitch, roll and height; the Godot first-person cabin interpolates the resulting heave. This is a flat-world arcade suspension, not a raycast-wheel contact solver, and the roughness term is procedural rather than measured road elevation. The driver-side cabin door and mirror now animate during entry and stopped exit, with a short camera settling movement. Imported front-wheel nodes with supported names steer as NPC cars turn. Exterior compact-car door meshes, visible driver boarding and terrain-dependent wheel contact remain incomplete. Independent Java suspension assertions passed in a standalone javac harness; full Maven and Godot tests still need execution.

### Geographic conversation and vehicle handling

Opening a nearby conversation (`T`) announces the NPC to the Java session. A bounded, in-memory conversation lease keeps an available pedestrian in place while the player types; urgent needs, injury, custody, NPC patience and leaving the area still take precedence. The world clock and other residents continue. Closing the dialogue releases the lease on the next nearby refresh. The HUD uses the authoritative NPC position as well as the rendered position for the talk range.

Cars, buses, trucks and light vehicles now have distinct reverse limits and steering response; handbrake deceleration also reflects grip and vehicle type.

### Experimental 20,000-resident city

The geographic launcher now defaults to 5,000 as an experimental population expansion. It creates a consistent SQLite backup before the first launch at each requested population target (for example `data/world.before-population-5000.db`). Close the game and server before restoring a backup; restoring it also discards subsequent progress. Lowering the target alone never removes existing residents. For a separate adult test save, run `LIVING_ALIBI_POPULATION=20000 bash play.sh --test-adult`. To expand the normal saved world after backing it up, run `LIVING_ALIBI_POPULATION=20000 bash play.sh`. Immigration is one-time and does not replace the player or resurrect deceased residents. Old and new resident IDs persist together. Large public scenes use bounded social contact circles; no NPC is fabricated by Godot. The 96 nearby-actor rendering cap remains. Job assignments for immigrants use existing professions and locations; individual employer capacities, economy balance, SQLite costs and sustained 20k simulation throughput still require benchmarking. Lowering the setting does not delete immigrants.

### Local diagnostics

The normal geographic launcher records the current Godot session in `data/godot.log` and the Spring server in `data/vigevano-server.log`. F3 toggles diagnostics without hiding the health and needs panel. `Life status:` lines report the actual server health, life phase and needs; the birth-choice phase displays unavailable values rather than pretending a character is alive. Both logs are replaced on a new session; copy them after reproducing a problem.

Birth waiting advances the full simulation, not just a clock. Natural automatic births are evaluated every 30 game days, and a seven-day wait does not guarantee an available newborn. `Birth wait:` logs show request start, simulated progress and completion. City chunks are prefetched near boundaries, one per normal streaming update; spawn/teleport still loads the immediate neighborhood synchronously.

The random-birth choice screen now exposes only `Nasci ora` / `Be born now` after any required first-life or succession choices. If no eligible existing household or unpaired couple remains, the explicit action immigrates two adult NPCs and creates their newborn in the same transaction. It does not advance the clock or resurrect deceased residents. The server logs the living population and eligible-parent count when this fallback is used. Population/ID capacity still applies; childhood time advancement remains separate.

### Shared childhood welfare
Every generated child (not just the active character) is checked for a living parent or caregiver. Grandparents are preferred over residential care; residential units share one NPC caregiver for up to six children. A census at half-hour boundaries and after committed local actions repairs missing placements. Existing food, water and household cash are used for care and gifts. Children play at home and households celebrate birthdays, Christmas, New Year and the spring festival on the fixed game calendar. This is a simplified simulation: staffed facilities use ordinary residential interiors, caregiver salaries and full shift scheduling are not yet modeled, and care capacity may be exhausted. No new graphics for public holidays or playgrounds are included in this change.

Family scenes expose household child counts and care-home status, plus calendar holidays and birthdays. Godot builds shared-room furniture, toys, seasonal decorations and small playgrounds on mapped park polygons with clearance checks. Piazza Ducale receives temporary decorative festive lights. The public playground props are scenery rather than a new networked minigame. Residential carers receive a €30 daily payment when on duty and municipal funds permit; the reserve is respected and payments are persisted once per day.

School community: pupils meet classmates by age group at school recess and in parks, building persistent relationships and social skill. School is open on weekdays 08:00–13:00 outside the simplified summer and Christmas breaks. The active child may go to school through the life menu, enter at the school entrance, attend one funded lesson per day and join peer activities. Full classroom assignments, player-controlled playground animations and detailed holiday curricula remain future work.

School assignments: attendance now issues a daily subject-specific homework question. At home the player chooses one of three answers; grades (4–10), completed/missed homework and skills persist with the resident. NPC pupils complete homework autonomously according to aptitude and condition. Missed assignments are counted when the next assignment is issued. This is a small procedural question bank, not a complete Italian school curriculum.

Youth activities: the child menu exposes existing sports, creative practice and hobbies. The library coding club offers persistent membership, one session per day and technical skill growth; eligible autonomous children may enroll and travel to sessions. A child can invite one willing friend after school, with arrival simulated by the normal travel routine and a shared-play action when present. Guest housing is unchanged. Home visits are currently initiated by the player; guest rendering is limited to the active household and free-form guest dialogue is not yet integrated.

Teen life: from 13, household chores can earn a small reward from an available parent or caregiver, and career interests can be selected. From 16, optional library shifts run for 30 consecutive simulated minutes outside school hours; €6 is transferred from the library budget only on completion. NPCs choose interests according to aptitude and may autonomously take shifts or help at home. These are simplified fictional youth activities, not a model of Italian employment law or a replacement for adult jobs. Career interests persist but do not grant diplomas or guarantee a job.

Adulthood does not automatically change a resident's housing. Both natural and accelerated adulthood preserve the family home; living with parents has no maximum age. The geographic home menu shows parental requests and permits acceptance or refusal; contributions are transfers from existing cash, not compulsory rent. Moving out remains a separate housing decision. Automatic eviction, a wider rental market and invitations to visit parents after moving are not implemented by this change.
