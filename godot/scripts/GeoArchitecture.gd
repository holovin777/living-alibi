extends RefCounted
## Batched procedural detail. The OSM footprint remains authoritative;
## facade details, furniture and street lighting are artistic approximations.
const PALETTE: Array[Color]=[Color("#cdb49a"),Color("#d5c5a8"),Color("#bc907c"),Color("#e0d1b8"),Color("#b8b4a5"),Color("#d8b18f")]
const MAX_WINDOWS=2200
const MAX_LAMPS=16
var windows_count:=0
var facade_accessories:=0
const MAX_FACADE_ACCESSORIES=160
var lamps_count:=0
var lamp_positions: Array[Vector3]=[]
var seen_lamps: Dictionary={}
var batches: Dictionary={}

func _quad(kind: String,a: Vector3,b: Vector3,c: Vector3,d: Vector3) -> void:
    if not batches.has(kind):batches[kind]=PackedVector3Array()
    var vertices: PackedVector3Array=batches[kind]
    vertices.append_array(PackedVector3Array([a,b,c,a,c,d]))
    batches[kind]=vertices

func _rect(kind: String,at: Vector3,tangent: Vector3,width: float,height: float) -> void:
    var half:=tangent*width*0.5
    var up:=Vector3.UP*height*0.5
    _quad(kind,at-half-up,at+half-up,at+half+up,at-half+up)

func _box(kind: String,at: Vector3,dimensions: Vector3,tangent: Vector3,normal: Vector3) -> void:
    var x:=tangent*dimensions.x*0.5
    var y:=Vector3.UP*dimensions.y*0.5
    var z:=normal*dimensions.z*0.5
    _quad(kind,at-x-y-z,at+x-y-z,at+x+y-z,at-x+y-z)
    _quad(kind,at+x-y+z,at-x-y+z,at-x+y+z,at+x+y+z)
    _quad(kind,at-x-y+z,at-x-y-z,at-x+y-z,at-x+y+z)
    _quad(kind,at+x-y-z,at+x-y+z,at+x+y+z,at+x+y-z)
    _quad(kind,at-x+y-z,at+x+y-z,at+x+y+z,at-x+y+z)
    _quad(kind,at-x-y+z,at+x-y+z,at+x-y-z,at-x-y-z)

# Decorative arcade relief on existing solid OSM walls; not a walkable portico.
static func faces_square(a: Vector3,b: Vector3,normal: Vector3,square: PackedVector2Array) -> bool:
    if square.size()<3:return false
    var mid:=Vector2((a.x+b.x)*0.5,(a.z+b.z)*0.5)
    var center:=Vector2.ZERO
    var distance:=INF
    for i in range(square.size()):
        center+=square[i]
        distance=minf(distance,mid.distance_to(Geometry2D.get_closest_point_to_segment(mid,square[i],square[(i+1)%square.size()])))
    center/=float(square.size())
    return distance<18.0 and Vector2(normal.x,normal.z).dot((center-mid).normalized())>0.55

# Lathed stonework gives real silhouettes and rounded capitals rather than box pillars.
func _stone_profile(kind: String,base: Vector3,profile: Array,tangent: Vector3,normal: Vector3) -> void:
    for j in range(profile.size()-1):
        var lower: Vector2=profile[j]
        var upper: Vector2=profile[j+1]
        for i in range(24):
            var t0:=TAU*float(i)/24.0
            var t1:=TAU*float(i+1)/24.0
            var d0:=tangent*cos(t0)+normal*sin(t0)
            var d1:=tangent*cos(t1)+normal*sin(t1)
            _quad(kind,base+d0*lower.y+Vector3.UP*lower.x,base+d1*lower.y+Vector3.UP*lower.x,base+d1*upper.y+Vector3.UP*upper.x,base+d0*upper.y+Vector3.UP*upper.x)

func _medallion(at: Vector3,tangent: Vector3,normal: Vector3,radius: float) -> void:
    for i in range(32):
        var t0:=TAU*float(i)/32.0
        var t1:=TAU*float(i+1)/32.0
        var d0:=tangent*cos(t0)+Vector3.UP*sin(t0)
        var d1:=tangent*cos(t1)+Vector3.UP*sin(t1)
        _quad("ducale_fresco",at,at+d0*radius,at+d1*radius,at+d1*radius)
        _quad("historic_trim",at+d0*radius,at+d0*(radius+.045),at+d1*(radius+.045),at+d1*radius)
        var center:=at+normal*.012
        _quad("ducale_ochre",center,center+d0*radius*.58,center+d1*radius*.58,center+d1*radius*.58)

# First visual reconstruction pass: the mapped wall remains the rear surface.
# These are not surveyed column positions or yet a traversable vaulted portico.
func _arcade(a: Vector3,b: Vector3,tangent: Vector3,normal: Vector3,floor_height: float) -> void:
    var length:=a.distance_to(b)
    var count:=clampi(roundi(length/3.5),1,48)
    var bay:=length/float(count)
    var radius:=bay*0.43
    var spring:=maxf(1.45,minf(2.85,floor_height-radius-.36))
    var thickness:=0.18
    var depth:=0.42
    for i in range(count):
        var base:=a.lerp(b,(i+0.5)/count)+normal*0.13
        _rect("arcade_shadow",base+Vector3.UP*spring*.5,tangent,radius*2,spring)
        var back:=base+normal*.025
        _rect("historic_shop",back+Vector3.UP*.96,tangent,radius*1.64,1.8)
        for side in [-1.0,0.0,1.0]:
            _rect("historic_frame",back+tangent*float(side)*radius*.81+normal*.025+Vector3.UP*.96,tangent,.065,1.8)
        _rect("historic_frame",back+normal*.025+Vector3.UP*1.30,tangent,radius*1.64,.065)
        for step in range(32):
            var t0:=PI*step/32.0
            var t1:=PI*(step+1)/32.0
            var p0:=base+Vector3.UP*spring
            var d0:=tangent*cos(t0)+Vector3.UP*sin(t0)
            var d1:=tangent*cos(t1)+Vector3.UP*sin(t1)
            var inner_a:=p0+d0*radius
            var inner_b:=p0+d1*radius
            var outer_a:=p0+d0*(radius+thickness)
            var outer_b:=p0+d1*(radius+thickness)
            _quad("arcade_shadow",p0,inner_a,inner_b,inner_b)
            _quad("historic_trim",inner_a+normal*depth,outer_a+normal*depth,outer_b+normal*depth,inner_b+normal*depth)
            _quad("historic_shade",inner_a,inner_b,inner_b+normal*depth,inner_a+normal*depth)
            _quad("ducale_ochre",outer_a+normal*depth,outer_a+d0*.055+normal*depth,outer_b+d1*.055+normal*depth,outer_b+normal*depth)
        var band:=spring+radius+thickness
        _box("historic_trim",base+Vector3.UP*(band+.08)+normal*.14,Vector3(bay,.16,.55),tangent,normal)
        if i%2==0:
            var light:=base+normal*.44+Vector3.UP*(spring-.20)
            _box("iron",light,Vector3(.11,.12,.20),tangent,normal)
            _box("lamp",light-Vector3.UP*.20,Vector3(.19,.30,.20),tangent,normal)
            lamp_positions.append(light-Vector3.UP*.36)
    # One column per shared bay boundary, not two independent pillars per arch.
    for i in range(count+1):
        var column:=a.lerp(b,float(i)/count)+normal*.32
        _box("historic_stone",column+Vector3.UP*.10,Vector3(.56,.20,.56),tangent,normal)
        var cap_radius:=.25+float(i%3)*.018
        var profile: Array=[Vector2(.20,.24),Vector2(.26,.27),Vector2(.34,.21),Vector2(.43,.18),Vector2(spring-.35,.15),Vector2(spring-.22,.18),Vector2(spring-.14,cap_radius),Vector2(spring-.06,cap_radius),Vector2(spring,.22)]
        _stone_profile("ducale_column",column,profile,tangent,normal)
        _box("historic_stone",column+Vector3.UP*(spring+.04),Vector3(.54,.10,.54),tangent,normal)
        if i>0 and i<count:
            _medallion(a.lerp(b,float(i)/count)+normal*.48+Vector3.UP*(spring+radius*.68),tangent,normal,minf(.28,bay*.09))

