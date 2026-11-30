package com.holovin.npclife;

import java.util.*;

/** Street entrance and physical B1 layout; leases remain server-authoritative. */
final class GeoResidentialParking {
    private GeoResidentialParking(){}
    record Site(String id,double x,double z,int capacity,int occupied,int mySlot,int daysLeft,boolean stored,boolean physical,boolean gatePermit,List<Integer> npcSlots,List<Integer> parkedNpcSlots){}
    static GeoProjection.Point center(GeoProjection map,TownLife.Place p){return map.garagePlot("parking-"+p.name(),p);}
    static List<Site> sites(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point viewer){
        if(!StaffingLife.enabled(t))return List.of();
        var result=new ArrayList<Site>();
        for(var p:ResidentialParkingLife.DISTRICTS){
            var at=center(map,p);if(at==null)continue;
            boolean physical=map.physicalParking(p);
            if(!physical&&at.distance(viewer)>100)continue;
            int occupied=0;for(int i=0;i<ResidentialParkingLife.CAPACITY;i++)if(ResidentialParkingLife.get(t,p,i,"holder")!=0)occupied++;
            int slot=ResidentialParkingLife.slot(t,p,ResidentialParkingLife.player(t));
            var npcSlots=new ArrayList<Integer>();
            for(int i=0;i<ResidentialParkingLife.CAPACITY;i++)if(ResidentialParkingLife.get(t,p,i,"holder")>0)npcSlots.add(i+1);
            result.add(new Site(p.name(),at.x(),at.z(),ResidentialParkingLife.CAPACITY,occupied,slot+1,
                slot<0?0:Math.max(0,ResidentialParkingLife.get(t,p,slot,"until")-s.day),
                slot>=0&&ResidentialParkingLife.get(t,p,slot,"stored")==1,physical,
                ResidentialParkingLife.active(t,p,ResidentialParkingLife.player(t),s.day)&&!FireRecoveryLife.closed(t,p),List.copyOf(npcSlots),parkedNpcSlots(t,p)));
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
        if(slot>=0&&ResidentialParkingLife.get(t,p,slot,"stored")==1&&t.player.carPlace==p){
            if(map.freeSpace.vehicleClear(entry,0,2,.92)&&map.parkedResidents(t,entry).stream().noneMatch(v->entry.distance(new GeoProjection.Point(v.x(),v.z()))<4.5))
                result.add(new GeoProjection.Choice("local-parking-retrieve","Retrieve car / Ritira auto"));
        }else if(!map.physicalParking(p)&&ResidentialParkingLife.active(t,p,holder,s.day)&&!ResidentialParkingLife.stored(t)
            &&t.player.carPlace==p&&!TowServiceLife.pending(t,"car")&&map.carNear(t,viewer)){
            var pose=VehicleParkingLife.view(t);
            if(pose!=null&&entry.distance(new GeoProjection.Point(pose.x(),pose.z()))<=7)
                result.add(new GeoProjection.Choice("local-parking-store","Park on B1 / Parcheggia al piano -1"));
        }
        return List.copyOf(result);
    }
    static List<Integer> parkedNpcSlots(TownLife.Town t,TownLife.Place p){
        var result=new ArrayList<Integer>();
        for(int i=0;i<ResidentialParkingLife.CAPACITY;i++){
            int h=ResidentialParkingLife.get(t,p,i,"holder");
            if(h<=0)continue;
            var c=DemographyLife.byIndex(t,h);
            if(c!=null&&c.alive&&ResidentialParkingLife.npcStored(t,c))result.add(i+1);
        }
        return List.copyOf(result);
    }
    static TownLife.Place physicalDistrict(GeoProjection map,GeoProjection.Point at){
        for(var p:ResidentialParkingLife.DISTRICTS){
            var c=center(map,p);if(c==null||!map.physicalParking(p))continue;
            double x=Math.abs(at.x()-c.x()),z=at.z()-c.z();
            if(z>=-29&&z<=5&&x<(z<-11?9:5.5))return p;
        }
        return null;
    }
    private static GeoDrive.Obstacle obstacle(GeoProjection.Point c,double x,double z,double width,double length){
        return new GeoDrive.Obstacle(new GeoProjection.Point(c.x()+x,c.z()+z),0,length/2,width/2);
    }
    static List<GeoDrive.Obstacle> obstacles(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point at){
        if(!StaffingLife.enabled(t))return List.of();
        var result=new ArrayList<GeoDrive.Obstacle>();
        for(var p:ResidentialParkingLife.DISTRICTS){
            var c=center(map,p);if(c==null||!map.physicalParking(p)||c.distance(at)>65)continue;
            // Allow departure even after a lease expires. The gate cannot confiscate a car.
            boolean inside=physicalDistrict(map,at)==p&&at.z()<c.z()+3;
            boolean permitted=ResidentialParkingLife.active(t,p,ResidentialParkingLife.player(t),s.day)&&!FireRecoveryLife.closed(t,p);
            result.addAll(layoutObstacles(c,inside||permitted,parkedNpcSlots(t,p)));
        }
        return List.copyOf(result);
    }
    static List<GeoDrive.Obstacle> layoutObstacles(GeoProjection.Point c,boolean gateOpen,List<Integer> occupiedSlots){
        var result=new ArrayList<GeoDrive.Obstacle>();
        for(double x:new double[]{-5.5,5.5})result.add(obstacle(c,x,-3,.25,16));
        // Pedestrian paths are separated from the driving lane.
        for(double x:new double[]{-3.65,3.65})result.add(obstacle(c,x,-3,.15,16));
        // Seal the ends of the pedestrian lanes to cars, not walkers.
        for(double x:new double[]{-4.58,4.58})result.add(obstacle(c,x,5,1.7,.15));
        for(double x:new double[]{-9,9})result.add(obstacle(c,x,-20,.25,18));
        result.add(obstacle(c,0,-29,18,.25));
        for(double x:new double[]{-7.25,7.25})result.add(obstacle(c,x,-11,3.5,.25));
        for(double x:new double[]{-3.45,3.45})for(double z:new double[]{-13,-26.5})result.add(obstacle(c,x,z,.52,.52));
        for(double x:new double[]{-8.15,8.15})for(int row=0;row<3;row++)result.add(obstacle(c,x,-16-row*3.2,.15,1.8));
        for(int i:occupiedSlots){
            int row=(i-1)%3;
            double x=i<=3?-6.0:6.0;
            result.add(obstacle(c,x,-16-row*3.2,4.0,1.84));
        }
        if(!gateOpen)result.add(obstacle(c,0,3,7.1,.14));
        return List.copyOf(result);
    }
    /** Keep a physical reservation while the owned car is on B1. The exact
     * geographic pose stays in VehicleParkingLife, unlike legacy stored cars. */
    static void markPhysical(TownLife.Town t,WorldState s,GeoProjection map,GeoProjection.Point at){
        var district=physicalDistrict(map,at);
        for(var p:ResidentialParkingLife.DISTRICTS){
            int slot=ResidentialParkingLife.slot(t,p,ResidentialParkingLife.player(t));
            if(slot<0||ResidentialParkingLife.get(t,p,slot,"stored")==1)continue;
            if(district==p){
                ResidentialParkingLife.set(t,p,slot,"stored",2);
            }else if(ResidentialParkingLife.get(t,p,slot,"stored")==2){
                ResidentialParkingLife.set(t,p,slot,"stored",0);
                if(!ResidentialParkingLife.active(t,p,ResidentialParkingLife.player(t),s.day))ResidentialParkingLife.release(t,p,slot);
            }
        }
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
