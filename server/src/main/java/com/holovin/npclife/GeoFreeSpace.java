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
    private static GeoProjection.Point local(GeoProjection.Point p,GeoProjection.Point center,double yaw){
        double x=p.x()-center.x(),z=p.z()-center.z();
        return new GeoProjection.Point(cos(yaw)*x-sin(yaw)*z,sin(yaw)*x+cos(yaw)*z);
    }
    private static boolean crossesBox(GeoProjection.Point a,GeoProjection.Point b,double w,double l){
        double lo=0,hi=1;
        double[] start={a.x(),a.z()},delta={b.x()-a.x(),b.z()-a.z()},extent={w,l};
        for(int i=0;i<2;i++){
            if(abs(delta[i])<1e-9){if(abs(start[i])>extent[i])return false;continue;}
            double x=(-extent[i]-start[i])/delta[i],y=(extent[i]-start[i])/delta[i];
            lo=max(lo,min(x,y));hi=min(hi,max(x,y));
            if(lo>hi)return false;
        }
        return true;
    }
    boolean vehicleClear(GeoProjection.Point p,double yaw,double halfLength,double halfWidth){
        // Oriented rectangle with a small margin, rather than oversized circles.
        double w=halfWidth+.04,l=halfLength+.04;
        double rx=abs(cos(yaw))*w+abs(sin(yaw))*l,rz=abs(sin(yaw))*w+abs(cos(yaw))*l;
        if(p.x()-rx<minX||p.x()+rx>maxX||p.z()-rz<minZ||p.z()+rz>maxZ)return false;
        var seen=Collections.newSetFromMap(new IdentityHashMap<List<GeoProjection.Point>,Boolean>());
        for(int x=cell(p.x()-rx);x<=cell(p.x()+rx);x++)for(int z=cell(p.z()-rz);z<=cell(p.z()+rz);z++){
            for(var poly:index.getOrDefault(new Cell(x,z),List.of())){
                if(!seen.add(poly))continue;
                if(touches(p,poly,0))return false;
                for(int i=0,j=poly.size()-1;i<poly.size();j=i++)
                    if(crossesBox(local(poly.get(j),p,yaw),local(poly.get(i),p,yaw),w,l))return false;
            }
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