# A real open gallery in front of the mapped rear wall. The same column
# footprints are exported to Java and used by Godot's collision mesh.
func _open_portico(run: Dictionary,tangent: Vector3,normal: Vector3) -> void:
    var start: Array=run["start"]
    var finish: Array=run["end"]
    var a:=Vector3(float(start[0]),0,float(start[1]))
    var b:=Vector3(float(finish[0]),0,float(finish[1]))
    var depth:=float(run["depth"])
    var count:=int(run["bays"])
    var length:=a.distance_to(b)
    var bay:=length/count
    var radius:=bay*.5-.22
    var spring:=2.45
    var top:=spring+radius+.32
    var front:=normal*depth
    for i in range(count):
        var rear:=a.lerp(b,(i+.5)/count)
        var base:=rear+front
        _rect("historic_shop",rear+normal*.06+Vector3.UP*1.12,tangent,bay*.65,2.15)
        _rect("historic_trim",rear+normal*.08+Vector3.UP*1.12,tangent,.08,2.15)
        for j in range(32):
            var t0:=PI*float(j)/32
            var t1:=PI*float(j+1)/32
            var c:=base+Vector3.UP*spring
            var p:=c+(tangent*cos(t0)+Vector3.UP*sin(t0))*radius
            var q:=c+(tangent*cos(t1)+Vector3.UP*sin(t1))*radius
            var r:=c+(tangent*cos(t0)+Vector3.UP*sin(t0))*(radius+.17)
            var v:=c+(tangent*cos(t1)+Vector3.UP*sin(t1))*(radius+.17)
            _quad("historic_trim",p,r,v,q)
            _quad("historic_shade",p,q,q-normal*.32,p-normal*.32)
            _quad("ducale_ochre",r,Vector3(r.x,top,r.z),Vector3(v.x,top,v.z),v)
            # Barrel vault between rear shop wall and open frontage.
            _quad("historic_trim",p-normal*.32,q-normal*.32,q-front,p-front)
        _box("historic_trim",base+Vector3.UP*(top+.10),Vector3(bay,.20,.40),tangent,normal)
        _box("historic_stone",rear+front*.5+Vector3.UP*(top+.26),Vector3(bay,.20,depth+.40),tangent,normal)
        if i%2==0:
            var lamp:=rear+front*.5+Vector3.UP*(spring+.42)
            _box("iron",lamp,Vector3(.10,.22,.10),tangent,normal)
            _box("lamp",lamp-Vector3.UP*.22,Vector3(.18,.30,.18),tangent,normal)
            lamp_positions.append(lamp-Vector3.UP*.35)
    for column in run["columns"]:
        var at:=Vector3.ZERO
        for p in column:at+=Vector3(float(p[0]),0,float(p[1]))
        at/=float(column.size())
        _box("historic_stone",at+Vector3.UP*.10,Vector3(.58,.20,.58),tangent,normal)
        var profile: Array=[Vector2(.20,.25),Vector2(.30,.25),Vector2(.42,.18),Vector2(2.07,.15),Vector2(2.24,.20),Vector2(2.36,.26),Vector2(spring,.22)]
        _stone_profile("ducale_column",at,profile,tangent,normal)
        _box("historic_stone",at+Vector3.UP*(spring+.045),Vector3(.56,.09,.56),tangent,normal)

# Piazza Ducale's upper storey sits above the arcade front, rather than
# on the old rear wall. This volume is visual only above pedestrian height.
func _portico_upper(run: Dictionary,tangent: Vector3,normal: Vector3,h: float) -> void:
    var start: Array=run["start"]
    var finish: Array=run["end"]
    var a:=Vector3(float(start[0]),0,float(start[1]))
    var b:=Vector3(float(finish[0]),0,float(finish[1]))
    var depth:=float(run["depth"])
    var count:=int(run["bays"])
    if count<=0:return
    var bay:=a.distance_to(b)/count
    var bottom:=2.45+bay*.5-.22+.32+.36
    var top:=maxf(h,bottom+.22)
    var front:=normal*depth
    var p:=a+front
    var q:=b+front
    var center: Vector3=(p+q)*.5
    # Close the ends and roof of the extension; leave the ground floor open.
    _quad("ducale_upper",p+Vector3.UP*bottom,q+Vector3.UP*bottom,q+Vector3.UP*top,p+Vector3.UP*top)
    _quad("ducale_upper",a+Vector3.UP*bottom,p+Vector3.UP*bottom,p+Vector3.UP*top,a+Vector3.UP*top)
    _quad("ducale_upper",q+Vector3.UP*bottom,b+Vector3.UP*bottom,b+Vector3.UP*top,q+Vector3.UP*top)
    _quad("ducale_roof",a+Vector3.UP*top,b+Vector3.UP*top,q+Vector3.UP*top,p+Vector3.UP*top)
    _box("historic_trim",center+Vector3.UP*(bottom+.09),Vector3(bay*count,.18,.24),tangent,normal)
    _box("historic_trim",center+Vector3.UP*(top-.10),Vector3(bay*count+.12,.20,.36),tangent,normal)
    var available:=top-bottom
    if available<1.45:return
    # Repeated arched windows, stone sills and painted circular frieze.
    var wh:=minf(1.85,available*.56)
    var ww:=minf(1.05,minf(bay*.44,wh*.80))
    var window_base:=bottom+available*.15
    for i in range(count):
        var at:=p.lerp(q,(float(i)+.5)/count)+normal*.035
        var foot:=at+Vector3.UP*window_base
        _duomo_arch("historic_shop",foot,tangent,normal,ww,wh,.10)
        _rect("historic_frame",foot+normal*.016+Vector3.UP*(wh*.42),tangent,.045,wh*.84)
        _rect("historic_frame",foot+normal*.016+Vector3.UP*(wh*.43),tangent,ww,.045)
        _box("historic_stone",foot-Vector3.UP*.05+normal*.08,Vector3(ww+.27,.13,.24),tangent,normal)
        if available>=2.4:
            _medallion(at+normal*.045+Vector3.UP*(top-available*.14),tangent,normal,minf(.26,available*.075))
        if i>0:
            var edge:=p.lerp(q,float(i)/count)+normal*.065
            _rect("historic_trim",edge+Vector3.UP*(bottom+available*.5),tangent,.09,available-.35)

func _historic_upper(a: Vector3,b: Vector3,tangent: Vector3,normal: Vector3,h: float,floor_height: float) -> void:
    var length:=a.distance_to(b)
    var middle: Vector3=(a+b)*0.5
    _box("historic_trim",middle+normal*0.11+Vector3.UP*(h-0.25),Vector3(length,0.30,0.30),tangent,normal)
    _box("historic_stone",middle+normal*0.09+Vector3.UP*(h-0.54),Vector3(length,0.11,0.17),tangent,normal)
    var floors:=clampi(roundi(h/floor_height),1,12)
    var columns:=clampi(roundi(length/3.25),1,24)
    for f in range(1,floors):
        var level:=f*floor_height
        _box("historic_trim",middle+normal*0.10+Vector3.UP*(level+0.10),Vector3(length,0.17,0.21),tangent,normal)
        for i in range(columns):
            var at:=a.lerp(b,(i+0.5)/columns)+normal*0.12+Vector3.UP*(level+floor_height*0.56)
            var wh:=minf(1.45,floor_height*0.50)
            _rect("historic_trim",at,tangent,1.43,wh+0.35)
            _rect("historic_shop",at+normal*0.035,tangent,1.03,wh)
            _rect("historic_frame",at+normal*0.055,tangent,0.055,wh)
            _rect("historic_frame",at+normal*0.055,tangent,1.03,0.055)
            _box("historic_stone",at+normal*0.13-Vector3.UP*(wh*0.5+0.08),Vector3(1.56,0.14,0.22),tangent,normal)
            var cap:=at+Vector3.UP*(wh*0.5+0.22)
            _quad("historic_stone",cap-tangent*0.78,cap+tangent*0.78,cap+Vector3.UP*0.25,cap+Vector3.UP*0.25)
            if i%2==0:
                var pilaster:=at+tangent*(length/columns*0.5-0.10)-Vector3.UP*0.1
                _box("historic_trim",pilaster,Vector3(0.12,floor_height*0.77,0.11),tangent,normal)

