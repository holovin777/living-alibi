#!/usr/bin/env python3
"""Export stable walk graph and building-to-street anchors for the Java geo world."""
import argparse
import json
import math
from collections import defaultdict
from pathlib import Path

def export(source, destination):
    city = json.loads(source.read_text(encoding="utf-8"))
    graph = city["graph"]
    edges = sorted({tuple(sorted((str(e["a"]), str(e["b"])))) for e in graph["edges"] if e.get("walk")})
    ids = sorted({n for edge in edges for n in edge})
    points = {n: graph["nodes"][n] for n in ids}
    if len(points) < 2:
        raise ValueError("No usable public walking network")
    buckets = defaultdict(list)
    cell = 64
    for n, (x, y) in points.items():
        buckets[math.floor(x/cell), math.floor(y/cell)].append(n)
    rows = ["N\t%s\t%.2f\t%.2f" % (n, *points[n]) for n in ids]
    rows.extend("E\t%s\t%s" % edge for edge in edges)
    # Separate motor nodes: preserve the pedestrian graph and its components.
    motor = {}
    for e in graph["edges"]:
        for a,b,flag,speed_key in (("a","b","drive_ab","speed_ab"),("b","a","drive_ba","speed_ba")):
            if e.get(flag):
                edge = (str(e[a]),str(e[b]))
                speed = max(5, min(72, int(e.get(speed_key, 36))))
                motor[edge] = min(speed, motor.get(edge, speed))
    motor_ids = sorted({n for edge in motor for n in edge})
    rows.extend("M\t%s\t%.2f\t%.2f" % (n,*graph["nodes"][n]) for n in motor_ids)
    rows.extend("D\t%s\t%s\t%d" % (*edge, motor[edge]) for edge in sorted(motor))
    rows.extend("S\t%s\t%d" % (n, int(offset)) for n, offset in graph.get("signals", {}).items() if n in motor_ids)
    # Same metric coordinate system as Godot; export collision geometry even
    # for buildings that have no nearby public walking node.
    if "bounds" in city and "origin" in city:
        south, west, north, east = city["bounds"]
        lat, lon = city["origin"]
        factor = 111320 * math.cos(math.radians(lat))
        rows.append("LIMIT\t%.2f\t%.2f\t%.2f\t%.2f" % ((west-lon)*factor,(lat-north)*111132,(east-lon)*factor,(lat-south)*111132))
    crossing_points = {tuple(c["point"]) for chunk in city["chunks"].values() for c in chunk.get("controls", []) if c.get("kind") == "crossing"}
    rows.extend("CROSSING\t%.2f\t%.2f" % point for point in sorted(crossing_points))
    for table in city.get("ducale_tables", []):
        rows.append("CAFE_TABLE\t%s\t%.2f\t%.2f" % (table["id"],*table["point"]))
        rows.append("FOOTPRINT\t"+table["id"]+"\t"+"\t".join("%.2f"%v for p in table["footprint"] for v in p))
    seen = set()
    for chunk in city["chunks"].values():
        for b in chunk["buildings"]:
            bid = str(b["id"])
            if bid in seen:
                continue
            seen.add(bid)
            polygon = b["points"]
            for edge,run in b.get("ducale_porticoes",{}).items():
                for i,column in enumerate(run["columns"]):
                    rows.append("FOOTPRINT\t"+f"ducale-column-{bid}-{edge}-{i}"+"\t"+"\t".join("%.2f"%value for point in column for value in point))
            if len(polygon) >= 3:
                rows.append("FOOTPRINT\t" + bid + "\t" + "\t".join("%.2f" % value for point in polygon for value in point))
            if b.get("bramante_base") or bid == "200362886":
                continue  # Preserve collision, but never assign a fictional shop/home here.
            x = sum(p[0] for p in polygon)/len(polygon)
            y = sum(p[1] for p in polygon)/len(polygon)
            cx, cy = math.floor(x/cell), math.floor(y/cell)
            candidates = [n for i in range(cx-2,cx+3) for j in range(cy-2,cy+3)
                          for n in buckets[i,j]]
            if not candidates:
                continue
            n = min(candidates, key=lambda n: ((points[n][0]-x)**2+(points[n][1]-y)**2,n))
            if math.dist(points[n],(x,y)) > 120:
                continue
            rows.append("B\t%s\t%s" % (bid,n))
            # Export actual facade candidates; Java validates collision clearance
            # and selects a distinct mapped building for each fictional service.
            if b.get("kind","yes") in ("garage","garages","shed","roof","ruins","church","chapel") or float(b.get("height",0)) < 2.5:
                continue
            area = sum(a[0]*q[1]-q[0]*a[1] for a,q in zip(polygon,polygon[1:]+polygon[:1]))
            for i,(a,q) in enumerate(zip(polygon,polygon[1:]+polygon[:1])):
                dx,dz=q[0]-a[0],q[1]-a[1]
                length=math.hypot(dx,dz)
                if length<2.5:
                    continue
                nx,nz=(dz/length,-dx/length) if area>=0 else (-dz/length,dx/length)
                tx,tz=dx/length,dz/length
                along=max(1.1,min(length-1.1,(points[n][0]-a[0])*tx+(points[n][1]-a[1])*tz))
                wx,wz=a[0]+along*tx,a[1]+along*tz
                sx,sz=wx+nx*1.6,wz+nz*1.6
                rows.append("DOOR\t%s\t%s\t%d\t%.3f\t%.3f\t%.6f\t%.6f\t%.3f\t%.3f" % (bid,n,i,wx,wz,nx,nz,sx,sz))
    destination.parent.mkdir(parents=True,exist_ok=True)
    tmp = destination.with_suffix(".tmp")
    tmp.write_text("\n".join(sorted(rows))+"\n",encoding="utf-8")
    tmp.replace(destination)

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source",type=Path)
    parser.add_argument("destination",type=Path)
    args = parser.parse_args()
    export(args.source,args.destination)
