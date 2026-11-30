package com.holovin.npclife;

import java.util.List;
import static com.holovin.npclife.TownLife.Place.*;

/** Persistent wholesale consignments from farm and cooperative.
 * Transport is a paid abstract carrier service, not a visible truck route. */
final class RestaurantSupplyLife {
    private RestaurantSupplyLife(){}
    static final int CAPACITY=24, TRANSIT=30, FEE=2, LOADING=5, UNLOADING=5, RETURN=20, DRIVER_PAY=4;
    static final String BUYER=RestaurantKitchenLife.ACCOUNT, CARRIER=FreightLife.JOB;
    record Source(String id,String account,List<String> items){}
    static final Source FARM_SOURCE=new Source("farm",FarmLife.ACCOUNT,List.of("vegetables","rice"));
    static final Source COOP_SOURCE=new Source("cooperative",AgriFoodLife.ACCOUNT,List.of("pasta"));
    static final List<Source> SOURCES=List.of(FARM_SOURCE,COOP_SOURCE);
    static String key(Source source,String field){return "restaurant:delivery:"+source.id()+":"+field;}
    static String shelfKey(String item){return "restaurant:ingredient:"+item;}
    static int get(TownLife.Town t,String key){return t.industryStocks.getOrDefault(key,0);}
    static int shelf(TownLife.Town t,String item){return get(t,shelfKey(item));}
    static int now(WorldState s){return (s.day-1)*1440+s.minute+1;}
    static int unitPrice(String item){return item.equals("vegetables")?2:1;}
    static int available(TownLife.Town t,Source source,String item){
        return source==FARM_SOURCE?FarmLife.stock(t,FarmLife.barn(item)):AgriFoodLife.get(t,item);
    }
    static final String FARM_DRIVER="Farm delivery driver", COOP_DRIVER="Cooperative delivery driver";
    static TownLife.Place origin(Source source){return source==FARM_SOURCE?FARM:FACTORY;}
    static String role(Source source){return source==FARM_SOURCE?FARM_DRIVER:COOP_DRIVER;}
    static boolean driverRole(String role){return FARM_DRIVER.equals(role)||COOP_DRIVER.equals(role);}
    static boolean assigned(TownLife.Town t,TownLife.Citizen c,WorldState s){
        if(c==null||!driverRole(c.occupation)||c.generationIndex<=0)return false;
        for(var source:SOURCES)if(get(t,key(source,"driver"))==c.generationIndex&&get(t,key(source,"return"))>now(s))return true;
        return false;
    }
    static TownLife.Citizen driver(TownLife.Town t,WorldState s,Source source){
        int index=get(t,key(source,"driver"));
        if(index<=0||get(t,key(source,"return"))<=now(s))return null;
        var c=t.people.get(PopulationGenerator.residentId(index));
        return c!=null&&c.alive&&!NpcJusticeLife.confined(t,c,s)&&!RebirthLife.linkedAdult(t,c)
            &&!PedestrianImpactLife.fallen(t,s,c)&&!PedestrianEmergencyLife.waiting(t,c)?c:null;
    }
    static boolean dispatch(TownLife.Town t,WorldState s,Source source){
        if(!StaffingLife.enabled(t)||!RestaurantFleetLife.roadworthy(t,source)||RestaurantFleetLife.busy(t,source)||get(t,key(source,"due"))>0||get(t,key(source,"day"))>=s.day
            ||get(t,key(source,"return"))>now(s)||FuelLife.stock(t)<2||!SupplyChainLife.attending(t,LOGISTICS_DEPOT,"Warehouse worker"))return false;
        var driver=t.people.values().stream().filter(c->c.generationIndex>0&&c.alive&&c.employed&&role(source).equals(c.occupation)
            &&c.workplace==origin(source)&&c.place==origin(source)&&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)&&!RelationshipBoundaryLife.controlled(t,c)
            &&!PedestrianImpactLife.fallen(t,s,c)&&!PedestrianEmergencyLife.waiting(t,c)&&!assigned(t,c,s))
            .min(java.util.Comparator.comparing(c->c.id)).orElse(null);
        if(driver==null)return false;
        int budget=t.employerFunds.getOrDefault(BUYER,0)-FEE-DRIVER_PAY-2*FuelLife.PRICE;
        if(budget<=0)return false;
        int units=0,cost=0;
        var cargo=new java.util.LinkedHashMap<String,Integer>();
        for(String item:source.items()){
            int n=Math.min(6-units,Math.min(available(t,source,item),Math.max(0,CAPACITY-shelf(t,item))));
            n=Math.min(n,(budget-cost)/unitPrice(item));
            if(n<=0)continue;
            cargo.put(item,n);units+=n;cost+=n*unitPrice(item);
        }
        if(units==0)return false;
        // Reserve stock and payment immediately; seller/carrier paid on arrival.
        t.employerFunds.merge(BUYER,-cost-FEE-DRIVER_PAY-2*FuelLife.PRICE,Math::addExact);
        t.employerFunds.merge(FuelLife.ACCOUNT,2*FuelLife.PRICE,Math::addExact);
        t.industryStocks.merge(FuelLife.STOCK,-2,Math::addExact);
        t.industryStocks.put(key(source,"driver"),driver.generationIndex);
        t.industryStocks.put(key(source,"wage"),DRIVER_PAY);
        t.industryStocks.put(key(source,"return"),now(s)+TRANSIT+RETURN);
        for(var e:cargo.entrySet()){
            String item=e.getKey();int n=e.getValue();
            if(source==FARM_SOURCE)FarmLife.set(t,FarmLife.barn(item),available(t,source,item)-n);
            else AgriFoodLife.add(t,item,-n);
            t.industryStocks.put(key(source,item),n);
        }
        t.industryStocks.put(key(source,"payment"),cost);
        t.industryStocks.put(key(source,"due"),now(s)+TRANSIT);
        t.industryStocks.put(key(source,"day"),s.day);
        return true;
    }
    record Trip(TownLife.Place origin,int start,int due,String phase,double progress){}
    static Trip trip(TownLife.Town t,WorldState s,Source source){
        int due=get(t,key(source,"due"));
        if(due<=0||now(s)>=due){
            int end=get(t,key(source,"return"));
            if(end<=now(s))return null;
            return new Trip(origin(source),end-RETURN-TRANSIT,end,"RETURNING",Math.max(0,Math.min(1,1-(end-now(s))/(double)RETURN)));
        }
        int start=due-TRANSIT,elapsed=Math.max(0,now(s)-start);
        String phase=elapsed<LOADING?"LOADING":elapsed>=TRANSIT-UNLOADING?"UNLOADING":"DRIVING";
        double progress=Math.max(0,Math.min(1,(elapsed-LOADING)/(double)(TRANSIT-LOADING-UNLOADING)));
        return new Trip(origin(source),start,due,phase,progress);
    }
    static boolean arrive(TownLife.Town t,WorldState s,Source source){
        int due=get(t,key(source,"due"));
        if(due<=0||now(s)<due)return false;
        for(String item:source.items()){
            int n=get(t,key(source,item));
            if(n>0)t.industryStocks.merge(shelfKey(item),n,Math::addExact);
            t.industryStocks.remove(key(source,item));
        }
        t.employerFunds.merge(source.account(),get(t,key(source,"payment")),Math::addExact);
        t.employerFunds.merge(CARRIER,FEE,Math::addExact);
        int wage=get(t,key(source,"wage"));
        var driver=driver(t,s,source);
        if(driver!=null){driver.money=Math.addExact(driver.money,wage);driver.fatigue=Math.min(100,driver.fatigue+4);}
        else if(wage>0)t.employerFunds.merge(CARRIER,wage,Math::addExact);
        t.industryStocks.remove(key(source,"wage"));
        t.industryStocks.remove(key(source,"payment"));
        t.industryStocks.remove(key(source,"due"));
        return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t))return;
        for(var source:SOURCES){
            arrive(t,s,source);
            if(get(t,key(source,"return"))>0&&get(t,key(source,"return"))<=now(s)){
                RestaurantFleetLife.completeTrip(t,source);
                t.industryStocks.remove(key(source,"return"));t.industryStocks.remove(key(source,"driver"));
            }
        }
        RestaurantFleetLife.tick(t,s);
        if(s.minute==690)dispatch(t,s,FARM_SOURCE);
        if(s.minute==930)dispatch(t,s,COOP_SOURCE);
    }
}