# Baroque-inspired church frontage on the existing mapped church edge.
# No claim of surveyed reconstruction; underlying footprint remains unchanged.
# The cathedral's concave screen, four lower portal bays, paired upper
# windows and segmental pediment are based on exterior reference photos.
# Heights, curvature and ornament are provisional, not surveyed elevations.
func _duomo_arch(kind: String,base: Vector3,tangent: Vector3,normal: Vector3,width: float,height: float,trim: float) -> void:
    var radius:=width*.5
    var spring:=maxf(.15,height-radius)
    _rect(kind,base+Vector3.UP*spring*.5,tangent,width,spring)
    for j in range(32):
        var t0:=PI*float(j)/32.0
        var t1:=PI*float(j+1)/32.0
        var d0:=tangent*cos(t0)+Vector3.UP*sin(t0)
        var d1:=tangent*cos(t1)+Vector3.UP*sin(t1)
        var c:=base+Vector3.UP*spring
        var p:=c+d0*radius
        var q:=c+d1*radius
        _quad(kind,c,p,q,q)
        _quad("duomo_cream",p+normal*.025,p+d0*trim+normal*.025,q+d1*trim+normal*.025,q+normal*.025)
    for side in [-1.0,1.0]:
        _box("duomo_cream",base+tangent*float(side)*(radius+trim*.5)+Vector3.UP*spring*.5+normal*.035,Vector3(trim,spring,.08),tangent,normal)

func _duomo_pilaster(at: Vector3,tangent: Vector3,normal: Vector3,height: float,width: float) -> void:
    _box("duomo_cream",at+Vector3.UP*height*.5,Vector3(width,height,.20),tangent,normal)
    _box("duomo_stone",at+Vector3.UP*.17,Vector3(width*1.45,.34,.34),tangent,normal)
    _box("duomo_stone",at+Vector3.UP*(height-.18),Vector3(width*1.55,.30,.36),tangent,normal)
    for n in range(3):
        _box("duomo_stone",at+normal*.12+tangent*(float(n)-1.0)*width*.23+Vector3.UP*(height-.39),Vector3(width*.13,.19,.08),tangent,normal)

func _church_front(a: Vector3,b: Vector3,tangent: Vector3,normal: Vector3,h: float) -> void:
    var width:=a.distance_to(b)
    var mid: Vector3=(a+b)*.5
    var broad:=width>=12.0
    var lower:=maxf(3.0,minf(h*.52,width*.35))
    var upper:=maxf(1.6,minf(h-lower-.35,width*.23))
    var curve:=minf(1.15,width*.045) if broad else .08
    var bays:=4 if broad else maxi(1,roundi(width/4.5))
    var bay:=width/float(bays)
    # Shallow concave relief with a continuous segmented stone screen.
    # Existing footprint collision stays unchanged.
    for i in range(48):
        var u0:=float(i)/48.0*2.0-1.0
        var u1:=float(i+1)/48.0*2.0-1.0
        var p:=mid+tangent*u0*width*.5+normal*(.08+curve*u0*u0)
        var q:=mid+tangent*u1*width*.5+normal*(.08+curve*u1*u1)
        _quad("duomo_plaster",p,q,q+Vector3.UP*lower,p+Vector3.UP*lower)
        for level in [lower-.27,lower,lower+.16]:
            var y:=float(level)
            var f:=normal*.12
            _quad("duomo_cream",p+f+Vector3.UP*y,q+f+Vector3.UP*y,q+f+Vector3.UP*(y+.14),p+f+Vector3.UP*(y+.14))
    for i in range(bays+1):
        var u:=float(i)/bays*2.0-1.0
        var at:=mid+tangent*u*width*.5+normal*(.20+curve*u*u)
        _duomo_pilaster(at,tangent,normal,lower-.30,minf(.58,bay*.12))
    for i in range(bays):
        var u:=(float(i)+.5)/bays*2.0-1.0
        var base:=mid+tangent*u*width*.5+normal*(.15+curve*u*u)
        # Offset ornaments in front of the maximum local curvature.
        base+=normal*(curve*(2.0*absf(u)/bays+1.0/(bays*bays))+.08)
        var portal_width:=minf(bay*.52,lower*.77)
        var portal_height:=lower*.73
        _duomo_arch("duomo_recess",base,tangent,normal,minf(bay*.77,lower*1.34),lower*.86,.13)
        var door:=base+normal*.12
        _rect("door",door+Vector3.UP*portal_height*.44,tangent,portal_width,portal_height*.88)
        _rect("duomo_cream",door+normal*.02+Vector3.UP*portal_height*.44,tangent,.055,portal_height*.88)
        for side in [-1.0,1.0]:
            var col:=door+tangent*float(side)*portal_width*.56+normal*.06
            _stone_profile("duomo_stone",col,[Vector2(0,.17),Vector2(.18,.17),Vector2(.25,.12),Vector2(portal_height*.82,.11),Vector2(portal_height*.88,.18)],tangent,normal)
        _box("duomo_cream",door+Vector3.UP*(portal_height*.91),Vector3(portal_width*1.32,.19,.31),tangent,normal)
        _medallion(door+normal*.13+Vector3.UP*(portal_height+lower*.07),tangent,normal,minf(.27,bay*.08))
    var upper_width:=width*.57 if broad else width*.73
    var upbase:=mid+normal*.28+Vector3.UP*(lower+.30)
    _rect("duomo_plaster",upbase+Vector3.UP*upper*.5,tangent,upper_width,upper)
    for u in [-.5,0.0,.5]:
        _duomo_pilaster(upbase+tangent*float(u)*upper_width+normal*.11,tangent,normal,upper,minf(.52,upper_width*.07))
    for side in [-1.0,1.0]:
        var base:=upbase+tangent*float(side)*upper_width*.245+Vector3.UP*upper*.13+normal*.06
        var ww:=minf(upper_width*.28,upper*.85)
        var wh:=upper*.71
        _duomo_arch("duomo_glass",base,tangent,normal,ww,wh,.10)
        for k in range(1,6):
            var x:=-ww*.5+ww*float(k)/6.0
            var grid_h:=wh-ww*.5+sqrt(maxf(0,ww*ww*.25-x*x))
            _rect("iron",base+tangent*x+normal*.028+Vector3.UP*grid_h*.5,tangent,.045,grid_h)
        for k in range(1,7):
            var y:=wh*float(k)/7.0
            var rise:=maxf(0,y-(wh-ww*.5))
            var span:=2.0*sqrt(maxf(0,ww*ww*.25-rise*rise))
            _rect("iron",base+normal*.030+Vector3.UP*y,tangent,span,.045)
        _box("duomo_stone",base+normal*.09+Vector3.UP*.05,Vector3(ww*1.2,.14,.30),tangent,normal)
    var top:=upbase+Vector3.UP*upper
    _box("duomo_cream",top,Vector3(upper_width+.3,.27,.40),tangent,normal)
    var rise:=upper_width*.21
    for i in range(48):
        var x0:=-1.0+2.0*float(i)/48.0
        var x1:=-1.0+2.0*float(i+1)/48.0
        var p:=top+tangent*x0*upper_width*.5
        var q:=top+tangent*x1*upper_width*.5
        var r:=p+Vector3.UP*rise*(1.0-x0*x0)
        var v:=q+Vector3.UP*rise*(1.0-x1*x1)
        _quad("duomo_plaster",p,q,v,r)
        _quad("duomo_cream",r,r+Vector3.UP*.15,v+Vector3.UP*.15,v)
    _medallion(top+Vector3.UP*rise*.43+normal*.07,tangent,normal,minf(rise*.31,upper_width*.09))

# OSM way 200362886 is Torre del Bramante. No guessed placement or
# duplicate footprint. Heights above the flat game terrain are provisional.
static func is_bramante(feature: Dictionary) -> bool:
    return str(feature.get("id",""))=="200362886"

func _tower_ring(at: Vector3,tangent: Vector3,normal: Vector3,w: float,dep: float,y: float,merlons: bool) -> void:
    _box("castle_stone",at+Vector3.UP*y,Vector3(w+.38,.30,dep+.38),tangent,normal)
    if not merlons:return
    for side in range(4):
        var axis:=tangent if side%2==0 else normal
        var outward:=normal if side%2==0 else tangent
        if side>=2:outward=-outward
        var length:=w if side%2==0 else dep
        var thickness:=dep if side%2==0 else w
        var n:=maxi(2,roundi(length/1.35))
        for i in range(n):
            var center:=at+outward*(thickness*.5)+axis*((float(i)+.5)/n-.5)*length+Vector3.UP*(y+.65)
            var bw:=length/n*.62
            _box("castle_brick",center,Vector3(bw,.90,.44),axis,outward)
            # Two raised tips give the swallowtail silhouette.
            for sign in [-1.0,1.0]:
                var tip:=center+axis*float(sign)*bw*.32+Vector3.UP*.58
                _box("castle_brick",tip,Vector3(bw*.30,.26,.44),axis,outward)

