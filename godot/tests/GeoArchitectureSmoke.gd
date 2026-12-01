extends SceneTree
const Architecture=preload("res://scripts/GeoArchitecture.gd")
func _initialize() -> void:
    var detail=Architecture.new()
    detail.facade({"id":"1","kind":"apartments","height":9.6,"points":[[0,0],[12,0],[12,10],[0,10]]})
    detail.road({"a":[0,20],"b":[30,20],"width":7,"kind":"residential","sidewalk":"both"})
    detail.tree({"point":[12,20]})
    detail.bench({"id":"bench","point":[14,20]})
    if detail.lamp_positions.size()!=1 or detail.batches.get("bark",PackedVector3Array()).size()<=36:
        push_error("Missing light anchor or bench geometry")
        quit(1)
        return
    for kind in ["glass","door","pavement","mark","lamp","leaves"]:
        if not detail.batches.has(kind) or detail.batches[kind].is_empty() or detail.batches[kind].size()%3!=0:
            push_error("Invalid detail geometry: "+kind)
            quit(1)
            return
        if Architecture.material(kind)==null:
            quit(1)
            return
    var residential=Architecture.new()
    var apartment={"id":"stable-windows","kind":"apartments","height":9.6,"points":[[0,0],[12,0],[12,10],[0,10]]}
    residential.facade(apartment)
    var repeat=Architecture.new()
    repeat.facade(apartment)
    var warm: PackedVector3Array=residential.batches.get("glass_warm",PackedVector3Array())
    var cold: PackedVector3Array=residential.batches.get("glass",PackedVector3Array())
    if warm.is_empty() or cold.is_empty() or warm!=repeat.batches.get("glass_warm"):
        push_error("Residential window illumination must be varied and deterministic");quit(1);return
    if not Architecture.material("glass_warm").emission_enabled or Architecture.texture_kind("castle_brick")!="brick":
        push_error("Night window or castle brick material missing");quit(1);return
    var textures=preload("res://scripts/TownVisuals.gd")
    var brick:=textures.texture("brick")
    var normal:=textures.relief(brick)
    var mat:=Architecture.material("castle_brick")
    textures.surface(mat,brick,.6,normal,.55)
    if not mat.normal_enabled or mat.normal_texture!=normal or normal.get_width()!=brick.get_width() or not normal.get_image().has_mipmaps():
        push_error("Brick normal map missing or incomplete");quit(1);return
    var vegetation=Architecture.new()
    var tree_record={"id":"street-tree-17","point":[20,30]}
    vegetation.tree(tree_record)
    var duplicate=Architecture.new()
    duplicate.tree(tree_record)
    if vegetation.batches.get("bark",PackedVector3Array()).size()<200 or vegetation.batches.get("leaves",PackedVector3Array()).size()<400 or vegetation.batches!=duplicate.batches:
        push_error("Branched tree geometry must be stable and complete");quit(1);return
    var accessory=Architecture.new()
    accessory.facade({"id":"modern-block","kind":"apartments","height":12.8,"points":[[700,700],[718,700],[718,716],[700,716]]})
    if not accessory.batches.has("gutter") or not accessory.batches.has("ac_case") or accessory.facade_accessories>Architecture.MAX_FACADE_ACCESSORIES:
        push_error("Facade accessory geometry missing or unbounded");quit(1);return
    var highway=Architecture.new()
    highway.road({"a":[0,0],"b":[20,0],"width":8,"kind":"trunk"})
    if highway.batches.get("mark",PackedVector3Array()).size()!=12 or highway.batches.has("pavement"):
        push_error("Highway edge marking geometry invalid")
        quit(1)
        return
    var bridge=Architecture.new()
    bridge.road({"a":[0,0],"b":[20,0],"width":8,"kind":"primary","bridge":true,"sidewalk":"both"})
    if not bridge.batches.has("bridge_concrete") or bridge.batches.get("iron",PackedVector3Array()).is_empty():
        push_error("Bridge railing geometry missing")
        quit(1)
        return
    var horizon=preload("res://scripts/GeoHorizon.gd")
    if horizon.ridge(470,0).size()!=960:
        push_error("Invalid mountain silhouette geometry")
        quit(1)
        return
    if Architecture.roof_kind("warehouse")!="flat" or Architecture.roof_kind("house")!="clay" or Architecture.texture_kind("wall_0")!="stucco" or Architecture.texture_kind("glass")!="":
        push_error("Invalid building surface selection");quit(1);return
    var sign_road={"a":[0,0],"b":[12,0],"kind":"residential"}
    if not Architecture.street_sign_candidate(sign_road):
        push_error("Named local street cannot host a plate");quit(1);return
    sign_road["bridge"]=true
    if Architecture.street_sign_candidate(sign_road):
        push_error("Street plate placed on a bridge");quit(1);return
    var house=Architecture.new()
    var rectangle={"id":"house","kind":"house","height":6.4,"points":[[0,0],[12,0],[12,8],[0,8]]}
    var pitched: PackedVector3Array=house.pitched_roof(rectangle)
    if pitched.size()!=12 or pitched[2].y<=6.4:
        push_error("Missing raised roof ridge");quit(1);return
    rectangle["points"]=[[0,0],[12,0],[9,8],[0,8]]
    if not house.pitched_roof(rectangle).is_empty():
        push_error("Irregular roof must use footprint fallback");quit(1);return
    var shop=Architecture.new()
    shop.facade({"id":"shop","kind":"retail","height":6.4,"points":[[0,0],[12,0],[12,8],[0,8]]})
    if not shop.batches.has("shop_glass") or not (shop.batches.has("awning_red") or shop.batches.has("awning_green")):
        push_error("Storefront detail missing");quit(1);return
    for kind in ["display_back","display_cream","display_ochre","display_green"]:
        if shop.batches.get(kind,PackedVector3Array()).is_empty():
            push_error("Missing shop display detail: "+kind);quit(1);return
    var flowers=Architecture.new()
    flowers.facade({"id":"flower-block","kind":"apartments","height":12.8,"points":[[700,700],[724,700],[724,724],[700,724]]})
    if not flowers.batches.has("planter_clay") or not flowers.batches.has("flower_red") or not flowers.batches.has("flower_pink"):
        push_error("Residential window boxes missing");quit(1);return
    for v in flowers.batches["planter_clay"]:
        if v.y<2.0:
            push_error("Window box obstructs pavement");quit(1);return
    var furniture=Architecture.new()
    var bin_id: String=""
    for i in range(12):
        if posmod(str(i).hash(),3)==0:
            bin_id=str(i)
            break
    furniture.bench({"id":bin_id,"point":[0,0]})
    if furniture.batches.get("litter_bin",PackedVector3Array()).is_empty():
        push_error("Bench-end basket missing");quit(1);return
    for v in furniture.batches["litter_bin"]:
        if absf(v.x)>.83 or absf(v.z)>.83:
            push_error("Basket leaves bench footprint");quit(1);return
    var capped=Architecture.new()
    capped.windows_count=Architecture.MAX_WINDOWS
    capped.facade({"id":"1","kind":"apartments","height":9.6,"points":[[0,0],[12,0],[12,10],[0,10]]})
    var wall_key: String="wall_%d" % posmod("1".hash(),Architecture.PALETTE.size())
    if capped.batches.get(wall_key,PackedVector3Array()).size()!=24:
        push_error("Window cap must not remove facade walls")
        quit(1)
        return
    var gallery=Architecture.new()
    var run={"start":[.45,0],"end":[10.95,0],"depth":2.6,"bays":3,"columns":[]}
    gallery._portico_upper(run,Vector3.RIGHT,Vector3.BACK,9.0)
    var upper: PackedVector3Array=gallery.batches.get("ducale_upper",PackedVector3Array())
    if upper.size()!=18 or not gallery.batches.has("ducale_roof") or not gallery.batches.has("historic_shop") or not gallery.batches.has("ducale_fresco"):
        push_error("Ducale upper gallery geometry missing");quit(1);return
    var front_found:=false
    for vertex in upper:
        if vertex.y<4.0:
            push_error("Upper gallery closes pedestrian level");quit(1);return
        if is_equal_approx(vertex.z,2.6):front_found=true
    if not front_found or Architecture.material("ducale_upper").albedo_color==Color.WHITE:
        push_error("Upper storey must align with the front columns and have a material");quit(1);return
    var tower=Architecture.new()
    var tower_feature={"id":"200362886","kind":"yes","height":6.4,"points":[[0,0],[10,0],[10,10],[0,10]]}
    if not tower.bramante_tower(tower_feature) or tower.bramante_tower({"id":"ordinary","points":tower_feature["points"]}):
        push_error("Bramante tower must use the mapped landmark only");quit(1);return
    if not tower.batches.has("tower_copper") or not tower.batches.has("castle_brick") or not tower.batches.has("iron"):
        push_error("Bramante silhouette incomplete");quit(1);return
    var peak:=0.0
    for kind in tower.batches:
        for v in tower.batches[kind]:peak=maxf(peak,v.y)
    if not is_equal_approx(peak,55.72):
        push_error("Bramante tower height regression");quit(1);return
    var open_tower=Architecture.new()
    if not open_tower.bramante_tower(tower_feature,3.2):
        push_error("Open tower model missing");quit(1);return
    for v in open_tower.batches["castle_brick"]:
        if v.y<3.19:
            push_error("Tower upper shaft blocks passage");quit(1);return
    var castle=Architecture.new()
    var castle_feature={"id":"200362884","kind":"castle","height":12.0,"points":[[0,0],[20,0],[20,8],[0,8]]}
    castle.facade(castle_feature)
    if Architecture.castle_role(castle_feature)!="maschio" or not castle.batches.has("castle_terracotta") or not castle.batches.has("castle_shadow") or castle.batches.has("glass"):
        push_error("Maschio must have its Gothic brick facade");quit(1);return
    if Architecture.castle_role({"id":"440049146"})!="" or Architecture.castle_role({"id":"200362885-passage-a"})!="scuderie":
        push_error("Castle must use individual building IDs, never the site polygon");quit(1);return
    var cut=Architecture.new()
    castle_feature["id"]="200362885-passage-a"
    cut.facade(castle_feature)
    if cut.batches.size()!=1 or not cut.batches.has("castle_brick"):
        push_error("Passage split must not gain obstructive ornament");quit(1);return
    var landscape=preload("res://scripts/GeoLandscape.gd")
    var precinct=PackedVector2Array([Vector2(0,0),Vector2(20,0),Vector2(20,20),Vector2(0,20)])
    var path={"a":[2,2],"b":[18,18],"kind":"footway"}
    if not landscape.castle_path(path,precinct) or landscape.castle_contains(Vector2(21,21),precinct):
        push_error("Castle path classification failed");quit(1);return
    path["surface"]="paving_stones"
    if landscape.castle_path(path,precinct):
        push_error("Mapped path surface overwritten");quit(1);return
    path.erase("surface")
    path["b"]=[30,30]
    if landscape.castle_path(path,precinct) or landscape.castle_path(path,PackedVector2Array()):
        push_error("Castle path crosses unmapped precinct boundary");quit(1);return
    var lamp=Architecture.new()
    lamp.ducale_lamp({"point":[10,20]})
    if not lamp.batches.has("ducale_iron") or not lamp.batches.has("lamp") or lamp.lamp_positions.size()!=1:
        push_error("Historical lamp geometry or light missing");quit(1);return
    if lamp.lamp_positions[0].y<3.5 or Architecture.material("ducale_iron").metallic<.5:
        push_error("Historical lamp height or cast-iron material incorrect");quit(1);return
    var cafe=Architecture.new()
    cafe.ducale_table({"point":[10,20]})
    for kind in ["ducale_iron","cafe_table","cafe_seat","cafe_cup","cafe_coffee"]:
        if not cafe.batches.has(kind) or cafe.batches[kind].is_empty():
            push_error("Outdoor cafe furniture missing: "+kind);quit(1);return
        for v in cafe.batches[kind]:
            if absf(v.x-10)>.901 or absf(v.z-20)>.901:
                push_error("Cafe furniture escapes its shared footprint");quit(1);return
    var preview=preload("res://scripts/VigevanoPreview.gd")
    if not is_equal_approx(preview.stream_prefetch_margin(128.0,0.0),40.0):
        push_error("Walking prefetch distance changed");quit(1);return
    if preview.stream_prefetch_margin(128.0,100.0)<=40.0 or preview.stream_prefetch_margin(128.0,-100.0)!=preview.stream_prefetch_margin(128.0,100.0):
        push_error("Driving must prefetch sooner in both directions");quit(1);return
    if not preview.stream_essential(Vector2i(-1,1),Vector2i.ZERO) or preview.stream_essential(Vector2i(2,0),Vector2i.ZERO):
        push_error("Immediate collision zone must remain synchronous");quit(1);return
    print("GeoArchitectureSmoke: ALL CHECKS PASSED")
    quit(0)
