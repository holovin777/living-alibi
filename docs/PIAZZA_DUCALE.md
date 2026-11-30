# Piazza Ducale — survey-led landmark reconstruction

Status: production specification with provisional procedural geometry, not a surveyed model. Target: present-day Piazza Ducale, Vigevano, at 1 Godot unit = 1 metre. Visual fidelity takes precedence over a GPU-specific polygon budget.

## Reference baseline

- Comune di Vigevano: https://comune.vigevano.pv.it/vivere-il-comune/luoghi/piazza-ducale/
- Regional heritage inventory: https://www.lombardiabeniculturali.it/architetture/schede/PV230-00228/
- Municipal paving plan (numbered porticoes, street connections, pavement pattern): https://comune.vigevano.pv.it/wp-content/uploads/sites/182/2026/02/piazza_ducale.pdf
- Cathedral inventory: https://www.lombardiabeniculturali.it/architetture/schede/PV110-00026/
- Piazza and castle: https://www.vigevano.it/index.php/story-telling/2996-la-piazza-e-il-castello

Documented nominal rectangle: 134 x 48 m; three arcaded sides, 84 columns with varied capitals; concave cathedral facade at the eastern end; castle stairs and Bramante tower at southwest. Paving has light and dark stones and a distinctive geometric design. The municipal document describes closure to motor traffic. Do not infer exact individual bay dimensions, facade heights, tower placement or survey accuracy from the nominal rectangle alone. Measure from a georeferenced plan and licensed reference imagery. Reference URLs are not permission to redistribute photographs or drawings.

## Existing implementation and blockers

- tools/import_vigevano.py recognizes OSM way 33439855 as Piazza Ducale.
- godot/scripts/VigevanoPreview.gd builds chunk-wide solid OSM walls and calls GeoArchitecture.facade(feature, ducale).
- GeoArchitecture._arcade explicitly creates decorative relief on solid walls. Its approximate bay spacing and columns are not real walkable porticoes.
- GeoArchitecture._church_front produces an approximate planar frontage, not the actual concave cathedral.
- GeoSquarePaving.gdshader is driven by the footprint's projected extents; use the municipal plan for a bespoke pattern.
- Existing chunks, collisions, navigation and Java service entrances must agree after replacing any geometry. Do not place duplicate generic and custom buildings over one another.

## Current implementation update

Independent cafe shelves: water and bread are now stored by employer account in the existing persistent stock ledger. A paid wholesale transfer moves actual inventory out of the market into the cafe, credits the market and debits the cafe. Capacities are 48 water and 32 bread; startup purchases up to eight portions each and regular purchases at the existing replenishment times. Indoor orders, terrace orders and autonomous customers now consume the cafe shelf, not the market shelf. The generic per-account shelf API is tested with a second independent test account, but only Bar Centrale is registered as a playable cafe. Wholesale costs and menu prices are provisional; competition, independent ownership of multiple mapped cafes and separate coffee inventory still need implementation.


Bar Centrale finance: the cafe now has its own bar-centrale employer account. A one-time migration transfers 20% of available retail cash (up to 300 game euros) from shop-assistant into it when the account is absent; zero balances are preserved. Indoor linked-adult orders, autonomous cafe customers, terrace sales and coffee replenishment use the separate account. In staffed worlds Barista is a funded role managed by the existing payroll, arrears, suspension, business acquisition and governance systems. A suspended cafe cannot serve or send terrace workers. The starting capital split and existing prices/wages are provisional balancing choices; no new cash is minted. Shared water/bread stock, legacy non-staffed wages, a separate per-OSM-business ledger, competitive pricing and reviews remain outside this pass.


Order-specific waiter projection: a pending terrace order takes priority over the ordinary rounds and targets its exact table from the saved chair ID. During the last two preparation minutes the worker carries the selected espresso, water or bread prop; while ready the worker faces the table and performs a simple serving gesture. Collection stores a short-lived cleanup/return marker for the same table; the tray becomes empty and the worker returns to the entrance. This remains an approximation: the server's economic collection is not conditional on the visual worker's arrival, and no separate dirty table mesh or actual cleaning prop is created. The visual trip requires at least two eligible baristas and a verified straight route under 45m; otherwise the existing menu works without the waiter animation.


