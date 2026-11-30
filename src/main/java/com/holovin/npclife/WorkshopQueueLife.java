package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.WORKSHOP;

/** Shared two-bay repair scheduler. Queue timestamps and progress are durable;
 * assignment is deterministic and rebuilt from actual mechanics each minute. */
final class WorkshopQueueLife {
    private WorkshopQueueLife(){}
    static final int BAYS=2,PRICE=15,MINUTES=30;
    record Job(String id,int since,RestaurantSupplyLife.Source truck,TownLife.Citizen owner){}
    static boolean present(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return c.alive&&c.employed&&"Mechanic".equals(c.occupation)&&c.workplace==WORKSHOP&&c.place==WORKSHOP
            &&c.travelRemaining==0&&"WORKING".equals(c.activity)&&!EmploymentLife.sick(c,s.day)
            &&!NpcJusticeLife.confined(t,c,s)&&!RebirthLife.linkedAdult(t,c);
    }
    static boolean eligible(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return NpcTransportLife.enabled(t)&&NpcTransportLife.owns(t,c)&&!VehicleTheftLife.missing(t,c)
            &&!RebirthLife.linkedAdult(t,c)&&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)
            &&!PedestrianImpactLife.fallen(t,s,c)&&!PedestrianEmergencyLife.waiting(t,c)
            &&c.money>=AutoPartsLife.planned(t,c).price()+30
            &&(AutoPartsLife.planned(t,c)!=AutoPartsLife.SERVICE||NpcTransportLife.get(t,c,"condition")<45);
    }
    static boolean onsite(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return eligible(t,s,c)&&c.place==WORKSHOP&&c.travelRemaining==0&&NpcTransportLife.parked(t,c)==WORKSHOP;
    }
    static boolean request(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!onsite(t,s,c)||s.minute<480||s.minute>=1080||FireRecoveryLife.closed(t,WORKSHOP))return false;
        if(NpcTransportLife.get(t,c,"repair-since")==0){
            AutoPartsLife.quote(t,c);
            NpcTransportLife.set(t,c,"repair-since",RestaurantSupplyLife.now(s));
            NpcTransportLife.set(t,c,"repair-minutes",0);
        }
        return true;
    }
    static boolean waiting(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return onsite(t,s,c)&&s.minute>=480&&s.minute<1080&&!FireRecoveryLife.closed(t,WORKSHOP)
            &&NpcTransportLife.get(t,c,"repair-since")>0;
    }
    static TownLife.Place destination(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!eligible(t,s,c)||c.travelRemaining!=0||NpcTransportLife.parked(t,c)!=c.place
            ||s.minute<480||s.minute>=1020||FireRecoveryLife.closed(t,WORKSHOP))return null;
        if(c.place==WORKSHOP)return WORKSHOP;
        int units=Math.max(1,(CityExpansionLife.distance(c.place,WORKSHOP)+3)/4);
        return NpcTransportLife.get(t,c,"fuel")>=units&&NpcTransportLife.get(t,c,"condition")>=units*3?WORKSHOP:null;
    }
    static void advanceCar(TownLife.Town t,WorldState s,TownLife.Citizen c){
        var part=AutoPartsLife.quoted(t,c);
        if(!onsite(t,s,c)||!AutoPartsLife.available(t,part))return;
        int now=RestaurantSupplyLife.now(s);
        if(NpcTransportLife.get(t,c,"repair-last")>=now)return;
        NpcTransportLife.set(t,c,"repair-last",now);
        int minutes=NpcTransportLife.get(t,c,"repair-minutes")+1;
        if(minutes<part.minutes()){NpcTransportLife.set(t,c,"repair-minutes",minutes);return;}
        if(part==AutoPartsLife.SERVICE)t.technicalMaterials.merge("spare-parts",-1,Math::addExact);
        else if(!AutoPartsLife.replace(t,c,part))return;
        c.money-=part.price();t.employerFunds.merge("technician",part.price(),Math::addExact);
        WorkshopBusinessLife.receipt(t,s,part.price());
        WorkshopBusinessLife.partUsed(t,s);
        WorkshopBusinessLife.completed(t,s);
        NpcTransportLife.set(t,c,"condition",Math.min(100,NpcTransportLife.get(t,c,"condition")+(part==AutoPartsLife.SERVICE?30:10)));
        if(part==AutoPartsLife.SERVICE)VehicleDamageLife.serviceMechanical(t,VehicleDamageLife.resident(c.generationIndex),30);
        NpcTransportLife.set(t,c,"repair-since",0);NpcTransportLife.set(t,c,"repair-minutes",0);NpcTransportLife.set(t,c,"repair-part",0);
    }
    record Assignment(int bay,Job job,TownLife.Citizen mechanic){}
    static List<Assignment> assignments(TownLife.Town t,WorldState s){
        boolean open=s.minute>=480&&s.minute<1080&&!FireRecoveryLife.closed(t,WORKSHOP);
        var jobs=new ArrayList<Job>();
        int now=RestaurantSupplyLife.now(s);
        for(var source:RestaurantSupplyLife.SOURCES){
            if(RestaurantFleetLife.busy(t,source)&&RestaurantFleetLife.get(t,source,"service-return")==0
                &&RestaurantFleetLife.get(t,source,"workshop-arrival")<=now)
                jobs.add(new Job("truck:"+source.id(),RestaurantFleetLife.get(t,source,"workshop-arrival"),source,null));
        }
        var mechanics=new ArrayList<TownLife.Citizen>();
        if(open)for(var c:t.people.values()){
            if(present(t,s,c))mechanics.add(c);
            int since=NpcTransportLife.get(t,c,"repair-since");
            if(since<=0)continue;
            if(onsite(t,s,c)&&AutoPartsLife.available(t,AutoPartsLife.quoted(t,c)))
                jobs.add(new Job("car:"+c.id,since,null,c));
        }
        jobs.sort(Comparator.comparingInt(Job::since).thenComparing(Job::id));
        mechanics.sort(Comparator.comparing(c->c.id));
        var result=new ArrayList<Assignment>();
        int slots=Math.min(BAYS,Math.min(mechanics.size(),jobs.size()));
        for(int i=0;i<slots;i++)result.add(new Assignment(i,jobs.get(i),mechanics.get(i)));
        return List.copyOf(result);
    }
    record Bay(int index,String vehicleId,String kind,String plate,int condition,int minutes,String mechanicId,String mechanicName,VehicleDamageLife.View damage,String operation,int duration,int price){}
    static List<Bay> bays(TownLife.Town t,WorldState s){
        return assignments(t,s).stream().map(a->{
            var j=a.job();
            if(j.truck()!=null){
                var source=j.truck();
                return new Bay(a.bay(),j.id(),"TRUCK",source==RestaurantSupplyLife.FARM_SOURCE?"LA FOOD1":"LA FOOD2",
                    RestaurantFleetLife.condition(t,source),RestaurantFleetLife.get(t,source,"work-minutes"),a.mechanic().id,a.mechanic().name,null,"service",RestaurantFleetLife.REPAIR,LogisticsLife.SERVICE);
            }
            var owner=j.owner();
            return new Bay(a.bay(),j.id(),"CAR",VehicleRegistrationLife.resident(owner.generationIndex),
                NpcTransportLife.get(t,owner,"condition"),NpcTransportLife.get(t,owner,"repair-minutes"),a.mechanic().id,a.mechanic().name,VehicleDamageLife.view(t,VehicleDamageLife.resident(owner.generationIndex)),AutoPartsLife.quoted(t,owner).id(),AutoPartsLife.quoted(t,owner).minutes(),AutoPartsLife.quoted(t,owner).price());
        }).toList();
    }
    static void tick(TownLife.Town t,WorldState s){
        if(s.minute>=480&&s.minute<1080&&!FireRecoveryLife.closed(t,WORKSHOP))
            for(var c:t.people.values())if(NpcTransportLife.get(t,c,"repair-since")>0&&!onsite(t,s,c)){
                NpcTransportLife.set(t,c,"repair-since",0);NpcTransportLife.set(t,c,"repair-minutes",0);NpcTransportLife.set(t,c,"repair-part",0);
            }
        var selected=new HashSet<RestaurantSupplyLife.Source>();
        for(var a:assignments(t,s)){
            var job=a.job();
            if(job.truck()!=null)selected.add(job.truck());
            else advanceCar(t,s,job.owner());
        }
        for(var source:RestaurantSupplyLife.SOURCES)RestaurantFleetLife.advance(t,s,source,selected.contains(source));
    }
}
