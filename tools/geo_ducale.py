#!/usr/bin/env python3
"""Derive provisional open arcade bays from the cached OSM geometry.

No surveyed dimensions are implied. Keep the original rear wall and reject
extensions with mapped obstacles or road conflicts. Exported column footprints
are used by both Godot and the Java free-space model.
"""
import json
import math
import sys
from pathlib import Path
from geo_passages import inside, intersects, cells, clean
from collections import defaultdict

VERSION = 4
DEPTH = 2.6
HALF_COLUMN = 0.29

def distance_segment(p,a,b):
    dx,dz=b[0]-a[0],b[1]-a[1]
    t=max(0,min(1,((p[0]-a[0])*dx+(p[1]-a[1])*dz)/max(dx*dx+dz*dz,1e-12)))
    return math.dist(p,(a[0]+dx*t,a[1]+dz*t))

def enrich(city):
    chunks=city["chunks"]
    buildings=[b for chunk in chunks.values() for b in chunk["buildings"]]
    for b in buildings:
        b.pop("ducale_porticoes",None)
    square=clean(city.get("land",{}).get("square-33439855",{}).get("points",[]))
    if len(square)<3:
        return 0
    center=[sum(p[i] for p in square)/len(square) for i in (0,1)]
    nearby=[b for b in buildings if any(math.dist(p,center)<115 for p in b["points"])]
    polys=[clean(b["points"]) for b in nearby]
    graph=city["graph"]
    nodes=graph["nodes"]
    edges=[]
    for e in graph["edges"]:
        a,b=nodes[e["a"]],nodes[e["b"]]
        if min(math.dist(a,center),math.dist(b,center))<160 and (e.get("walk") or e.get("drive_ab") or e.get("drive_ba")):
            edges.append((a,b,bool(e.get("drive_ab") or e.get("drive_ba")),float(e.get("width",3))))
    occupied=[]
    runs=0
    for index,feature in sorted(enumerate(nearby),key=lambda pair:str(pair[1]["id"])):
        if str(feature.get("id")).split("-passage-")[0] in {"200362884", "200362885", "200362886", "200362892"}:
            continue  # Castle buildings must not gain Piazza shop arcades.
        if feature.get("kind") in ("church","cathedral","chapel","garage","garages","shed","roof","ruins","industrial","warehouse") or float(feature["height"])<5.5:
            continue
        poly=polys[index]
        if len(poly)<3:
            continue
        winding=sum(a[0]*b[1]-b[0]*a[1] for a,b in zip(poly,poly[1:]+poly[:1]))
        # Keep edge indices aligned with the original mesh polygon.
        if len(poly)!=len(feature["points"]):
            continue
        for i,(a,b) in enumerate(zip(poly,poly[1:]+poly[:1])):
            length=math.dist(a,b)
            if length<4.4:
                continue
            tx,tz=(b[0]-a[0])/length,(b[1]-a[1])/length
            nx,nz=(tz,-tx) if winding>=0 else (-tz,tx)
            mid=((a[0]+b[0])/2,(a[1]+b[1])/2)
            if (center[0]-mid[0])*nx+(center[1]-mid[1])*nz<0.75*math.dist(center,mid):
                continue
            if min(distance_segment(mid,p,q) for p,q in zip(square,square[1:]+square[:1]))>6:
                continue
            def at(u,d):
                return [a[0]+tx*u+nx*d,a[1]+tz*u+nz*d]
            start,end=.45,length-.45
            count=max(1,round((end-start)/3.5))
            bay=(end-start)/count
            if bay<2.5:
                continue
            strip=[at(start,.08),at(end,.08),at(end,DEPTH+.32),at(start,DEPTH+.32)]
            # Reject overlaps with other footprints, including containment.
            if any(j!=index and len(p)>=3 and (any(intersects(x,y,p) for x,y in zip(strip,strip[1:]+strip[:1])) or inside(p[0],strip)) for j,p in enumerate(polys)):
                continue
            if any(inside(at(start+(end-start)*k/8,d),poly) for k in range(9) for d in (.15,1.3,DEPTH)):
                continue
            if any(intersects(x,y,old) for old in occupied for x,y in zip(strip,strip[1:]+strip[:1])):
                continue
            # Do not extend a roof into a mapped motor route.
            if any(motor and (intersects(x,y,strip) or min(distance_segment(p,x,y) for p in strip)<min(width/2,3)) for x,y,motor,width in edges):
                continue
            columns=[]
            for k in range(count+1):
                u=start+k*bay
                col=[at(u+du,DEPTH+dv) for du,dv in ((-HALF_COLUMN,-HALF_COLUMN),(HALF_COLUMN,-HALF_COLUMN),(HALF_COLUMN,HALF_COLUMN),(-HALF_COLUMN,HALF_COLUMN))]
                if any(distance_segment(at(u,DEPTH),x,y)<.8 for x,y,_,_ in edges):
                    break
                columns.append(col)
            if len(columns)!=count+1:
                continue
            feature.setdefault("ducale_porticoes",{})[str(i)]={"start":at(start,0),"end":at(end,0),"depth":DEPTH,"columns":columns,"bays":count}
            occupied.append(strip)
            runs+=1
    return runs

def castle_stair_candidates(city):
    """Report mapped stair ways close to the tower, not invented elevation.
    Preserve the road endpoints and any route blocking from the imported graph.
    This is diagnostic metadata only until ground and tower passage are reconciled.
    """
    buildings=[b for chunk in city["chunks"].values() for b in chunk["buildings"]]
    tower=[p for b in buildings if str(b.get("id")).split("-passage-")[0]=="200362886" for p in b["points"]]
    if not tower:
        return []
    graph=city["graph"]
    nodes=graph["nodes"]
    def key(a,b):
        return tuple(sorted((tuple(a),tuple(b))))
    walk={key(nodes[e["a"]],nodes[e["b"]]) for e in graph["edges"] if e.get("walk")}
    records={}
    for chunk in city["chunks"].values():
        for road in chunk.get("roads",[]):
            if road.get("kind")!="steps":
                continue
            a,b=road["a"],road["b"]
            if min(distance_segment(p,a,b) for p in tower)>45:
                continue
            osm_id=str(road["id"])
            segment=key(a,b)
            records.setdefault(osm_id,{})[segment]={"a":a,"b":b,"walk":segment in walk,"width":road["width"]}
    return [{"osm_id":osm_id,"segments":list(segments.values())} for osm_id,segments in sorted(records.items())]

def main():
    source=Path(sys.argv[1])
    city=json.loads(source.read_text(encoding="utf-8"))
    if city.get("ducale_portico_version")==VERSION:
        return
    runs=enrich(city)
    city["ducale_portico_version"]=VERSION
    city["ducale_stair_candidates"]=castle_stair_candidates(city)
    tmp=source.with_suffix(".ducale.tmp")
    tmp.write_text(json.dumps(city,separators=(",",":")),encoding="utf-8")
    tmp.replace(source)
    print(f"Piazza Ducale: {runs} provisional open portico runs; {len(city['ducale_stair_candidates'])} mapped staircase candidate ways near Bramante.",flush=True)

if __name__=="__main__":
    main()