Terrace order lifecycle: ordering creates a saved pending record scoped to the player's incarnation and exact chair ID. The seat is excluded from NPC allocation until the order expires, is cancelled or is collected. Preparation takes three simulated minutes; the player reopens F and collects/pays when ready. The order expires 15 minutes after readiness. Collection revalidates staffing, stock, weather, funds, proximity and the exact seat, then atomically debits the player, consumes the item, credits the cafe and removes the pending record. Cancellation/expiry do not charge or consume inventory. No stock is reserved during preparation, so an order can become unavailable. The existing waiter round remains independent of the order and no specific physical delivery or table cleaning animation has been implemented. Persistent worlds advance normally; nonpersistent orders advance preparation time immediately.


Terrace waiter rounds: when at least two real Bar Centrale baristas are on duty, one worker can be projected outdoors with the existing identity, apron and a tray with cups. The other remains inside. A deterministic 24-minute round approaches a safe table-side point, pauses, and returns; outdoor projection is suppressed in bad weather and when the worker is sick, traveling or injured. The entire straight route from the mapped service entrance must be collision-free and no more than 45m, so no rounds appear if that logical cafe is not near a reachable terrace. Indoor projection excludes the same worker during the round. Godot interpolates the target using its collision-aware pedestrian motion. This is a visual service round, not a new job contract or a timed delivery of a specific order; payment remains the immediate server-validated action introduced previously.


Terrace service: F while seated shows the server-provided espresso, water and simple bread snack menu. Java validates proximity to a free chair approach, weather, adult/walking state, opening hours, present barista, inventory and funds before transferring money and decrementing stock. The current service is provided by the existing fictional Bar Centrale account (not real mapped business accounts). The server validates the approach rather than a persisted seating reservation. Service is immediate in persistent mode and advances five minutes in nonpersistent mode. No physical waiter approach, tray animation or delayed delivery has been implemented yet.


Player terrace seating: E near the aisle side of an available outdoor chair changes the first-person camera to the seated eye height and faces the table, reusing the home seating controls. E, Space, movement or G stands up; the physical body stays at the aisle to avoid embedding the capsule in the conservative furniture collider. The client checks the authoritative nearby NPC snapshot for occupied seats and stands automatically if the seat becomes occupied, the weather closes the terrace, the player is displaced or the connection is lost. This is local visual seating, not a server reservation, and does not yet make purchases at the actual mapped business. The helper is exercised in the presentation smoke test.


Outdoor seating projection: the TSV export includes the two chair locations derivable from each previously placed terrace table. Java selects actual adult outdoor free-time residents near the historic-centre anchor, deterministically assigns at most one per chair, and checks an unobstructed approach with pedestrian crossing rules. Rain/snow, closed hours, displacement, emergency and player control exclude assignments. Godot uses the same actor IDs and seated pose; standing guests return to the aisle side of the furniture collision. This is a visual leisure assignment, not a persistent booking or a simulated purchase at the mapped real cafe. Guests may snap into a seat, and the actual coverage depends on the distance between the logical centre anchor and imported terrace coordinates. Waiter jobs and player sitting remain separate work.


Cafe customers: once per 15 simulated minutes after normal NPC movement, present adult free-time guests can buy water, bread or espresso according to needs and available stock. A single staff scan limits service to four customers per on-duty barista per interval (maximum 16). Money transfers to the existing shared retail account and purchases are limited to one per citizen per day. The player-controlled adult is excluded. Interior projection assigns the first eight cafe guests to the existing eight chairs, with a seated pose and simple arm movement in Godot; later guests stand in the central area. Seating is visual, not a persistent reservation; outdoor terraces, waiter roles, drink props and individual venue accounts remain unimplemented.


Cafe economy pass: the existing fictional Bar Centrale now consumes finite coffee inventory for espresso orders, and the stock persists in the existing industry ledger. Paid replenishment at 08:00, 12:00 and 16:00 uses the shared retail account and regional supplier; no money is created by restocking. In staffing-enabled worlds service requires a present, healthy barista on duty. Legacy small worlds retain their previous opening-hour behavior. The geographic service status exposes actual staff and on-duty counts. The existing cafe purchase, rest and conversation actions remain intact. This is one simulated cafe, not a per-OSM-business mapping: terraces, outdoor seating animations, individual ownership, and waiter jobs are still separate work. Gameplay stock capacity and import cost are provisional balancing decisions.


Outdoor cafe pass: importer detail version 14 collects mapped cafe/bar/restaurant nodes unless explicitly tagged outdoor_seating=no. Ducale enrichment v6 proposes at most four two-seat tables per mapped business, constrained to the square and away from existing graph routes, buildings, arcade columns, lamps, trees and benches. Furniture geometry (iron legs, chairs, cups and coffee) is batched in Godot; the same conservative 1.8m footprint is exported to Java and a static collision box is installed locally. These are provisional layouts, not a survey of licensed terraces. No business names or locations are fabricated when the cache has no POIs. An OSM refresh may be needed for old extracts. No NPC seating, cafe service, purchases, opening hours or employee assignment has been added in this pass.