func bramante_tower(feature: Dictionary, shaft_bottom: float=0.0) -> bool:
    if not is_bramante(feature):return false
    var points: Array=feature["points"]
    if points.size()<3:return false
    var tangent:=Vector3.RIGHT
    var longest:=0.0
    for i in range(points.size()):
        var v:=Vector3(float(points[(i+1)%points.size()][0])-float(points[i][0]),0,float(points[(i+1)%points.size()][1])-float(points[i][1]))
        if v.length_squared()>longest:
            longest=v.length_squared()
            tangent=v.normalized()
    var normal:=Vector3(-tangent.z,0,tangent.x)
    var lo:=Vector2(INF,INF)
    var hi:=Vector2(-INF,-INF)
    for p in points:
        var v:=Vector3(float(p[0]),0,float(p[1]))
        var uv:=Vector2(v.dot(tangent),v.dot(normal))
        lo=lo.min(uv)
        hi=hi.max(uv)
    var span:=hi-lo
    if minf(span.x,span.y)<2.0:return false
    var center:=tangent*(lo.x+hi.x)*.5+normal*(lo.y+hi.y)*.5
    var w:=span.x
    var dep:=span.y
    # The lower shaft follows the exact OSM polygon.
    for i in range(points.size()):
        var p:=Vector3(float(points[i][0]),0,float(points[i][1]))
        var q:=Vector3(float(points[(i+1)%points.size()][0]),0,float(points[(i+1)%points.size()][1]))
        _quad("castle_brick",p+Vector3.UP*shaft_bottom,q+Vector3.UP*shaft_bottom,q+Vector3.UP*30.5,p+Vector3.UP*30.5)
    _box("castle_brick",center+Vector3.UP*29.6,Vector3(w*1.08,2.0,dep*1.08),tangent,normal)
    _tower_ring(center,tangent,normal,w*1.08,dep*1.08,31.0,true)
    _box("castle_brick",center+Vector3.UP*37.5,Vector3(w*.72,13.0,dep*.72),tangent,normal)
    _tower_ring(center,tangent,normal,w*.76,dep*.76,44.0,true)
    _box("castle_brick",center+Vector3.UP*48.0,Vector3(w*.56,8.0,dep*.56),tangent,normal)
    _tower_ring(center,tangent,normal,w*.64,dep*.64,52.0,false)
    for side in range(4):
        var axis:=tangent if side%2==0 else normal
        var outward:=normal if side%2==0 else tangent
        if side>=2:outward=-outward
        var width:=w if side%2==0 else dep
        var thickness:=dep if side%2==0 else w
        # Arched corbels beneath the first terrace.
        var n:=maxi(3,roundi(width/1.1))
        for i in range(n):
            var foot:=center+outward*(thickness*.51)+axis*((float(i)+.5)/n-.5)*width+Vector3.UP*27.4
            _duomo_arch("castle_shadow",foot,axis,outward,width/n*.62,1.6,.045)
        var clock:=center+outward*(thickness*.36+.035)+Vector3.UP*37.0
        var radius:=minf(width*.23,2.5)
        for i in range(12):
            var angle:=TAU*float(i)/12.0
            var radial:=axis*sin(angle)+Vector3.UP*cos(angle)
            var cross:=axis*cos(angle)-Vector3.UP*sin(angle)
            var mark:=clock+radial*radius
            _quad("iron",mark-cross*.07,mark+cross*.07,mark+cross*.07-radial*.27,mark-cross*.07-radial*.27)
        for angle in [0.65,2.8]:
            var radial:=axis*sin(float(angle))+Vector3.UP*cos(float(angle))
            var cross:=axis*cos(float(angle))-Vector3.UP*sin(float(angle))
            var hand:=clock+outward*.025
            _quad("iron",hand-cross*.075,hand+cross*.075,hand+radial*radius*.72+cross*.035,hand+radial*radius*.72-cross*.035)
        var bell:=center+outward*(thickness*.28+.045)+Vector3.UP*45.2
        _duomo_arch("castle_shadow",bell,axis,outward,minf(width*.31,2.6),4.8,.12)
        for i in range(3):
            _rect("iron",bell+outward*.035+Vector3.UP*(1.0+float(i)*.40),axis,minf(width*.26,2.2),.075)
    var r:=minf(w,dep)*.24
    _stone_profile("castle_brick",center,[Vector2(52.0,r),Vector2(53.0,r)],tangent,normal)
    _stone_profile("tower_copper",center,[Vector2(53.0,r),Vector2(53.5,r*1.08),Vector2(54.2,r*.92),Vector2(54.8,r*.59),Vector2(55.2,r*.23),Vector2(55.45,r*.18)],tangent,normal)
    _stone_profile("castle_stone",center,[Vector2(55.40,.12),Vector2(55.56,.18),Vector2(55.72,0.0)],tangent,normal)
    return true

# Individual mapped castle buildings, not the historic=castle site polygon:
# the latter surrounds the courtyard and must never become a solid building.
static func castle_role(feature: Dictionary) -> String:
    var id:=str(feature.get("id","")).split("-passage-")[0]
    if id=="200362884":return "maschio"
    if id in ["200362885","200362892"]:return "scuderie"
    return ""

# Pointed Lombard Gothic arch relief; the mapped wall stays behind it.
func _castle_window(base: Vector3,tangent: Vector3,normal: Vector3,width: float,height: float,twin: bool) -> void:
    var half:=width*.5
    var spring:=height*.57
    _rect("castle_shadow",base+Vector3.UP*spring*.5,tangent,width,spring)
    for i in range(32):
        var x0:=-1.0+2.0*float(i)/32.0
        var x1:=-1.0+2.0*float(i+1)/32.0
        var y0:=spring+(height-spring)*sqrt(maxf(0.0,1.0-absf(x0)))
        var y1:=spring+(height-spring)*sqrt(maxf(0.0,1.0-absf(x1)))
        var p:=base+tangent*x0*half+Vector3.UP*y0
        var q:=base+tangent*x1*half+Vector3.UP*y1
        _quad("castle_shadow",base+tangent*x0*half+Vector3.UP*spring,base+tangent*x1*half+Vector3.UP*spring,q,p)
        var r:=base+tangent*x0*(half+.13)+Vector3.UP*(y0+.12)
        var s:=base+tangent*x1*(half+.13)+Vector3.UP*(y1+.12)
        _quad("castle_terracotta",p+normal*.025,r+normal*.025,s+normal*.025,q+normal*.025)
    for side in [-1.0,1.0]:
        _box("castle_terracotta",base+tangent*float(side)*(half+.055)+normal*.035+Vector3.UP*spring*.5,Vector3(.13,spring,.13),tangent,normal)
    _box("castle_stone",base+normal*.06-Vector3.UP*.05,Vector3(width+.30,.13,.24),tangent,normal)
    if twin:
        _rect("castle_stone",base+normal*.04+Vector3.UP*(height*.38),tangent,.10,height*.76)
        for sign in [-1.0,1.0]:
            _rect("iron",base+tangent*float(sign)*width*.22+normal*.045+Vector3.UP*spring*.5,tangent,.045,spring)

