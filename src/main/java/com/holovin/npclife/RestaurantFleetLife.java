package com.holovin.npclife;

import static com.holovin.npclife.TownLife.Place.WORKSHOP;

/** Durable condition and paid preventive maintenance for the two food trucks. */
final class RestaurantFleetLife {
    private RestaurantFleetLife(){}
    static final int WEAR=6, MIN_CONDITION=25, SERVICE_THRESHOLD=70;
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
    static boolean service(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        if(!StaffingLife.enabled(t)||condition(t,source)>SERVICE_THRESHOLD
            ||RestaurantSupplyLife.get(t,RestaurantSupplyLife.key(source,"due"))>0
            ||RestaurantSupplyLife.get(t,RestaurantSupplyLife.key(source,"return"))>0
            ||t.industryStocks.getOrDefault(key(source,"service-day"),0)>=s.day
            ||t.technicalMaterials.getOrDefault("spare-parts",0)<1
            ||FireRecoveryLife.closed(t,WORKSHOP))return false;
        boolean mechanic=t.people.values().stream().anyMatch(c->c.alive&&c.employed
            &&"Mechanic".equals(c.occupation)&&c.workplace==WORKSHOP&&c.place==WORKSHOP
            &&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s));
        if(!mechanic||!SupplyChainLife.pay(t,RestaurantSupplyLife.CARRIER,"technician",LogisticsLife.SERVICE))return false;
        t.technicalMaterials.merge("spare-parts",-1,Math::addExact);
        t.industryStocks.put(key(source,"condition"),Math.min(100,condition(t,source)+LogisticsLife.RESTORE));
        t.industryStocks.put(key(source,"service-day"),s.day);
        t.industryStocks.merge(key(source,"repair-cost"),LogisticsLife.SERVICE,Math::addExact);
        return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(s.minute<480||s.minute>=1080||s.minute%60!=0)return;
        for(var source:RestaurantSupplyLife.SOURCES)service(t,s,source);
    }
}