Historic square lighting and paving: detail version 13 imports OSM street-lamp nodes; Ducale enrichment v5 uses mapped lights within the square, or conservatively proposes edge positions away from routes, buildings, columns, trees and benches when none are mapped. The procedural cast-iron three-globe fixture is inspired by the 1911 supports described by https://www.vigevanowelcome.it/luoghi-vigevano/piazza-ducale/ and municipal lighting plan https://comune.vigevano.pv.it/wp-content/uploads/sites/182/2025/10/PRIC-Progettazione-1.pdf. It uses the existing streamed nighttime light pool; fixture shapes and provisional placements are not surveyed and are visual-only. The paving shader now uses darker and lighter river-pebble colors and an approximate radial rosette, not an exact tracing of Moretti's pavement. Cached extracts may lack street-lamp nodes; refresh is optional, not required for provisional lighting. Café furniture and its collisions remain a separate pass.


Castle precinct landscaping: importer detail version 12 requests historic castle ways, preserves OSM way 440049146 as a separate non-solid precinct polygon, and never treats that boundary as a building. Inside the precinct, mapped footways/pedestrian paths without a surface tag use provisional gravel rather than asphalt; explicit surface tags take precedence. Generic park playground placement is suppressed inside the precinct. Existing mapped trees, benches, land polygons, roads and Java walking graph are retained. A cached OSM extract without the boundary will leave these refinements inactive until a successful map refresh or a complete offline PBF import. This does not add measured elevation or connect unverified routes. Sources: https://mapcarta.com/W440049146 and https://www.lombardiabeniculturali.it/architetture/schede/PV110-00023/.

Tower passage: importer detail version 11 conservatively carves the known Bramante footprint only when a mapped public straight staircase or explicitly tagged passage actually crosses it. The existing route collision test still rejects conflicts with other buildings. Two ground-level brick support footprints and a continuous upper tower replace the former solid shaft; Java exports the same ground footprints and no motor route through the tower. This is a flat, provisional vestibule with 3.2 m clearance, not the finished elevated staircase. No passage is invented when OSM data is missing or the geometry fails validation. The real staircase is documented by https://www.vigevanoaumentata.it/wp-content/uploads/2024/01/%5EPUV-vigevano_documento_230531_V6-2.pdf and https://www.lombardiabeniculturali.it/architetture/schede/PV110-00023/. Real local OSM geometry and courtyard elevations have not been validated.


Shared elevation infrastructure: `GeoTerrain.gd` supplies a common triangle-based height sampler and collision surface. Player initial spawn, exterior exit and fallback spawn sample it, and outdoor NPC visual goals, direct walking and detours follow the same surface. Java still owns horizontal map coordinates; no server routing rules have been changed. Opt-in via `--experimental-terrain` and manually provided city JSON `experimental_terrain` array of triangles (three [x,y,z] vertices each). The importer does not generate that array. Road meshes, building bases, interior entrances, vehicles, retaining walls and the tower opening are not reconciled, so do not enable it with a live castle patch yet. The default city stays flat. `GeoTerrainSmoke` tests the sampler, collision triangle output, spawn offsets and invalid data fallback.

To retrieve the real candidate staircase paths from the local cache after launching the current build, run `python3 -c 'import glob,json; [(print(p),print(json.dumps(json.load(open(p)).get("ducale_stair_candidates",[]),indent=2))) for p in glob.glob("data/vigevano*.json")]'`. The route metadata alone is not an elevation survey.