func _castle_edge(a: Vector3,b: Vector3,tangent: Vector3,normal: Vector3,h: float,role: String,cut: bool) -> void:
    _quad("castle_brick",a,b,b+Vector3.UP*h,a+Vector3.UP*h)
    var length:=a.distance_to(b)
    if length<1.5 or cut:return
    var center: Vector3=(a+b)*.5
    _box("castle_terracotta",center+normal*.045+Vector3.UP*(h-.17),Vector3(length,.25,.18),tangent,normal)
    if h<4.2 or length<3.0:return
    var floors:=clampi(roundi(h/4.0),1,3)
    var floor_h:=h/floors
    var count:=clampi(roundi(length/(4.5 if role=="maschio" else 3.7)),1,40)
    var bay:=length/count
    for f in range(floors):
        if f>0:
            _box("castle_terracotta",center+normal*.045+Vector3.UP*(f*floor_h),Vector3(length,.14,.16),tangent,normal)
        for i in range(count):
            var at:=a.lerp(b,(float(i)+.5)/count)+normal*.045
            var wh:=minf(2.7 if role=="maschio" else 2.1,floor_h*.60)
            var ww:=minf(1.5 if role=="maschio" else 1.1,bay*.43)
            _castle_window(at+Vector3.UP*(float(f)*floor_h+floor_h*.23),tangent,normal,ww,wh,role=="maschio" and f>0)
    # Corbel rhythm below the existing roof, no invented rooftop battlements.
    var corbels:=clampi(roundi(length/.75),1,160)
    for i in range(corbels):
        var at:=a.lerp(b,(float(i)+.5)/corbels)+normal*.055+Vector3.UP*(h-.43)
        _box("castle_terracotta",at,Vector3(minf(.28,length/corbels*.5),.28,.22),tangent,normal)

func facade(feature: Dictionary,square: PackedVector2Array=PackedVector2Array()) -> void:
    var points: Array=feature["points"]
    var h:=float(feature["height"])
    var type:=str(feature.get("kind","yes"))
    if points.size()<3:return
    var id_hash:=str(feature.get("id","")).hash()
    var wall_key: String="wall_%d" % posmod(id_hash,PALETTE.size())
    var signed_area:=0.0
    for i in range(points.size()):
        var p: Array=points[i]
        var q: Array=points[(i+1)%points.size()]
        signed_area+=float(p[0])*float(q[1])-float(q[0])*float(p[1])
    var floors:=clampi(roundi(h/3.2),1,12)
    var floor_height:=h/floors
    var residential:=type in ["yes","residential","apartments","house","terrace","detached"]
    var first: Array=points[0]
    var historic:=Vector2(float(first[0]),float(first[1])).length()<450.0 and residential
    var shutter_kind: String=["shutter","shutter_blue","shutter_brown"][posmod(id_hash,3)]
    var commercial:=type in ["retail","commercial","supermarket","shop"]
    for i in range(points.size()):
        var p: Array=points[i]
        var q: Array=points[(i+1)%points.size()]
        var a:=Vector3(float(p[0]),0,float(p[1]))
        var b:=Vector3(float(q[0]),0,float(q[1]))
        var length:=a.distance_to(b)
        if length<0.02:continue
        var tangent: Vector3=(b-a)/length
        var normal:=Vector3(tangent.z,0,-tangent.x) if signed_area>=0 else Vector3(-tangent.z,0,tangent.x)
        if bool(feature.get("bramante_base",false)):
            _quad("castle_brick",a,b,b+Vector3.UP*h,a+Vector3.UP*h)
            continue
        var castle:=castle_role(feature)
        if not castle.is_empty():
            _castle_edge(a,b,tangent,normal,h,castle,"-passage-" in str(feature.get("id","")))
            continue
        _quad(wall_key,a,b,b+Vector3.UP*h,a+Vector3.UP*h)
        if residential and length>=3.2:
            var mid: Vector3=(a+b)*0.5
            _box("stone",mid+normal*0.045+Vector3.UP*0.22,Vector3(length,0.44,0.12),tangent,normal)
            _box("stone",mid+normal*0.08+Vector3.UP*(h-0.18),Vector3(length,0.22,0.22),tangent,normal)
            if historic:
                for floor_index in range(1,floors):
                    _box("stone",mid+normal*0.05+Vector3.UP*(floor_index*floor_height),Vector3(length,0.13,0.13),tangent,normal)
        if type in ["church","cathedral"] and length>=6.0 and faces_square(a,b,normal,square):
            _church_front(a,b,tangent,normal,h)
            continue
        if length<3.2 or floor_height<2.0 or type in ["garage","garages","shed","roof","ruins","church","chapel","industrial","warehouse"]:continue
        var arcade:=length>=3.2 and floor_height>=2.5 and faces_square(a,b,normal,square)
        if arcade:
            var run: Dictionary=feature.get("ducale_porticoes",{}).get(str(i),{})
            if run.is_empty():
                _arcade(a,b,tangent,normal,floor_height)
                _historic_upper(a,b,tangent,normal,h,floor_height)
            else:
                _open_portico(run,tangent,normal)
                _portico_upper(run,tangent,normal,h)
            continue
        # Decorative accessories stay high or close to the mapped wall.
        if residential and length>=6.0 and facade_accessories<MAX_FACADE_ACCESSORIES:
            var corner:=a+tangent*.22+normal*.08
            _box("gutter",corner+Vector3.UP*(h*.5+.2),Vector3(.095,maxf(.2,h-.4),.095),tangent,normal)
            for bracket in range(1,mini(floors+1,7)):
                _box("iron",corner+Vector3.UP*(float(bracket)*h/float(floors+1)),Vector3(.14,.045,.14),tangent,normal)
            facade_accessories+=1
        var storefront:=not arcade and commercial and i==0 and length>=5.0 and floor_height>=2.6 and windows_count<MAX_WINDOWS
        if storefront:_shopfront(a,b,tangent,normal,floor_height,id_hash)
        var columns:=clampi(floori(length/3.0),1,14)
        var door_column:=columns/2
        for floor_index in range(floors):
            if (storefront or arcade) and floor_index==0:continue
            for column in range(columns):
                if windows_count>=MAX_WINDOWS:break
                var middle:=a.lerp(b,(column+0.5)/columns)+normal*0.04
                var is_door:=floor_index==0 and i==0 and column==door_column
                if is_door:
                    _rect("stone",middle+Vector3.UP*1.18,tangent,1.44,2.36)
                    _rect("door",middle+normal*0.025+Vector3.UP*1.1,tangent,1.18,2.15)
                else:
                    var at:=middle+Vector3.UP*(floor_height*floor_index+floor_height*0.57)
                    var wh:=minf(1.35,floor_height*0.48)
                    _rect("stone",at,tangent,1.28,wh+0.18)
                    # Stable per-window choices, not a random flicker each refresh.
                    var lit: bool=residential and posmod(id_hash+i*31+floor_index*17+column*13,7)<2
                    _rect("glass_warm" if lit else "glass",at+normal*0.02,tangent,1.05,wh)
                    _rect("frame",at+normal*0.035,tangent,0.055,wh)
                    _rect("frame",at+normal*0.035,tangent,1.05,0.055)
                    if residential:
                        _rect(shutter_kind,at-tangent*0.69+normal*0.03,tangent,0.28,wh)
                        _rect(shutter_kind,at+tangent*0.69+normal*0.03,tangent,0.28,wh)
                    if historic:
                        # Recessed lintel and projecting sill distinguish old plaster facades.
                        _box("stone",at+normal*.055+Vector3.UP*(wh*.5+.09),Vector3(1.42,.10,.10),tangent,normal)
                        _box("stone",at+normal*0.065-Vector3.UP*(wh*0.5+0.06),Vector3(1.43,0.12,0.16),tangent,normal)
                    if residential and floor_index>0 and floor_index<5 and posmod(id_hash+i+column,5)==0:
                        var deck:=middle+Vector3.UP*(floor_index*floor_height+0.12)+normal*0.46
                        _box("stone",deck,Vector3(1.65,0.15,0.9),tangent,normal)
                        _box("iron",deck+normal*0.42+Vector3.UP*0.88,Vector3(1.65,0.055,0.055),tangent,normal)
                        _box("iron",deck+normal*0.42+Vector3.UP*0.17,Vector3(1.65,.045,.045),tangent,normal)
                        for rail in range(5):
                            _box("iron",deck+normal*0.42+tangent*(rail-2)*0.38+Vector3.UP*0.48,Vector3(0.035,0.82,0.035),tangent,normal)
                    if residential and floor_index>0 and floor_index<5 and posmod(id_hash+i*19+column*7+floor_index*13,8)==0 and facade_accessories<MAX_FACADE_ACCESSORIES:
                        # Window boxes are above street level, not new obstacles.
                        var planter:=at-Vector3.UP*(wh*.5+.17)+normal*.12
                        _box("planter_clay",planter,Vector3(.88,.16,.22),tangent,normal)
                        for plant in range(5):
                            var stem:=planter+tangent*(float(plant)-2.0)*.16+Vector3.UP*.13
                            _box("leaves",stem,Vector3(.13,.14,.12),tangent,normal)
                            _box("flower_red" if posmod(id_hash+plant,2)==0 else "flower_pink",stem+Vector3.UP*.09,Vector3(.10,.065,.09),tangent,normal)
                        facade_accessories+=1
                    if residential and not historic and floor_index>0 and posmod(id_hash+i*23+column*7+floor_index*11,9)==0 and facade_accessories<MAX_FACADE_ACCESSORIES:
                        var ac:=at+tangent*.72-Vector3.UP*.76+normal*.13
                        _box("ac_case",ac,Vector3(.70,.40,.22),tangent,normal)
                        for vent in range(4):
                            _rect("iron",ac+normal*.116+Vector3.UP*(float(vent)-1.5)*.07,tangent,.54,.025)
                        facade_accessories+=1
                    windows_count+=1

