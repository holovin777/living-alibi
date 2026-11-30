package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.WORKSHOP;

/** Workshop-specific cash receipts and stock purchases on existing enterprise accounts. */
final class WorkshopBusinessLife {
    private WorkshopBusinessLife(){}
    static final String ACCOUNT="technician";
    static final int PART_PRICE=5, STOCK_TARGET=6, HISTORY=7;
    static String key(String f){return "workshop:business:"+f;}
    static int get(TownLife.Town t,String f){return t.industryStocks.getOrDefault(key(f),0);}
    static void set(TownLife.Town t,String f,int n){t.industryStocks.put(key(f),n);}
    static void add(TownLife.Town t,String f,int n){set(t,f,Math.addExact(get(t,f),n));}
    static void open(TownLife.Town t,WorldState s){
        int day=get(t,"day");if(day>=s.day)return;
        if(day>0){
            String slot="report:"+Math.floorMod(day,HISTORY)+":";
            set(t,slot+"day",day);
            for(String f:List.of("receipts","parts-cost","parts-bought","repairs","parts-used"))
                set(t,slot+f,get(t,f));
        }
        set(t,"day",s.day);
        for(String f:List.of("receipts","parts-cost","parts-bought","repairs","parts-used"))set(t,f,0);
    }
    static void receipt(TownLife.Town t,WorldState s,int amount){open(t,s);add(t,"receipts",amount);}
    static void partUsed(TownLife.Town t,WorldState s){open(t,s);add(t,"parts-used",1);}
    static void completed(TownLife.Town t,WorldState s){open(t,s);add(t,"repairs",1);}
    static int restock(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||!RestaurantFleetLife.mechanicPresent(t,s))return 0;
        int stock=t.technicalMaterials.getOrDefault("spare-parts",0);
        int n=Math.min(3,Math.min(Math.max(0,STOCK_TARGET-stock),
            Math.min(t.industryStocks.getOrDefault(IndustryLife.FACTORY_PARTS,0),
            Math.max(0,t.employerFunds.getOrDefault(ACCOUNT,0)-30)/PART_PRICE)));
        if(n<=0||!SupplyChainLife.pay(t,ACCOUNT,"machinist",n*PART_PRICE))return 0;
        t.industryStocks.merge(IndustryLife.FACTORY_PARTS,-n,Math::addExact);
        t.technicalMaterials.merge("spare-parts",n,Math::addExact);
        open(t,s);add(t,"parts-bought",n);add(t,"parts-cost",n*PART_PRICE);
        return n;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t))return;
        if(s.minute==390)open(t,s);
        AutoPartsLife.tick(t,s);
        if(s.minute>=480&&s.minute<1080&&s.minute%60==0&&get(t,"last-order")!=RestaurantSupplyLife.now(s)){
            set(t,"last-order",RestaurantSupplyLife.now(s));restock(t,s);
        }
    }
    record Report(int day,int receipts,int partsCost,int partsBought,int repairs,int partsUsed){}
    record View(int cash,int spareParts,Report today,List<Report> history,List<AutoPartsLife.Stock> components){}
    static Report report(TownLife.Town t,String prefix){
        return new Report(get(t,prefix+"day"),get(t,prefix+"receipts"),get(t,prefix+"parts-cost"),get(t,prefix+"parts-bought"),get(t,prefix+"repairs"),get(t,prefix+"parts-used"));
    }
    static View view(TownLife.Town t){
        var history=new ArrayList<Report>();
        for(int i=0;i<HISTORY;i++){var r=report(t,"report:"+i+":");if(r.day()>0)history.add(r);}
        history.sort(Comparator.comparingInt(Report::day).reversed());
        return new View(t.employerFunds.getOrDefault(ACCOUNT,0),t.technicalMaterials.getOrDefault("spare-parts",0),report(t,""),List.copyOf(history),AutoPartsLife.view(t));
    }
}
