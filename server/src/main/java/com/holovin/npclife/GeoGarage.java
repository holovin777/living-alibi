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
            &&Math.hypot(pose.x()-center.x(),pose.z()-center.z())<.2;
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
        result.add(new GeoProjection.Choice("local-garage-door",open(t)?"Close garage / Chiudi garage":"Open garage / Apri garage"));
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
        VehicleParkingLife.save(t,at.x(),at.z(),0);
        return id.equals("local-garage-park")?"Car stored / Auto in garage.":"Car on driveway / Auto fuori.";
    }
}