func _shopfront(a: Vector3,b: Vector3,tangent: Vector3,normal: Vector3,floor_height: float,id_hash: int) -> void:
    var length:=a.distance_to(b)
    var middle: Vector3=(a+b)*0.5+normal*0.07
    var width:=minf(length-0.7,10.0)
    var glass_height:=minf(1.95,floor_height-0.65)
    var center:=middle+Vector3.UP*(glass_height*0.5+0.26)
    _rect("shop_frame",center,tangent,width,glass_height+0.16)
    var bays:=clampi(floori(width/1.6),2,6)
    var bay_width:=width/float(bays)
    for i in range(bays):
        var at:=center+tangent*((float(i)+0.5)*bay_width-width*0.5)+normal*0.025
        _rect("shop_glass",at,tangent,bay_width-0.10,glass_height)
        _rect("shop_frame",at+normal*0.02,tangent,bay_width-0.09,0.045)
        # Opaque decorative display behind the painted glass facade.
        # The real shop interior is still a separate gameplay location.
        if absf((float(i)+.5)*bay_width-width*.5)>.65:
            var shelf:=at+normal*.026-Vector3.UP*(glass_height*.27)
            _rect("display_back",shelf,tangent,bay_width*.82,glass_height*.37)
            _rect("shop_frame",shelf-Vector3.UP*(glass_height*.19)+normal*.008,tangent,bay_width*.85,.045)
            for product in range(3):
                var color_kind: String=["display_cream","display_ochre","display_green"][posmod(id_hash+i+product,3)]
                var package:=shelf+tangent*(float(product)-1.0)*bay_width*.23+normal*.012
                _rect(color_kind,package,tangent,bay_width*.15,glass_height*.23)
    var door_at:=center+normal*0.055
    _rect("shop_frame",door_at,tangent,0.95,glass_height)
    _rect("shop_glass",door_at+normal*0.02,tangent,0.79,glass_height-0.12)
    _rect("iron",door_at+normal*0.045+tangent*0.30,tangent,0.035,0.24)
    var awning_at:=middle+Vector3.UP*minf(floor_height-0.15,2.62)+normal*0.53
    var awning_kind: String="awning_red" if posmod(id_hash,2)==0 else "awning_green"
    _box(awning_kind,awning_at,Vector3(width,0.10,1.04),tangent,normal)
    _box(awning_kind,awning_at+normal*0.50-Vector3.UP*0.10,Vector3(width,0.18,0.06),tangent,normal)
    for stripe in range(ceili(width/.5)):
        var start: float=-width*.5+float(stripe)*.5
        var strip_width:=minf(.22,width*.5-start)
        if strip_width<=0.0:continue
        var offset:=start+strip_width*.5
        _rect("display_cream",awning_at+tangent*offset+normal*.535-Vector3.UP*.10,tangent,strip_width,.15)
    windows_count+=bays

# Only nearly rectangular houses receive a gable. Irregular footprints retain the
# original triangulated roof rather than extending outside the mapped polygon.
func pitched_roof(feature: Dictionary) -> PackedVector3Array:
    var out:=PackedVector3Array()
    var points: Array=feature["points"]
    var kind:=str(feature.get("kind","yes"))
    if points.size()!=4 or kind not in ["house","detached","terrace","residential","yes"]:return out
    var h:=float(feature["height"])
    if h<3.0 or h>13.0:return out
    var corners: Array[Vector3]=[]
    for p in points:corners.append(Vector3(float(p[0]),h,float(p[1])))
    var e:=corners[1]-corners[0]
    var f:=corners[3]-corners[0]
    if e.length()<3 or f.length()<3 or e.length()>35 or f.length()>35:return out
    if absf(e.normalized().dot(f.normalized()))>0.06 or (corners[0]+e+f).distance_to(corners[2])>0.25:return out
    if f.length()>e.length():
        var first: Vector3=corners.pop_front()
        corners.append(first)
    var rise:=clampf(corners[0].distance_to(corners[3])*0.23,0.65,2.8)
    var r0: Vector3=(corners[0]+corners[3])*0.5+Vector3.UP*rise
    var r1: Vector3=(corners[1]+corners[2])*0.5+Vector3.UP*rise
    out.append_array(PackedVector3Array([corners[0],corners[1],r1,corners[0],r1,r0,corners[3],r0,r1,corners[3],r1,corners[2]]))
    var wall_key: String="wall_%d" % posmod(str(feature.get("id","")).hash(),PALETTE.size())
    var verts: PackedVector3Array=batches.get(wall_key,PackedVector3Array())
    verts.append_array(PackedVector3Array([corners[0],r0,corners[3],corners[1],corners[2],r1]))
    batches[wall_key]=verts
    return out

func road(record: Dictionary) -> void:
    var a:=Vector3(float(record["a"][0]),0.045,float(record["a"][1]))
    var b:=Vector3(float(record["b"][0]),0.045,float(record["b"][1]))
    var length:=a.distance_to(b)
    if length<0.1:return
    var direction: Vector3=(b-a)/length
    var side:=Vector3(-direction.z,0,direction.x)
    var width:=float(record["width"])
    var kind:=str(record.get("kind",""))
    var sidewalk:=str(record.get("sidewalk",""))
    if bool(record.get("bridge",false)) and not bool(record.get("tunnel",false)):
        _bridge_edges(a,b,direction,side,width,sidewalk)
    if kind in ["motorway","trunk","motorway_link","trunk_link"]:
        # Roadside white edge lines on major paved roads. No invented sidewalks.
        if width>=3.0 and str(record.get("surface","")) not in ["gravel","ground","dirt","unpaved"]:
            for sign_value in [-1.0,1.0]:
                var edge:=side*float(sign_value)*(width*0.5-0.18)
                var start:=a+edge+Vector3.UP*0.012
                var end:=b+edge+Vector3.UP*0.012
                _quad("mark",start-side*0.065,end-side*0.065,end+side*0.065,start+side*0.065)
        return
    if kind in ["track","footway","path","cycleway","steps","pedestrian","service","living_street"]:return
    if width<4.5:return
    for sign_value in [-1.0,1.0]:
        var sign_num: float=sign_value
        var allowed:=sidewalk in ["both","yes"] or sidewalk=="left" and sign_num<0 or sidewalk=="right" and sign_num>0
        if sidewalk in ["no","none","separate"]:allowed=false
        if sidewalk.is_empty():allowed=width>=5.0 # older cached maps, provisional pavement
        if allowed:
            var inner:=side*sign_num*(width*0.5)
            var outer:=side*sign_num*(width*0.5+1.05)
            _quad("pavement",a+inner+Vector3.UP*0.035,b+inner+Vector3.UP*0.035,b+outer+Vector3.UP*0.035,a+outer+Vector3.UP*0.035)
            _quad("curb",a+inner,b+inner,b+inner+Vector3.UP*0.035,a+inner+Vector3.UP*0.035)
    if width>=6.0 and str(record.get("oneway","no")) not in ["yes","1","true","-1"] and str(record.get("junction",""))!="roundabout" and str(record.get("surface","")) not in ["sett","cobblestone","paving_stones","gravel","dirt","ground","unpaved"]:
        for i in range(ceili(length/7.0)):
            var start:=a+direction*(i*7.0)+Vector3.UP*0.012
            var end:=a+direction*minf(length,i*7.0+2.5)+Vector3.UP*0.012
            _quad("mark",start-side*0.055,end-side*0.055,end+side*0.055,start+side*0.055)
    if lamps_count>=MAX_LAMPS or length<12:return
    var loc: Vector3=a.lerp(b,0.5)+side*(width*0.5+0.65)
    var key:=Vector2i(roundi(loc.x/22.0),roundi(loc.z/22.0))
    if seen_lamps.has(key):return
    seen_lamps[key]=true
    lamps_count+=1
    _box("iron",loc+Vector3.UP*1.75,Vector3(0.09,3.5,0.09),direction,side)
    _box("iron",loc+Vector3.UP*3.46-side*0.28,Vector3(0.10,0.09,0.62),direction,side)
    var bulb:=loc+Vector3.UP*3.39-side*0.56
    _box("lamp",bulb,Vector3(0.24,0.13,0.36),direction,side)
    lamp_positions.append(bulb-Vector3.UP*0.13)