Castle stairs engineering pass: the historical inventory describes a stone staircase under the tower and a historic approximately seven-metre level difference (https://www.lombardiabeniculturali.it/architetture/schede/PV110-00023/ and https://www.lombardiabeniculturali.it/architetture/schede/PV110-00026/). `GeoCastleStairs.gd` builds visual stone treads with separate continuous collision for ascending/descending; `GeoCastleStairsSmoke` exercises a CharacterBody3D on a synthetic 7 m rise, 15 m run, 42-step flight. These dimensions are a test fixture, not an as-built survey. `geo_ducale.py` exports nearby mapped stair segments and their existing walkability into `ducale_stair_candidates`; no blocked routes are silently reopened. This component is not yet instantiated on the live map: courtyard terrain, tower passage carving and shared NPC/spawn heights must be implemented together. The OSM cache and measured stair endpoints are required for that step.

Castello Sforzesco facade pass: individual mapped building ways 200362884 (Maschio), 200362885 (Scuderia di Ludovico il Moro), 200362892 (Scuderie) now receive differentiated brick elevations, pointed Gothic windows, terracotta surrounds, mullions and roof corbels. The site boundary way 440049146 is deliberately not a solid model; existing OSM footprints, collision and route carving are retained. Split passage footprints get plain brick rather than projecting ornament. References: https://www.lombardiabeniculturali.it/architetture/schede/PV110-00023/ and https://www.vigevanowelcome.it/luoghi-vigevano/castello/. The historic stair approach beneath the tower requires a separate surveyed terrain/route pass; it is not yet implemented. No courtyard access guarantee is made without checking the actual imported pedestrian graph.

Torre del Bramante uses the mapped OSM way [200362886](https://www.openstreetmap.org/way/200362886), with a footprint-matched shaft, stepped brick volumes, swallowtail-inspired battlements, clock markings, bell openings and a copper-colored cupola. The heritage inventory gives 55.72 m above the castle court: https://www.lombardiabeniculturali.it/architetture/schede/PV230-00284/. The flat world currently uses that height from local ground; the actual square-to-court elevation difference, surveyed widths, stairs and tower interiors remain unimplemented. The generic visual tower is suppressed when the dedicated model is generated, while the existing footprint collision is retained.

Accepted open portico runs now carry a projecting upper facade above the front columns, with arched windows, stone sills, medallions, cornices, closed end faces and a roof cap. The rear wall and exported column footprints remain authoritative for ground-level collision. This is a visual approximation; upper-storey interiors and surveyed roof profiles are not implemented. `GeoArchitectureSmoke` checks that the added wall aligns with the front and stays above walking height.

## Milestone 1 — georeferenced blockout

1. Extract square polygon, adjacent building IDs, street mouths and castle/church anchors from the cached map; verify north/orientation against the municipal plan. Record transforms in a separate landmark manifest.
2. Define a dedicated Piazza Ducale scene with local metre coordinates, anchored to the existing map. Keep the rest of the city unchanged.
3. Digitize numbered portico runs and gaps from plan; verify actual column positions and counts (84 columns is not a claim of 84 arches). Trace the pavement pattern including central rings, longitudinal strips, sun motifs and corner transitions.
4. Replace only surveyed/selected generic footprint meshes AND their old blocking colliders; preserve surrounding structures. Use distinct collision for arcades, rear shop walls and columns; connect castle steps and street exits to existing walking paths.
5. Reconcile Java geographic free-space/entrance and pedestrian routes with the same manifest; keep the square pedestrian-priority. Do not fabricate real-world legal exceptions.

Acceptance: scale matches documented dimensions, correct orientation and entrances, no double walls or floating geometry; player can walk through all modeled porticoes and street exits; no invisible walls; compare plan-view screenshots with the source.

## Milestone 2 — architectural models and materials

- Model porticoes as actual vaulted volumes, individual stone columns, varied capitals, arches, fresco bands, medallions, upper arched windows, cornices and terracotta roofs.
- Model concave Duomo facade, its doors, pilasters, pediment, roof and dome; castle stairway and Torre del Bramante as separate meshes. Exact profiles and heights remain to be measured.
- Use Blender source files and versioned glTF assets or equivalent checked-in geometry; use original or appropriately licensed textures. Maintain attribution and provenance.
- Make a square-specific paving material and pattern from verified geometry, not generic tile noise; use normal/roughness maps for stones and plaster. No fixed low-poly requirement for this landmark.
- Validate from cathedral-facing, castle-facing, long-side and under-arcade views; compare in both day and night lighting.

## Milestone 3 — living square

- Add shop/cafe frontages, awnings, tables, chairs and lamps based on verified references; distinguish authentic architecture from fictional businesses.
- Connect seating and pedestrian paths to real simulated residents and their schedules. No decorative population disconnected from Java.
- Add local ambient sound, lighting and service entrances; preserve player and NPC route accessibility. Coordinate pedestrian routing and vehicle restrictions with server state.
- Smoke-test movement, dialogue, shops, save/reload, approach from all streets and streaming in/out. Record performance but do not silently reduce landmark fidelity to match one machine.

## Definition of done

A recognizable, correctly georeferenced and traversable contemporary square, with plan-based geometry and verified reference comparisons. Claim a literal 1:1 reconstruction only after measured elevations, detailed facade surveys and validated positional accuracy are available; current sources do not establish those measurements.
