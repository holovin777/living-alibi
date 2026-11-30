"""Conservative reconciliation of mapped roads and building footprints.
Only explicitly tagged, straight through-building passages in convex footprints
are carved. Other intersections are removed from the usable routing graph.
No third-party Python geometry library required.
"""
import math
from collections import defaultdict

EPS = 1e-7
CELL = 32

def cross(a, b, c):
    return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])

def clean(poly):
    out = []
    for p in poly:
        if not out or math.dist(out[-1], p)>EPS:
            out.append(p)
    if len(out)>1 and math.dist(out[0],out[-1])<=EPS:
        out.pop()
    return out

def area(poly):
    return abs(sum(a[0]*b[1]-a[1]*b[0] for a,b in zip(poly,poly[1:]+poly[:1])))/2

def inside(p, poly):
    hit = False
    for a,b in zip(poly,poly[1:]+poly[:1]):
        if abs(cross(a,b,p))<=EPS and min(a[0],b[0])-EPS<=p[0]<=max(a[0],b[0])+EPS and min(a[1],b[1])-EPS<=p[1]<=max(a[1],b[1])+EPS:
            return True
        if (a[1]>p[1])!=(b[1]>p[1]) and p[0]<(b[0]-a[0])*(p[1]-a[1])/(b[1]-a[1])+a[0]:
            hit=not hit
    return hit

def intersects(a,b,poly):
    if inside(a,poly) or inside(b,poly):
        return True
    for c,d in zip(poly,poly[1:]+poly[:1]):
        if max(a[0],b[0])+EPS<min(c[0],d[0]) or max(c[0],d[0])+EPS<min(a[0],b[0]) or max(a[1],b[1])+EPS<min(c[1],d[1]) or max(c[1],d[1])+EPS<min(a[1],b[1]):
            continue
        if cross(a,b,c)*cross(a,b,d)<=EPS and cross(c,d,a)*cross(c,d,b)<=EPS:
            return True
    return False

def cells(points):
    for x in range(math.floor(min(p[0] for p in points)/CELL),math.floor(max(p[0] for p in points)/CELL)+1):
        for y in range(math.floor(min(p[1] for p in points)/CELL),math.floor(max(p[1] for p in points)/CELL)+1):
            yield x,y

def clip(poly, distance):
    result=[]
    for a,b in zip(poly,poly[1:]+poly[:1]):
        x,y=distance(a),distance(b)
        if x>=-EPS:
            result.append(a)
        if (x>=-EPS)!=(y>=-EPS):
            f=x/(x-y)
            result.append([a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f])
    return clean(result)

def carve(poly, line, width):
    if len(poly)<3 or len(line)<2:
        return None
    turns=[cross(poly[i-1],poly[i],poly[(i+1)%len(poly)]) for i in range(len(poly))]
    if min(turns)<-EPS and max(turns)>EPS:
        return None
    a,b=line[0],line[-1]
    length=math.dist(a,b)
    if length<2 or not intersects(a,b,poly):
        return None
    dx,dy=(b[0]-a[0])/length,(b[1]-a[1])/length
    # OSM commonly places passage endpoints directly on the building boundary.
    def boundary(p):
        return any(abs(cross(c,d,p))<=0.02 and min(c[0],d[0])-0.01<=p[0]<=max(c[0],d[0])+0.01 and min(c[1],d[1])-0.01<=p[1]<=max(c[1],d[1])+0.01 for c,d in zip(poly,poly[1:]+poly[:1]))
    if (inside(a,poly) and not boundary(a)) or (inside(b,poly) and not boundary(b)):
        return None
    if boundary(a):
        a=[a[0]-dx*3.1,a[1]-dy*3.1]
    if boundary(b):
        b=[b[0]+dx*3.1,b[1]+dy*3.1]
    length=math.dist(a,b)
    def lateral(p): return dx*(p[1]-a[1])-dy*(p[0]-a[0])
    def along(p): return dx*(p[0]-a[0])+dy*(p[1]-a[1])
    if any(abs(lateral(p))>0.15 for p in line):
        return None
    half=max(1.0,min(3.0,width/2+0.2))
    left=clip(poly,lambda p:lateral(p)-half)
    right=clip(poly,lambda p:-lateral(p)-half)
    middle=clip(clip(poly,lambda p:half-lateral(p)),lambda p:half+lateral(p))
    if any(len(p)<3 or area(p)<1 for p in (left,right,middle)):
        return None
    if any(along(p)<-EPS or along(p)>length+EPS for p in middle):
        return None
    return left,right,middle

def reconcile(chunks,nodes,edges,passages):
    candidates=defaultdict(list)
    for i, passage in enumerate(passages):
        for cell in cells(passage["points"]):
            candidates[cell].append(i)
    carved=0
    tower_openings=[]
    for chunk in chunks.values():
        new=[]
        for feature in chunk["buildings"]:
            poly=clean(feature["points"])
            options={i for cell in cells(poly) for i in candidates.get(cell,())} if poly else set()
            split=None
            if float(feature["height"])>=4.2:
                for i in sorted(options):
                    path=passages[i]
                    if path.get("tower_only") and str(feature["id"])!="200362886":
                        continue
                    split=carve(poly,path["points"],path["width"])
                    if split:
                        break
            if not split:
                new.append(feature)
                continue
            left,right,middle=split
            tower=str(feature["id"])=="200362886"
            clearance=3.2
            for suffix,part in (("a",left),("b",right)):
                piece=dict(feature,id=str(feature["id"])+"-passage-"+suffix,points=part)
                if tower:
                    piece.update(height=clearance,kind="castle",bramante_base=True)
                new.append(piece)
            roof={"points":middle,"height":float(feature["height"]),"clearance":clearance}
            if tower:
                roof["bramante_original"]=feature
                tower_openings.append(poly)
            chunk.setdefault("passage_roofs",[]).append(roof)
            carved+=1
        chunk["buildings"]=new
    footprints=[]
    index=defaultdict(list)
    for chunk in chunks.values():
        for feature in chunk["buildings"]:
            poly=clean(feature["points"])
            if len(poly)<3:
                continue
            i=len(footprints)
            footprints.append(poly)
            for cell in cells(poly):
                index[cell].append(i)
    blocked=0
    for edge in edges:
        a,b=nodes[edge["a"]],nodes[edge["b"]]
        ids={i for cell in cells([a,b]) for i in index.get(cell,())}
        if any(intersects(a,b,poly) for poly in tower_openings):
            edge.update(drive_ab=False,drive_ba=False)
        if any(intersects(a,b,footprints[i]) for i in ids):
            if edge.get("walk") or edge.get("drive_ab") or edge.get("drive_ba"):
                blocked+=1
            edge.update(walk=False,drive_ab=False,drive_ba=False)
    return carved,blocked