func _bridge_edges(a: Vector3,b: Vector3,direction: Vector3,side: Vector3,width: float,sidewalk: String) -> void:
    var length:=a.distance_to(b)
    if length<0.1:return
    for sign_value in [-1.0,1.0]:
        var s: float=float(sign_value)
        var has_walk:=sidewalk in ["both","yes"] or (sidewalk=="left" and s<0) or (sidewalk=="right" and s>0) or (sidewalk.is_empty() and width>=5)
        var offset:=side*s*(width*0.5+(1.12 if has_walk else 0.12))
        var center: Vector3=(a+b)*0.5+offset
        _box("bridge_concrete",center+Vector3.UP*0.10,Vector3(length,0.20,0.24),direction,side)
        for h in [0.47,0.96]:
            _box("iron",center+Vector3.UP*float(h),Vector3(length,0.065,0.065),direction,side)
        var posts:=maxi(1,ceili(length/2.6))
        for i in range(posts):
            var at:=a.lerp(b,float(i)/posts)+offset
            _box("iron",at+Vector3.UP*0.58,Vector3(0.10,1.12,0.10),direction,side)

# Historical cast-iron stand inspired by the square's 1911 fixtures.
# Globe layout is a procedural approximation, not a surveyed casting.
func ducale_lamp(record: Dictionary) -> void:
    var at:=Vector3(float(record["point"][0]),.031,float(record["point"][1]))
    var tangent:=Vector3.RIGHT
    var normal:=Vector3.BACK
    var profile=[Vector2(0,.28),Vector2(.10,.28),Vector2(.15,.22),Vector2(.45,.19),Vector2(.52,.23),Vector2(.58,.14),Vector2(.90,.11),Vector2(1.0,.15),Vector2(1.09,.08),Vector2(3.25,.065),Vector2(3.37,.13),Vector2(3.48,.13),Vector2(3.55,.07)]
    _stone_profile("ducale_iron",at,profile,tangent,normal)
    for sign_value in [-1.0,1.0]:
        var sign_num:=float(sign_value)
        for n in range(12):
            var angle:=PI*float(n)/12.0
            var next_angle:=PI*float(n+1)/12.0
            var p:=at+Vector3(sign_num*(.39-.39*cos(angle)),3.32+.26*sin(angle),0)
            var q:=at+Vector3(sign_num*(.39-.39*cos(next_angle)),3.32+.26*sin(next_angle),0)
            var mid: Vector3=(p+q)*.5
            # Small rounded cast segments retain the curved ornamental silhouette.
            _foliage("ducale_iron",mid,Vector3(.085,.085,.085))
        _box("ducale_iron",at+Vector3(sign_num*.78,3.49,0),Vector3(.075,.34,.075),tangent,normal)
        var globe:=at+Vector3(sign_num*.78,3.83,0)
        _foliage("lamp",globe,Vector3(.19,.22,.19))
        _stone_profile("ducale_iron",globe,[Vector2(-.27,.13),Vector2(-.19,.17),Vector2(-.14,.11)],tangent,normal)
    var central:=at+Vector3.UP*4.02
    _foliage("lamp",central,Vector3(.23,.25,.23))
    _stone_profile("ducale_iron",at,[Vector2(3.48,.10),Vector2(3.72,.10),Vector2(3.79,.19),Vector2(3.83,.14)],tangent,normal)
    lamp_positions.append(central-Vector3.UP*.2)

# Outdoor cafe cluster, inside the same footprint used by Java free space.
func ducale_table(record: Dictionary) -> void:
    var at:=Vector3(float(record["point"][0]),.032,float(record["point"][1]))
    var tangent:=Vector3.RIGHT
    var normal:=Vector3.BACK
    _stone_profile("ducale_iron",at,[Vector2(0,.21),Vector2(.05,.21),Vector2(.09,.13),Vector2(.15,.045),Vector2(.71,.045),Vector2(.73,.17)],tangent,normal)
    _stone_profile("cafe_table",at,[Vector2(.73,.39),Vector2(.77,.40),Vector2(.79,.39),Vector2(.79,0)],tangent,normal)
    for sign_value in [-1.0,1.0]:
        var sign_num:=float(sign_value)
        var chair:=at+Vector3(sign_num*.64,0,0)
        for x in [-.15,.15]:
            for z in [-.15,.15]:
                _box("ducale_iron",chair+Vector3(float(x),.22,float(z)),Vector3(.034,.44,.034),tangent,normal)
        _box("cafe_seat",chair+Vector3.UP*.45,Vector3(.36,.05,.36),tangent,normal)
        _box("ducale_iron",chair+Vector3(sign_num*.17,.65,0),Vector3(.035,.45,.34),tangent,normal)
        _box("cafe_seat",chair+Vector3(sign_num*.19,.76,0),Vector3(.045,.21,.34),tangent,normal)
    for offset in [-.17,.17]:
        var cup:=at+Vector3(float(offset),.79,0)
        _stone_profile("cafe_cup",cup,[Vector2(0,.075),Vector2(.012,.075),Vector2(.012,.043),Vector2(.055,.05),Vector2(.061,.035)],tangent,normal)
        _stone_profile("cafe_coffee",cup,[Vector2(.058,.036),Vector2(.058,0)],tangent,normal)

func bench(record: Dictionary) -> void:
    var at:=Vector3(float(record["point"][0]),0,float(record["point"][1]))
    var angle:=float(posmod(str(record.get("id","")).hash(),4))*PI/2.0
    var tangent:=Vector3(cos(angle),0,sin(angle))
    var normal:=Vector3(-tangent.z,0,tangent.x)
    for sign_value in [-1.0,1.0]:
        _box("iron",at+tangent*float(sign_value)*0.65+Vector3.UP*0.25,Vector3(0.09,0.50,0.45),tangent,normal)
    _box("bark",at+Vector3.UP*0.50,Vector3(1.65,0.09,0.49),tangent,normal)
    _box("bark",at+Vector3.UP*0.83+normal*0.22,Vector3(1.65,0.29,0.09),tangent,normal)
    # A compact bench-end waste basket occupies the existing furniture envelope.
    if posmod(str(record.get("id","")).hash(),3)==0:
        var basket:=at+tangent*.65+Vector3.UP*.70
        _box("litter_bin",basket,Vector3(.32,.38,.32),tangent,normal)
        _box("iron",basket+Vector3.UP*.20,Vector3(.35,.035,.35),tangent,normal)
        _rect("litter_slot",basket+normal*.163+Vector3.UP*.08,tangent,.22,.07)

func _foliage(kind: String,at: Vector3,radius: Vector3) -> void:
    var rings:=6
    var sides:=10
    if not batches.has(kind):batches[kind]=PackedVector3Array()
    var vertices: PackedVector3Array=batches[kind]
    for ring in range(rings):
        var lower: float=-PI/2.0+PI*ring/rings
        var upper: float=-PI/2.0+PI*(ring+1)/rings
        for i in range(sides):
            var a:=TAU*i/sides
            var b:=TAU*(i+1)/sides
            var p:=at+Vector3(cos(lower)*cos(a),sin(lower),cos(lower)*sin(a))*radius
            var q:=at+Vector3(cos(lower)*cos(b),sin(lower),cos(lower)*sin(b))*radius
            var r:=at+Vector3(cos(upper)*cos(b),sin(upper),cos(upper)*sin(b))*radius
            var s:=at+Vector3(cos(upper)*cos(a),sin(upper),cos(upper)*sin(a))*radius
            if ring>0:vertices.append_array(PackedVector3Array([p,q,r]))
            if ring<rings-1:vertices.append_array(PackedVector3Array([p,r,s]))
    batches[kind]=vertices

