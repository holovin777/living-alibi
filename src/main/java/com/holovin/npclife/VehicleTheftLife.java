package com.holovin.npclife;

import java.util.List;

/** Fictional civilian-car custody, separate from the player's legal property. */
final class VehicleTheftLife {
    private VehicleTheftLife(){}
    private static String key(TownLife.Town t,String field){return "combat:"+t.player.incarnation+":vehicle-theft:"+field;}
    static int get(TownLife.Town t,String field){return t.industryStocks.getOrDefault(key(t,field),0);}
    static void set(TownLife.Town t,String field,int value){t.industryStocks.put(key(t,field),Math.max(0,value));}
    static boolean active(TownLife.Town t){return get(t,"active")==1;}
    static boolean bus(TownLife.Town t){return active(t)&&get(t,"bus")==1;}
    static boolean truck(TownLife.Town t){return active(t)&&get(t,"truck")==1;}
    static int capacity(String kind){return switch(kind){case "truck" -> 16;case "scooter" -> 6;case "motorcycle" -> 9;default -> 12;};}
    static String lightKind(TownLife.Town t){return !active(t)?"":switch(get(t,"light-kind")){case 1 -> "scooter";case 2 -> "motorcycle";default -> "";};}
    static boolean reserveInCustody(TownLife.Town t,String kind){return switch(kind){case "bus" -> bus(t);case "truck" -> truck(t);default -> kind.equals(lightKind(t));};}
    static TownLife.Place reserveLightDistrict(TownLife.Town t,String kind){
        LightMotorLife.validate(kind);
        int n=t.industryStocks.getOrDefault("reserve:"+kind+":pose-district",0);
        return n>0&&n<=TownLife.Place.values().length?TownLife.Place.values()[n-1]:kind.equals("scooter")?TownLife.Place.MARKET:TownLife.Place.PARK;
    }
    static VehicleParkingLife.Pose reserveLightPose(TownLife.Town t,String kind){
        return LightMotorLife.pose(t,"reserve:"+kind+":pose-",reserveLightDistrict(t,kind));
    }
    static void parkReserveLight(TownLife.Town t,String kind,TownLife.Place district,double x,double z,double heading){
        LightMotorLife.validate(kind);
        LightMotorLife.writePose(t,"reserve:"+kind+":pose-",district,x,z,heading);
    }
    static int reserveFuel(TownLife.Town t,String kind){return t.industryStocks.getOrDefault("reserve:"+kind+":fuel",capacity(kind));}
    static int reserveCondition(TownLife.Town t,String kind){return t.industryStocks.getOrDefault("reserve:"+kind+":condition",90);}
    static boolean owner(TownLife.Citizen c){
        return c.alive&&c.age>=18&&c.generationIndex>0&&c.generationIndex%3==0&&!PoliceLife.staff(c);
    }
    static boolean missing(TownLife.Town t,TownLife.Citizen c){
        return (active(t)&&get(t,"owner")==c.generationIndex)||NpcVehicleCrimeLife.missing(t,c);
    }
    static void take(TownLife.Town t,WorldState s,List<TownLife.Event> events,List<TownLife.Observation> observations){
        take(t,s,null,events,observations);
    }
    static void take(TownLife.Town t,WorldState s,TownLife.Citizen owner,List<TownLife.Event> events,List<TownLife.Observation> observations){take(t,s,owner,events,observations,null);}
    static void take(TownLife.Town t,WorldState s,TownLife.Citizen owner,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        TransportLife.ready(t.player);JusticeLife.requireFree(t);
        if(active(t)||(RebirthLife.active(t)&&!RebirthLife.linkedAdult(t,RebirthLife.child(t))))throw new IllegalArgumentException("A stolen vehicle is already in your custody.");
        if(owner!=null&&(owner==RebirthLife.child(t)||missing(t,owner)||!(NpcTransportLife.enabled(t)?NpcTransportLife.owns(t,owner):owner(owner))||(NpcTransportLife.enabled(t)?NpcTransportLife.mode(t,owner)==NpcTransportLife.CAR||NpcTransportLife.parked(t,owner)!=t.player.place:owner.travelRemaining>0||owner.place!=t.player.place)))
            throw new IllegalArgumentException("That resident vehicle is not parked here.");
        set(t,"light-kind",0);set(t,"bus",0);set(t,"truck",0);set(t,"active",1);set(t,"fuel",owner!=null&&NpcTransportLife.enabled(t)&&NpcTransportLife.get(t,owner,"initialized")==1?NpcTransportLife.get(t,owner,"fuel"):6);
        set(t,"condition",owner!=null&&NpcTransportLife.enabled(t)&&NpcTransportLife.get(t,owner,"initialized")==1?NpcTransportLife.get(t,owner,"condition"):75);
        set(t,"owner",owner==null?0:owner.generationIndex);
        set(t,"stolen-remainder",owner==null?0:NpcTransportLife.get(t,owner,"drive-remainder"));
        set(t,"origin",t.player.place.ordinal()+1);
        incident(t,s,t.player.place,"A civilian vehicle was taken.",events,observations,sceneWitnesses);
        if(owner!=null)events.add(new TownLife.Event(s.day,s.minute,owner.id,owner.place,owner.currentSpace(),"The resident vehicle is missing."));
    }
    /** A fictional occupied resident car, not a parked reserve vehicle. */
    static void takeOccupied(TownLife.Town t,WorldState s,TownLife.Citizen driver,TownLife.Place scene,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        TransportLife.ready(t.player);JusticeLife.requireFree(t);
        if(active(t)||driver==null||driver==RebirthLife.child(t)||!driver.alive||driver.age<18||
            !NpcTransportLife.enabled(t)||!NpcTransportLife.owns(t,driver)||missing(t,driver)||
            NpcTransportLife.mode(t,driver)!=NpcTransportLife.CAR)
            throw new IllegalArgumentException("Occupied resident car unavailable.");
        int fuel=NpcTransportLife.get(t,driver,"fuel"),condition=NpcTransportLife.get(t,driver,"condition");
        if(fuel<1||condition<3)throw new IllegalArgumentException("Vehicle needs fuel or service.");
        set(t,"light-kind",0);set(t,"bus",0);set(t,"truck",0);set(t,"active",1);
        set(t,"fuel",fuel);set(t,"condition",condition);set(t,"owner",driver.generationIndex);set(t,"stolen-remainder",NpcTransportLife.get(t,driver,"drive-remainder"));set(t,"origin",scene.ordinal()+1);
        driver.place=scene;driver.destination=scene;driver.travelRemaining=0;driver.activity="OUTSIDE_HOME";
        NpcTransportLife.set(t,driver,"mode",NpcTransportLife.WALK);
        NpcTransportLife.set(t,driver,"parked",scene.ordinal()+1);
        var witnesses=new java.util.TreeSet<String>(sceneWitnesses);
        witnesses.add(driver.id);
        incident(t,s,scene,"A driver was removed from a resident vehicle.",events,observations,witnesses);
    }
    static void takeBus(TownLife.Town t,WorldState s,List<TownLife.Event> events,List<TownLife.Observation> observations){takeBus(t,s,events,observations,null);}
    static void takeBus(TownLife.Town t,WorldState s,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        TransportLife.ready(t.player);JusticeLife.requireFree(t);
        if(active(t)||(RebirthLife.active(t)&&!RebirthLife.linkedAdult(t,RebirthLife.child(t)))||t.player.place!=TownLife.Place.STAZIONE)throw new IllegalArgumentException("Municipal reserve bus unavailable.");
        if(reserveFuel(t,"bus")<1||reserveCondition(t,"bus")<3)throw new IllegalArgumentException("Reserve bus needs service.");
        set(t,"light-kind",0);set(t,"active",1);set(t,"bus",1);set(t,"truck",0);set(t,"owner",0);set(t,"fuel",reserveFuel(t,"bus"));set(t,"condition",reserveCondition(t,"bus"));
        set(t,"origin",t.player.place.ordinal()+1);
        incident(t,s,t.player.place,"A municipal reserve bus was taken.",events,observations,sceneWitnesses);
    }
    static void takeTruck(TownLife.Town t,WorldState s,List<TownLife.Event> events,List<TownLife.Observation> observations){takeTruck(t,s,events,observations,null);}
    static void takeTruck(TownLife.Town t,WorldState s,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        TransportLife.ready(t.player);JusticeLife.requireFree(t);
        if(active(t)||(RebirthLife.active(t)&&!RebirthLife.linkedAdult(t,RebirthLife.child(t)))||t.player.place!=TownLife.Place.WORKSHOP)throw new IllegalArgumentException("Reserve truck unavailable.");
        if(reserveFuel(t,"truck")<1||reserveCondition(t,"truck")<3)throw new IllegalArgumentException("Reserve truck needs service.");
        set(t,"light-kind",0);set(t,"active",1);set(t,"bus",0);set(t,"truck",1);set(t,"owner",0);
        set(t,"fuel",reserveFuel(t,"truck"));set(t,"condition",reserveCondition(t,"truck"));
        set(t,"origin",t.player.place.ordinal()+1);
        incident(t,s,t.player.place,"A freight reserve truck was taken.",events,observations,sceneWitnesses);
    }
    static void takeLight(TownLife.Town t,WorldState s,String kind,List<TownLife.Event> events,List<TownLife.Observation> observations){takeLight(t,s,kind,events,observations,null);}
    static void takeLight(TownLife.Town t,WorldState s,String kind,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        TransportLife.ready(t.player);JusticeLife.requireFree(t);
        boolean scooter=kind.equals("scooter");
        if(!scooter&&!kind.equals("motorcycle"))throw new IllegalArgumentException("Unknown reserve vehicle.");
        var depot=reserveLightDistrict(t,kind);
        if(active(t)||(RebirthLife.active(t)&&!RebirthLife.linkedAdult(t,RebirthLife.child(t)))||t.player.place!=depot||reserveFuel(t,kind)<1||reserveCondition(t,kind)<3)
            throw new IllegalArgumentException("Reserve two-wheeler unavailable.");
        set(t,"active",1);set(t,"bus",0);set(t,"truck",0);set(t,"light-kind",scooter?1:2);set(t,"owner",0);
        set(t,"fuel",reserveFuel(t,kind));set(t,"condition",reserveCondition(t,kind));set(t,"origin",depot.ordinal()+1);
        incident(t,s,depot,"A municipal "+kind+" was taken.",events,observations,sceneWitnesses);
    }
    private static void incident(TownLife.Town t,WorldState s,TownLife.Place place,String text,List<TownLife.Event> events,List<TownLife.Observation> observations,java.util.Set<String> sceneWitnesses){
        int start=observations.size();
        if(sceneWitnesses==null)TownLife.publish(t,s,"visitor:"+t.player.incarnation,place,text,events,observations);
        else{
            var event=new TownLife.Event(s.day,s.minute,"visitor:"+t.player.incarnation,place,TownLife.publicSpace(place),text);
            events.add(event);
            for(String id:sceneWitnesses){
                var witness=t.people.get(id);
                if(witness==null||!witness.alive||witness==RebirthLife.child(t)||"SLEEPING".equals(witness.activity))continue;
                observations.add(new TownLife.Observation(id,s.day,s.minute,place,event.spaceId(),text));
                KnowledgeLife.witnessed(t,event,id);
            }
        }
        boolean officer=observations.subList(start,observations.size()).stream().map(o->t.people.get(o.witnessId()))
            .anyMatch(c->c!=null&&c!=RebirthLife.child(t)&&PoliceLife.officer(c)&&PoliceLife.scheduled(c,s.day,s.minute)&&!"SLEEPING".equals(c.activity));
        JusticeLife.reportTheft(t,s,officer,events,observations);
    }
    static void abandonCar(TownLife.Town t,TownLife.Place district,double x,double z,double heading){
        int owner=get(t,"owner");
        int remainder=get(t,"stolen-remainder");
        recover(t);
        if(owner<=0)return;
        var c=DemographyLife.byIndex(t,owner);
        if(c==null)return;
        NpcTransportLife.set(t,c,"initialized",1);
        NpcTransportLife.set(t,c,"owned",1);
        NpcTransportLife.set(t,c,"drive-remainder",remainder);
        NpcTransportLife.parkExact(t,c,district,x,z,heading);
    }
    static void recover(TownLife.Town t){
        if(bus(t)||truck(t)||!lightKind(t).isEmpty()){
            String kind=bus(t)?"bus":truck(t)?"truck":lightKind(t);
            t.industryStocks.put("reserve:"+kind+":fuel",get(t,"fuel"));
            t.industryStocks.put("reserve:"+kind+":condition",get(t,"condition"));
        }
        set(t,"light-kind",0);set(t,"truck",0);set(t,"bus",0);if(active(t)&&NpcTransportLife.enabled(t))NpcTransportLife.returned(t,get(t,"owner"),get(t,"fuel"),get(t,"condition"));set(t,"active",0);set(t,"fuel",0);set(t,"condition",0);set(t,"origin",0);set(t,"owner",0);set(t,"stolen-remainder",0);set(t,"local-type",0);set(t,"local-parked",0);}
}
