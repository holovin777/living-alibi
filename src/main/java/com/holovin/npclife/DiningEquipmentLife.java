package com.holovin.npclife;

import static com.holovin.npclife.TownLife.Place.*;

/** Paid installed equipment using finite factory metals.
 * One investment is an abstract assembled kitchen upgrade. */
final class DiningEquipmentLife {
    private DiningEquipmentLife(){}
    static final int MAX_LEVEL=3;
    static boolean supported(TownLife.Place p){return p==PIZZERIA||p==GELATERIA;}
    static String key(TownLife.Place p,String field){return "dining:equipment:"+p.name()+":"+field;}
    static int level(TownLife.Town t,TownLife.Place p){
        return supported(p)?Math.max(0,Math.min(MAX_LEVEL,t.industryStocks.getOrDefault(key(p,"level"),0))):0;
    }
    static TownLife.Place place(String item){return switch(item){case "pizza"->PIZZERIA;case "gelato"->GELATERIA;default->null;};}
    static int batch(TownLife.Town t,String item){return 2+(StaffingLife.enabled(t)?level(t,place(item)):0);}
    static int capacity(TownLife.Town t,String item,int base){return base+(StaffingLife.enabled(t)?level(t,place(item))*8:0);}
    static boolean invest(TownLife.Town t,WorldState s,TownLife.Place p,int sales,int reputation){
        if(!StaffingLife.enabled(t)||!supported(p)||sales<8||reputation<65)return false;
        int current=level(t,p),last=t.industryStocks.getOrDefault(key(p,"day"),0);
        if(current>=MAX_LEVEL||last>0&&s.day-last<7)return false;
        String account=VenueLife.account(p);
        int price=60+current*30;
        // Keep a working-capital reserve after payment.
        if(t.employerFunds.getOrDefault(account,0)<price+96
            ||SupplyChainLife.get(t,IndustryLife.FACTORY_STEEL)<2
            ||SupplyChainLife.get(t,IndustryLife.FACTORY_COPPER)<1)return false;
        if(!SupplyChainLife.pay(t,account,"machinist",price))return false;
        t.industryStocks.merge(IndustryLife.FACTORY_STEEL,-2,Math::addExact);
        t.industryStocks.merge(IndustryLife.FACTORY_COPPER,-1,Math::addExact);
        t.industryStocks.put(key(p,"level"),current+1);
        t.industryStocks.put(key(p,"day"),s.day);
        t.industryStocks.put(key(p,"last-cost"),price);
        return true;
    }
}
