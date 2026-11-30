package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.FACTORY;

/** Distinct finite replacement components, manufactured from existing industrial stock. */
final class AutoPartsLife {
    private AutoPartsLife(){}
    record Part(String id,int price,int minutes,int inputs,int wholesale){}
    static final Part SERVICE=new Part("service",15,30,1,5);
    static final List<Part> PARTS=List.of(
        new Part("brakes",25,35,1,8),
        new Part("engine",50,60,2,18),
        new Part("gearbox",45,55,2,16),
        new Part("suspension",30,40,1,10),
        new Part("battery",20,20,1,8),
        new Part("electronics",35,45,1,12));
    static String key(String site,Part p){return "auto-parts:"+site+":"+p.id();}
    static int stock(TownLife.Town t,String site,Part p){return t.industryStocks.getOrDefault(key(site,p),0);}
    static Part preferred(TownLife.Town t,TownLife.Citizen c){
        String key=VehicleDamageLife.resident(c.generationIndex);
        Part best=SERVICE;int worst=44;
        for(var p:PARTS){int wear=VehicleDamageLife.get(t,key,p.id());if(wear>worst){best=p;worst=wear;}}
        return best;
    }
    static Part quoted(TownLife.Town t,TownLife.Citizen c){
        int code=NpcTransportLife.get(t,c,"repair-part");
        return code>0&&code<=PARTS.size()?PARTS.get(code-1):SERVICE;
    }
    static Part planned(TownLife.Town t,TownLife.Citizen c){
        return NpcTransportLife.get(t,c,"repair-since")>0?quoted(t,c):preferred(t,c);
    }
    static void quote(TownLife.Town t,TownLife.Citizen c){
        NpcTransportLife.set(t,c,"repair-part",PARTS.indexOf(preferred(t,c))+1);
    }
    static boolean available(TownLife.Town t,Part p){
        return p==SERVICE?t.technicalMaterials.getOrDefault("spare-parts",0)>0:stock(t,"workshop",p)>0;
    }
    static boolean replace(TownLife.Town t,TownLife.Citizen c,Part p){
        if(p==SERVICE||!available(t,p))return false;
        String key=VehicleDamageLife.resident(c.generationIndex);
        if(VehicleDamageLife.get(t,key,p.id())<=0)return false;
        t.industryStocks.merge(key("workshop",p),-1,Math::addExact);
        t.industryStocks.remove(key+p.id());
        return true;
    }
    static boolean manufacture(TownLife.Town t,Part p){
        if(p==SERVICE||stock(t,"factory",p)>=4||t.industryStocks.getOrDefault(IndustryLife.FACTORY_PARTS,0)<p.inputs())return false;
        t.industryStocks.merge(IndustryLife.FACTORY_PARTS,-p.inputs(),Math::addExact);
        t.industryStocks.merge(key("factory",p),1,Math::addExact);
        return true;
    }
    static boolean purchase(TownLife.Town t,Part p){
        if(p==SERVICE||stock(t,"factory",p)<1||stock(t,"workshop",p)>=3
            ||t.employerFunds.getOrDefault("technician",0)<p.wholesale()+30)return false;
        if(!SupplyChainLife.pay(t,"technician","machinist",p.wholesale()))return false;
        t.industryStocks.merge(key("factory",p),-1,Math::addExact);
        t.industryStocks.merge(key("workshop",p),1,Math::addExact);
        return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||s.minute<480||s.minute>=1080||s.minute%60!=0)return;
        int now=RestaurantSupplyLife.now(s);
        if(t.industryStocks.getOrDefault("auto-parts:last",0)==now)return;
        t.industryStocks.put("auto-parts:last",now);
        var demand=new HashMap<Part,Integer>();
        for(var c:t.people.values())if(NpcTransportLife.get(t,c,"repair-since")>0&&WorkshopQueueLife.onsite(t,s,c)){
            Part p=quoted(t,c);if(p!=SERVICE)demand.merge(p,1,Integer::sum);
        }
        var order=new ArrayList<>(PARTS);
        order.sort(Comparator.comparingInt((Part p)->demand.getOrDefault(p,0)-stock(t,"workshop",p)).reversed()
            .thenComparingInt(p->Math.floorMod(PARTS.indexOf(p)-s.day-s.minute/60,PARTS.size())));
        boolean worker=t.people.values().stream().anyMatch(c->c.alive&&c.employed&&"Factory machinist".equals(c.occupation)
            &&c.place==FACTORY&&c.workplace==FACTORY&&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)&&!RebirthLife.linkedAdult(t,c));
        if(worker&&!BusinessSolvencyLife.suspended(t,"machinist"))
            for(var p:order)if(stock(t,"workshop",p)<Math.max(1,demand.getOrDefault(p,0))&&manufacture(t,p))break;
        if(RestaurantFleetLife.mechanicPresent(t,s))
            for(var p:order)if(stock(t,"workshop",p)<Math.max(1,demand.getOrDefault(p,0))&&purchase(t,p)){
                WorkshopBusinessLife.open(t,s);WorkshopBusinessLife.add(t,"parts-bought",1);
                WorkshopBusinessLife.add(t,"parts-cost",p.wholesale());break;
            }
    }
    record Stock(String id,int factory,int workshop,int price,int minutes){}
    static List<Stock> view(TownLife.Town t){
        return PARTS.stream().map(p->new Stock(p.id(),stock(t,"factory",p),stock(t,"workshop",p),p.price(),p.minutes())).toList();
    }
}
