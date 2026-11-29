package com.holovin.npclife;

import java.util.*;
import static java.lang.Math.*;

/** Spatial index of actual imported building footprints, independent of road routing. */
final class GeoFreeSpace {
    private record Cell(int x,int z){}
    private final Map<Cell,List<List<GeoProjection.Point>>> index=new HashMap<>();
    private double minX=-100000,minZ=-100000,maxX=100000,maxZ=100000;
    private static int cell(double x){return (int)floor(x/32);}
    void read(String[] row){
        if(row[0].equals("LIMIT")){
            minX=Double.parseDouble(row[1]);minZ=Double.parseDouble(row[2]);
            maxX=Double.parseDouble(row[3]);maxZ=Double.parseDouble(row[4]);return;
        }
        if(!row[0].equals("FOOTPRINT")||row.length<8||row.length%2!=0)return;
        var polygon=new ArrayList<GeoProjection.Point>();
        for(int i=2;i<row.length;i+=2)polygon.add(new GeoProjection.Point(Double.parseDouble(row[i]),Double.parseDouble(row[i+1])));
        double x0=polygon.stream().mapToDouble(GeoProjection.Point::x).min().orElseThrow(),x1=polygon.stream().mapToDouble(GeoProjection.Point::x).max().orElseThrow();
        double z0=polygon.stream().mapToDouble(GeoProjection.Point::z).min().orElseThrow(),z1=polygon.stream().mapToDouble(GeoProjection.Point::z).max().orElseThrow();
        for(int x=cell(max(x0,minX));x<=cell(min(x1,maxX));x++)for(int z=cell(max(z0,minZ));z<=cell(min(z1,maxZ));z++)
            index.computeIfAbsent(new Cell(x,z),k->new ArrayList<>()).add(polygon);
    }
    boolean clear(GeoProjection.Point p,double radius){
        if(p.x()-radius<minX||p.x()+radius>maxX||p.z()-radius<minZ||p.z()+radius>maxZ)return false;
        for(int x=cell(p.x()-radius);x<=cell(p.x()+radius);x++)for(int z=cell(p.z()-radius);z<=cell(p.z()+radius);z++)
            for(var poly:index.getOrDefault(new Cell(x,z),List.of()))if(touches(p,poly,radius))return false;
        return true;
    }
    private static boolean touches(GeoProjection.Point p,List<GeoProjection.Point> poly,double radius){
        boolean inside=false;
        for(int i=0,j=poly.size()-1;i<poly.size();j=i++){
            var a=poly.get(j);var b=poly.get(i);
            double dx=b.x()-a.x(),dz=b.z()-a.z(),len=dx*dx+dz*dz;
            double t=len==0?0:max(0,min(1,((p.x()-a.x())*dx+(p.z()-a.z())*dz)/len));
            if(hypot(p.x()-a.x()-t*dx,p.z()-a.z()-t*dz)<=radius)return true;
            if((a.z()>p.z())!=(b.z()>p.z())&&p.x()<(b.x()-a.x())*(p.z()-a.z())/(b.z()-a.z())+a.x())inside=!inside;
        }
        return inside;
    }
    boolean vehicleClear(GeoProjection.Point p,double yaw,double halfLength,double halfWidth){
        // Overlapping circles cover the full body from bumper to bumper.
        double reach=max(0,halfLength-halfWidth);
        int steps=max(1,(int)ceil(reach/halfWidth));
        double spacing=reach/steps;
        double radius=hypot(halfWidth,spacing/2)+0.03;
        for(int i=-steps;i<=steps;i++){
            var at=new GeoProjection.Point(p.x()-sin(yaw)*i*spacing,p.z()-cos(yaw)*i*spacing);
            if(!clear(at,radius))return false;
        }
        return true;
    }
    GeoProjection.Point spawn(GeoProjection.Point preferred,double yaw,double length,double width){
        if(vehicleClear(preferred,yaw,length,width))return preferred;
        for(int r=1;r<=12;r++)for(int i=0;i<24;i++){
            double a=i*PI/12;
            var at=new GeoProjection.Point(preferred.x()+r*cos(a),preferred.z()+r*sin(a));
            if(vehicleClear(at,yaw,length,width))return at;
        }
        return null;
    }
}
