package com.holovin.npclife;

import java.util.*;

/** Private garage staging on a conservative free plot. The server owns the
 * door state and the exact saved car pose; the client only projects geometry. */
final class GeoGarage {
    private GeoGarage(){}
    record Site(double x,double z,boolean open,boolean parked,boolean tools,boolean jack){}
    static String doorKey(TownLife.Town t){return "home-garage:"+HomeGarageLife.property(t)+":door";}
    static boolean open(TownLife.Town t){return t.industryStocks.getOrDefault(doorKey(t),0)>0;}
    static GeoProjection.Point entrance(GeoProjection.Point center){return new GeoProjection.Point(center.x(),center.z()+5);}
    static boolean parked(TownLife.Town t,GeoProjection.Point center){
        var pose=VehicleParkingLife.view(t);
        return center!=null&&pose!=null&&t.player.carPlace==HomeGarageLife.district(t)
            &&fitsInside(center,new GeoProjection.Point(pose.x(),pose.z()),pose.heading());
    }
    static boolean fitsInside(GeoProjection.Point center,GeoProjection.Point at,double yaw){
        double w=.96*Math.abs(Math.cos(yaw))+2.04*Math.abs(Math.sin(yaw));
        double l=2.04*Math.abs(Math.cos(yaw))+.96*Math.abs(Math.sin(yaw));
        return Math.abs(at.x()-center.x())+w<=1.7&&Math.abs(at.z()-center.z())+l<=2.65;
    }
    private static GeoDrive.Obstacle obstacle(GeoProjection.Point center,double x,double z,double width,double length){
        return new GeoDrive.Obstacle(new GeoProjection.Point(center.x()+x,center.z()+z),0,length/2,width/2);
    }
    static List<GeoDrive.Obstacle> obstacles(GeoProjection.Point center,boolean open,boolean jack){
        if(center==null)return List.of();
        var result=new ArrayList<GeoDrive.Obstacle>();
        result.add(obstacle(center,0,-3.45,4.6,.22));
        for(double x:new double[]{-2.2,2.2})result.add(obstacle(center,x,0,.22,7));
        for(double x:new double[]{-1.97,1.97})result.add(obstacle(center,x,3.43,.48,.2));
        result.add(obstacle(center,-1.45,-2.75,1.25,.82));
        result.add(obstacle(center,1.55,-2.78,.9,.68));
        if(jack)result.add(obstacle(center,1.64,2.3,.38,.65));
        if(!open)result.add(gate(center));
        return List.copyOf(result);
    }
    static GeoDrive.Obstacle gate(GeoProjection.Point center){return obstacle(center,0,3.43,3.45,.13);}
    static boolean gateBlocked(TownLife.Town t,GeoProjection.Point center){
        var pose=VehicleParkingLife.view(t);
        return pose!=null&&GeoDrive.overlaps(new GeoProjection.Point(pose.x(),pose.z()),pose.heading(),2.04,.96,gate(center));
    }
    record ResidentSite(String id,double x,double z,boolean parked){}
    static List<ResidentSite> residentSites(TownLife.Town t,GeoProjection map,GeoProjection.Point at){
        var result=new ArrayList<ResidentSite>();
        for(var l:HomeMarketLife.LISTINGS){
            if(l.id().equals(HomeGarageLife.property(t))||t.industryStocks.getOrDefault(NpcHomeParkingLife.garageKey(l),0)<=0)continue;
            var center=map.garagePlot(l.id(),l.district());
            if(center==null||center.distance(at)>80)continue;
            var owner=DemographyLife.byIndex(t,HomeMarketLife.owner(t,l));
            boolean parked=owner!=null&&NpcHomeParkingLife.garage(t,owner)==l&&NpcHomeParkingLife.atHomeParking(t,owner);
            result.add(new ResidentSite(l.id(),center.x(),center.z(),parked));
        }
        return List.copyOf(result);
    }
    static List<GeoDrive.Obstacle> obstacles(TownLife.Town t,GeoProjection map,GeoProjection.Point at){
        var result=new ArrayList<GeoDrive.Obstacle>();
        var center=center(t,map);
        if(center!=null&&at.distance(center)<=30)result.addAll(obstacles(center,open(t),HomeGarageLife.tool(t,"jack")));
        for(var site:residentSites(t,map,at)){
            var point=new GeoProjection.Point(site.x(),site.z());
            if(at.distance(point)<=30)result.addAll(obstacles(point,false,false));
        }
        return List.copyOf(result);
    }
    static GeoProjection.Point center(TownLife.Town t,GeoProjection map){
        if(!HomeGarageLife.installed(t))return null;
        return map.garagePlot(HomeGarageLife.property(t),HomeGarageLife.district(t));
    }
    static Site site(TownLife.Town t,GeoProjection map,GeoProjection.Point viewer){
        var center=center(t,map);
        if(center==null||center.distance(viewer)>80)return null;
        return new Site(center.x(),center.z(),open(t),parked(t,center),HomeGarageLife.tool(t,"tools"),HomeGarageLife.tool(t,"jack"));
    }
    static boolean nearby(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        var center=center(t,map);
        return center!=null&&PlayerAutoPartsLife.adult(t)&&!FireRecoveryLife.closed(t,HomeGarageLife.district(t))
            &&!IntercomLife.insideVisit(t,s.day,s.minute)&&viewer.distance(entrance(center))<=5;
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        if(!nearby(t,s,map,viewer))return List.of();
        var center=center(t,map);
        var result=new ArrayList<GeoProjection.Choice>();
        if(!open(t)||!gateBlocked(t,center))result.add(new GeoProjection.Choice("local-garage-door",open(t)?"Close garage / Chiudi garage":"Open garage / Apri garage"));
        if(open(t)&&!TowServiceLife.pending(t,"car")&&t.player.carPlace==HomeGarageLife.district(t)){
            if(parked(t,center))result.add(new GeoProjection.Choice("local-garage-retrieve","Move car to driveway / Porta auto fuori"));
            else if(map.carNear(t,viewer)){
                var pose=VehicleParkingLife.view(t);
                var actual=pose==null?new GeoProjection.Point(map.point(t.player.carPlace).x()+2.5,map.point(t.player.carPlace).z()):new GeoProjection.Point(pose.x(),pose.z());
                if(actual.distance(entrance(center))<=7)result.add(new GeoProjection.Choice("local-garage-park","Park car in garage / Parcheggia in garage"));
            }
        }
        return List.copyOf(result);
    }
    static String action(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer,String id){
        if(choices(t,s,map,viewer).stream().noneMatch(a->a.id().equals(id)))throw new IllegalArgumentException("Garage action unavailable here.");
        var center=center(t,map);
        if(id.equals("local-garage-door")){
            t.industryStocks.put(doorKey(t),open(t)?0:1);
            return open(t)?"Garage opened / Garage aperto.":"Garage closed / Garage chiuso.";
        }
        var at=id.equals("local-garage-park")?center:entrance(center);
        if(id.equals("local-garage-park")&&!fitsInside(center,at,0))throw new IllegalArgumentException("Car does not fit.");
        VehicleParkingLife.save(t,at.x(),at.z(),0);
        return id.equals("local-garage-park")?"Car stored / Auto in garage.":"Car on driveway / Auto fuori.";
    }
}
