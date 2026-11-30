package com.holovin.npclife;

import static com.holovin.npclife.TownLife.Place.WORKSHOP;

/** Durable condition and paid preventive maintenance for the two food trucks. */
final class RestaurantFleetLife {
    private RestaurantFleetLife(){}
    static final int WEAR=6, MIN_CONDITION=25, SERVICE_THRESHOLD=70, TRAVEL=20, REPAIR=30;
    static int get(TownLife.Town t,RestaurantSupplyLife.Source source,String field){return t.industryStocks.getOrDefault(key(source,field),0);}
    static void set(TownLife.Town t,RestaurantSupplyLife.Source source,String field,int value){t.industryStocks.put(key(source,field),value);}
    static boolean busy(TownLife.Town t,RestaurantSupplyLife.Source source){return get(t,source,"service-start")>0;}
    static String key(RestaurantSupplyLife.Source source,String field){
        return "restaurant:fleet:"+source.id()+":"+field;
    }
    static int condition(TownLife.Town t,RestaurantSupplyLife.Source source){
        return Math.max(0,Math.min(100,t.industryStocks.getOrDefault(key(source,"condition"),100)));
    }
    static boolean roadworthy(TownLife.Town t,RestaurantSupplyLife.Source source){
        return condition(t,source)>=MIN_CONDITION;
    }
    static void completeTrip(TownLife.Town t,RestaurantSupplyLife.Source source){
        t.industryStocks.put(key(source,"condition"),Math.max(0,condition(t,source)-WEAR));
        t.industryStocks.merge(key(source,"trips"),1,Math::addExact);
    }
    static boolean mechanicPresent(TownLife.Town t,WorldState s){
        return s.minute>=480&&s.minute<1080&&!FireRecoveryLife.closed(t,WORKSHOP)&&t.people.values().stream().anyMatch(c->c.alive&&c.employed
            &&"Mechanic".equals(c.occupation)&&c.workplace==WORKSHOP&&c.place==WORKSHOP
            &&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s));
    }
    static boolean service(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        if(!StaffingLife.enabled(t)||busy(t,source)||condition(t,source)>SERVICE_THRESHOLD
            ||RestaurantSupplyLife.get(t,RestaurantSupplyLife.key(source,"due"))>0
            ||RestaurantSupplyLife.get(t,RestaurantSupplyLife.key(source,"return"))>0
            ||get(t,source,"service-day")>=s.day||t.technicalMaterials.getOrDefault("spare-parts",0)<1
            ||!mechanicPresent(t,s))return false;
        boolean tow=!roadworthy(t,source);
        var origin=RestaurantSupplyLife.origin(source);
        int fuel=tow?TowServiceLife.units(origin)+1:2;
        int repair=LogisticsLife.SERVICE+(tow?12:0),fuelCost=fuel*FuelLife.PRICE;
        if(FuelLife.stock(t)<fuel||t.employerFunds.getOrDefault(RestaurantSupplyLife.CARRIER,0)<repair+fuelCost)return false;
        if(!SupplyChainLife.pay(t,RestaurantSupplyLife.CARRIER,"technician",repair))return false;
        if(!SupplyChainLife.pay(t,RestaurantSupplyLife.CARRIER,FuelLife.ACCOUNT,fuelCost))throw new IllegalStateException("Reserved fuel funds missing.");
        t.industryStocks.merge(FuelLife.STOCK,-fuel,Math::addExact);
        t.technicalMaterials.merge("spare-parts",-1,Math::addExact);
        WorkshopBusinessLife.receipt(t,s,repair);
        WorkshopBusinessLife.partUsed(t,s);
        int now=RestaurantSupplyLife.now(s),outbound=tow?TowServiceLife.duration(origin):TRAVEL;
        set(t,source,"service-start",now);set(t,source,"workshop-arrival",now+outbound);
        set(t,source,"service-day",s.day);set(t,source,"towed",tow?1:0);
        set(t,source,"work-minutes",0);set(t,source,"last-work-minute",0);
        set(t,source,"service-return",0);
        t.industryStocks.merge(key(source,"repair-cost"),repair,Math::addExact);
        return true;
    }
    static void advance(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source,boolean assignedMechanic){
        if(!busy(t,source))return;
        int now=RestaurantSupplyLife.now(s),end=get(t,source,"service-return");
        if(end>0){
            if(now>=end)for(String field:new String[]{"service-start","workshop-arrival","towed","work-minutes","last-work-minute","service-return"})
                t.industryStocks.remove(key(source,field));
            return;
        }
        if(now<get(t,source,"workshop-arrival")||!assignedMechanic||get(t,source,"last-work-minute")>=now)return;
        set(t,source,"last-work-minute",now);
        int work=get(t,source,"work-minutes")+1;set(t,source,"work-minutes",work);
        if(work>=REPAIR){
            WorkshopBusinessLife.completed(t,s);
            set(t,source,"condition",Math.min(100,condition(t,source)+LogisticsLife.RESTORE));
            set(t,source,"service-return",now+TRAVEL);
        }
    }
    record Trip(TownLife.Place from,TownLife.Place to,int start,String phase,double progress){}
    static Trip trip(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        if(!busy(t,source))return null;
        int now=RestaurantSupplyLife.now(s),start=get(t,source,"service-start"),arrival=get(t,source,"workshop-arrival"),end=get(t,source,"service-return");
        var origin=RestaurantSupplyLife.origin(source);
        if(end>0){
            if(now>=end)return null;
            return new Trip(WORKSHOP,origin,start,"SERVICE_RETURN",Math.max(0,Math.min(1,1-(end-now)/(double)TRAVEL)));
        }
        if(now<arrival)return new Trip(origin,WORKSHOP,start,get(t,source,"towed")>0?"RECOVERY":"SERVICE_OUT",Math.max(0,Math.min(1,(now-start)/(double)Math.max(1,arrival-start))));
        return new Trip(origin,WORKSHOP,start,"REPAIR",1);
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t))return;
        WorkshopBusinessLife.tick(t,s);
        WorkshopQueueLife.tick(t,s);
        for(var source:RestaurantSupplyLife.SOURCES)
            if(s.minute>=480&&s.minute<1080&&s.minute%60==0)service(t,s,source);
    }
}