# Low-sided tapered cylinders are batched with the existing bark mesh.
func _branch(a: Vector3,b: Vector3,base_radius: float,tip_radius: float) -> void:
    var axis: Vector3=(b-a).normalized()
    var right: Vector3=axis.cross(Vector3.FORWARD).normalized()
    if right.length_squared()<.01:right=axis.cross(Vector3.RIGHT).normalized()
    var other: Vector3=axis.cross(right).normalized()
    for i in range(7):
        var t0:=TAU*float(i)/7.0
        var t1:=TAU*float(i+1)/7.0
        var p:=right*cos(t0)+other*sin(t0)
        var q:=right*cos(t1)+other*sin(t1)
        _quad("bark",a+p*base_radius,a+q*base_radius,b+q*tip_radius,b+p*tip_radius)

func tree(record: Dictionary) -> void:
    var at:=Vector3(float(record["point"][0]),0,float(record["point"][1]))
    var key:=str(record.get("id",str(record["point"]))).hash()
    var variation:=float(posmod(key,7))*.08+.85
    var angle:=float(posmod(key,360))*PI/180.0
    var slender:=posmod(key,4)==0
    var height:=4.9*variation if slender else 3.8*variation
    var crown_width:=.82*variation if slender else 1.28*variation
    var lean:=Vector3(cos(angle),0,sin(angle))*.13
    var fork:=at+Vector3.UP*(height*.58)+lean
    _branch(at,fork,.15*variation,.085*variation)
    _branch(fork,at+Vector3.UP*height+lean,.085*variation,.025)
    for i in range(3):
        var theta:=angle+float(i)*TAU/3.0
        var lateral:=Vector3(cos(theta),0,sin(theta))*crown_width*.72
        var tip:=at+Vector3.UP*(height*.79+float(i%2)*.35)+lateral
        _branch(fork,tip,.065*variation,.02)
        _foliage("leaves" if i%2==0 else "leaves_light",tip,Vector3(crown_width*.84,variation*.88,crown_width*.78))
    _foliage("leaves_light",at+Vector3.UP*height+lean,Vector3(crown_width*.78,variation*1.02,crown_width*.78))

static func roof_kind(building_kind: String) -> String:
    return "flat" if building_kind in ["industrial","warehouse","commercial","retail","garage","garages","roof"] else "clay"

static func texture_kind(kind: String) -> String:
    if kind in ["castle_brick","castle_terracotta"]:return "brick"
    if kind.begins_with("wall_") or kind in ["stone","bridge_concrete","historic_trim","historic_stone","ducale_column","ducale_upper"]:return "stucco"
    if kind in ["pavement","stone_road","curb"]:return "paving"
    if kind in ["door","shutter","shutter_blue","shutter_brown","bark"]:return "wood"
    return ""

static func street_sign_candidate(record: Dictionary) -> bool:
    if bool(record.get("bridge",false)) or bool(record.get("tunnel",false)):return false
    if str(record.get("kind","")) not in ["residential","living_street","tertiary","secondary","pedestrian"]:return false
    var a:=Vector2(float(record["a"][0]),float(record["a"][1]))
    var b:=Vector2(float(record["b"][0]),float(record["b"][1]))
    return a.distance_to(b)>=8.0

static func material(kind: String) -> StandardMaterial3D:
    var mat:=StandardMaterial3D.new()
    var colors: Dictionary={"historic_trim":Color("#dfc39b"),"historic_stone":Color("#c5a47e"),"historic_shop":Color("#514b41"),"historic_frame":Color("#a08058"),"historic_shade":Color("#a78c71"),"arcade_shadow":Color("#40382f"),"shop_frame":Color("#424c4b"),"shop_glass":Color("#586b70"),"awning_red":Color("#963e37"),"awning_green":Color("#486b53"),"bridge_concrete":Color("#a4a39a"),"waterway":Color("#467b80"),"stone_road":Color("#8b8378"),"dirt_road":Color("#9b896b"),"stone":Color("#d7cab4"),"glass":Color("#43555e"),"door":Color("#6c4c38"),"frame":Color("#a9a197"),"shutter":Color("#526c5a"),"iron":Color("#40484b"),"pavement":Color("#b2aba1"),"curb":Color("#d0c9bd"),"mark":Color("#e0d9c4"),"lamp":Color("#f4db9a"),"bark":Color("#70543d"),"leaves":Color("#657e4c"),"leaves_light":Color("#80985c")}
    mat.albedo_color=PALETTE[int(kind.trim_prefix("wall_"))] if kind.begins_with("wall_") else colors.get(kind,Color.WHITE)
    if kind=="duomo_plaster":mat.albedo_color=Color("#d0ad95")
    if kind=="duomo_cream":mat.albedo_color=Color("#e3d4bf")
    if kind=="duomo_stone":mat.albedo_color=Color("#bcb0a0")
    if kind=="duomo_recess":mat.albedo_color=Color("#a48a77")
    if kind=="duomo_glass":mat.albedo_color=Color("#49616a")
    if kind=="cafe_table":mat.albedo_color=Color("#e2d5bd")
    if kind=="cafe_seat":mat.albedo_color=Color("#806448")
    if kind=="cafe_cup":mat.albedo_color=Color("#f1eee4")
    if kind=="cafe_coffee":mat.albedo_color=Color("#35221b")
    if kind=="ducale_iron":
        mat.albedo_color=Color("#303630")
        mat.metallic=.65
    if kind=="ducale_column":mat.albedo_color=Color("#c9b9a4")
    if kind=="ducale_fresco":mat.albedo_color=Color("#a66b50")
    if kind=="castle_terracotta":mat.albedo_color=Color("#b87951")
    if kind=="castle_brick":mat.albedo_color=Color("#a56f56")
    if kind=="castle_stone":mat.albedo_color=Color("#b9a18a")
    if kind=="castle_shadow":mat.albedo_color=Color("#42322d")
    if kind=="tower_copper":mat.albedo_color=Color("#668c80")
    if kind=="ducale_upper":mat.albedo_color=Color("#d4b381")
    if kind=="ducale_roof":mat.albedo_color=Color("#935d46")
    if kind=="ducale_ochre":mat.albedo_color=Color("#d4b381")
    if kind=="shutter_blue":mat.albedo_color=Color("#526c7b")
    if kind=="shutter_brown":mat.albedo_color=Color("#795f46")
    mat.cull_mode=BaseMaterial3D.CULL_DISABLED
    mat.roughness=0.87
    if kind=="litter_bin":mat.albedo_color=Color("#53645a")
    if kind=="litter_slot":mat.albedo_color=Color("#252b28")
    if kind=="planter_clay":mat.albedo_color=Color("#9a5d40")
    if kind=="flower_red":mat.albedo_color=Color("#ad303b")
    if kind=="flower_pink":mat.albedo_color=Color("#dc88ab")
    if kind=="display_back":mat.albedo_color=Color("#776b55")
    if kind=="display_cream":mat.albedo_color=Color("#ddd1ad")
    if kind=="display_ochre":mat.albedo_color=Color("#b8904d")
    if kind=="display_green":mat.albedo_color=Color("#71856a")
    if kind=="gutter":
        mat.albedo_color=Color("#817b70")
        mat.metallic=.55
    if kind=="ac_case":mat.albedo_color=Color("#c8c9c4")
    if kind=="glass_warm":
        mat.albedo_color=Color("#53616a")
        mat.roughness=.38
        mat.emission_enabled=true
        mat.emission=Color("#ffc984")
        mat.emission_energy_multiplier=0.0
    if kind=="glass":
        mat.roughness=.32
    if kind=="iron":
        mat.metallic=.45
        mat.roughness=.55
    if kind=="shop_glass":
        mat.roughness=0.25
        mat.emission_enabled=true
        mat.emission=Color("#e4c69d")
        mat.emission_energy_multiplier=0.08
    if kind=="waterway":
        mat.roughness=0.22
        mat.metallic=0.12
    if kind=="lamp":
        mat.emission_enabled=true
        mat.emission=Color("#ffcf88")
        mat.emission_energy_multiplier=0.65
    return mat
