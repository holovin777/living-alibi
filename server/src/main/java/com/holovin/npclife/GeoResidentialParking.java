package com.holovin.npclife;

import java.util.*;

/** Street entrance to a finite abstract underground parking level. */
final class GeoResidentialParking {
    private GeoResidentialParking(){}
    record Site(String id,double x,double z,int capacity,int occupied,int mySlot,int daysLeft,boolean stored){}
    static GeoProjection.Point center(GeoProjection map,TownLife.Place p){return map.garagePlot("parking-"+p.name(),p);}
    static List<Site> sites(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        if(!StaffingLife.enabled(t))return List.of();
        var result=new ArrayList<Site>();
        for(var p:ResidentialParkingLife.DISTRICTS){
            var at=center(map,p);if(at==null||at.distance(viewer)>100)continue;
            int occupied=0;for(int i=0;i<ResidentialParkingLife.CAPACITY;i++)if(ResidentialParkingLife.get(t,p,i,"holder")!=0)occupied++;
            int slot=ResidentialParkingLife.slot(t,p,ResidentialParkingLife.player(t));
            result.add(new Site(p.name(),at.x(),at.z(),ResidentialParkingLife.CAPACITY,occupied,slot+1,
                slot<0?0:Math.max(0,ResidentialParkingLife.get(t,p,slot,"until")-s.day),
                slot>=0&&ResidentialParkingLife.get(t,p,slot,"stored")>0));
        }
        return List.copyOf(result);
    }
    static TownLife.Place nearby(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        if(!StaffingLife.enabled(t)||!PlayerAutoPartsLife.adult(t)||IntercomLife.insideVisit(t,s.day,s.minute))return null;
        for(var p:ResidentialParkingLife.DISTRICTS){
            var at=center(map,p);
            if(at!=null&&GeoGarage.entrance(at).distance(viewer)<=5&&!FireRecoveryLife.closed(t,p))return p;
        }
        return null;
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        var p=nearby(t,s,map,viewer);if(p==null)return List.of();
        var result=new ArrayList<GeoProjection.Choice>();
        int holder=ResidentialParkingLife.player(t),slot=ResidentialParkingLife.slot(t,p,holder);
        if(ResidentialParkingLife.canRent(t,p,holder,s.day)&&PlayerAutoPartsLife.cash(t)>=ResidentialParkingLife.RENT)
            result.add(new GeoProjection.Choice("local-parking-rent","Rent / Affitta posto B1 · €14 / 7 giorni"));
        var entry=GeoGarage.entrance(center(map,p));
        if(slot>=0&&ResidentialParkingLife.get(t,p,slot,"stored")>0&&t.player.carPlace==p){
            if(map.freeSpace.vehicleClear(entry,0,2,.92)&&map.parkedResidents(t,entry).stream().noneMatch(v->entry.distance(new GeoProjection.Point(v.x(),v.z()))<4.5))
                result.add(new GeoProjection.Choice("local-parking-retrieve","Retrieve car / Ritira auto"));
        }else if(ResidentialParkingLife.active(t,p,holder,s.day)&&!ResidentialParkingLife.stored(t)
            &&t.player.carPlace==p&&!TowServiceLife.pending(t,"car")&&map.carNear(t,viewer)){
            var pose=VehicleParkingLife.view(t);
            if(pose!=null&&entry.distance(new GeoProjection.Point(pose.x(),pose.z()))<=7)
                result.add(new GeoProjection.Choice("local-parking-store","Park on B1 / Parcheggia al piano -1"));
        }
        return List.copyOf(result);
    }
    static String action(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer,String id){
        if(choices(t,s,map,viewer).stream().noneMatch(a->a.id().equals(id)))throw new IllegalArgumentException("Parking action unavailable.");
        var p=nearby(t,s,map,viewer);
        if(id.equals("local-parking-rent")){if(!ResidentialParkingLife.rentPlayer(t,p,s))throw new IllegalArgumentException("Cannot rent.");return "Parking prepaid / Posto pagato per 7 giorni.";}
        int slot=ResidentialParkingLife.slot(t,p,ResidentialParkingLife.player(t));
        var entry=GeoGarage.entrance(center(map,p));
        boolean store=id.equals("local-parking-store");
        ResidentialParkingLife.set(t,p,slot,"stored",store?1:0);
        VehicleParkingLife.save(t,entry.x(),entry.z(),0);
        if(!store&&!ResidentialParkingLife.active(t,p,ResidentialParkingLife.player(t),s.day))ResidentialParkingLife.release(t,p,slot);
        return store?"Vehicle stored on B1 / Auto custodita al piano -1.":"Vehicle retrieved / Auto ritirata.";
    }
}
