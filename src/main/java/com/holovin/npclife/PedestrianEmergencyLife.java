package com.holovin.npclife;
import java.util.*;

/** One municipal emergency crew, persistent queue and a real patient identity. */
final class PedestrianEmergencyLife {
    private PedestrianEmergencyLife(){}
    static String key(TownLife.Citizen c){return "pedestrian-ems:"+c.id;}
    static final String DUE="pedestrian-ems:due", ORIGIN="pedestrian-ems:origin", START="pedestrian-ems:start";
    static int get(TownLife.Town t,String key){return t.industryStocks.getOrDefault(key,0);}
    static void request(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(c!=null&&c.alive&&c.generationIndex>0&&c.health<=80)t.industryStocks.putIfAbsent(key(c),PedestrianImpactLife.now(s)+1);
    }
    static TownLife.Citizen patient(TownLife.Town t){
        return t.people.values().stream().filter(c->get(t,key(c))<0).findFirst().orElse(null);
    }
    static TownLife.Place pickup(TownLife.Town t){
        int n=get(t,ORIGIN);
        return n>0&&n<=TownLife.Place.values().length?TownLife.Place.values()[n-1]:null;
    }
    static boolean transporting(TownLife.Town t){return get(t,START)<0;}
    static void reset(TownLife.Town t,TownLife.Citizen c){
        if(c!=null)t.industryStocks.remove(key(c));
        for(String key:List.of(DUE,ORIGIN,START))t.industryStocks.remove(key);
    }
    static void tick(TownLife.Town t,WorldState s){
        int now=PedestrianImpactLife.now(s);
        var c=patient(t);
        if(c!=null){
            if(!c.alive){t.employerFunds.merge("city-maintenance",AmbulanceLife.CARE_COST,Math::addExact);reset(t,c);return;}
            if(now<get(t,DUE))return;
            if(!transporting(t)){
                c.activity="OUTSIDE_HOME";
                t.industryStocks.put(PedestrianImpactLife.key(c),now+AmbulanceLife.tripMinutes(pickup(t))+1);
                t.industryStocks.put(START,-(now+1));
                t.industryStocks.put(DUE,now+AmbulanceLife.tripMinutes(pickup(t)));
                return;
            }
            c.place=TownLife.Place.CLINIC;c.destination=c.place;c.travelRemaining=0;
            c.activity="FREE_TIME";c.health=Math.min(100,c.health+15);
            t.industryStocks.remove(PedestrianImpactLife.key(c));
            t.industryStocks.remove(NpcTransportLife.key(c,"displaced-until"));
            t.employerFunds.merge("doctor",AmbulanceLife.CARE_COST,Math::addExact);
            reset(t,c);return;
        }
        for(var waiting:t.people.values()){
            int queued=get(t,key(waiting));
            if(queued>0&&(!waiting.alive||now-queued>45))t.industryStocks.remove(key(waiting));
        }
        if(AmbulanceLife.pickup(t)!=null)return;
        var next=t.people.values().stream().filter(p->p.alive&&get(t,key(p))>0)
            .min(Comparator.comparingInt((TownLife.Citizen p)->p.health).thenComparingInt(p->get(t,key(p))).thenComparing(p->p.id)).orElse(null);
        if(next==null)return;
        var origin=next.place;
        int units=AmbulanceLife.fuelUnits(origin),price=units*FuelLife.PRICE;
        if(FuelLife.stock(t)<units||t.employerFunds.getOrDefault("city-maintenance",0)<price+AmbulanceLife.CARE_COST)return;
        t.employerFunds.merge("city-maintenance",-price-AmbulanceLife.CARE_COST,Integer::sum);
        t.employerFunds.merge(FuelLife.ACCOUNT,price,Math::addExact);
        t.industryStocks.merge(FuelLife.STOCK,-units,Integer::sum);
        t.industryStocks.put(key(next),-1);t.industryStocks.put(ORIGIN,origin.ordinal()+1);
        t.industryStocks.put(START,now+1);t.industryStocks.put(DUE,now+AmbulanceLife.responseMinutes(origin));
        t.industryStocks.put(PedestrianImpactLife.key(next),now+AmbulanceLife.responseMinutes(origin)+1);
    }
    static boolean waiting(TownLife.Town t,TownLife.Citizen c){return c.alive&&get(t,key(c))!=0;}
    static double progress(TownLife.Town t,WorldState s){
        int start=Math.abs(get(t,START))-1;
        return Math.max(0,Math.min(1,(PedestrianImpactLife.now(s)-start)/(double)Math.max(1,get(t,DUE)-start)));
    }
}
