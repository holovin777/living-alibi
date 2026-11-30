package com.holovin.npclife;
import java.util.List;

/** Bounded daily price review using recorded sales and available stock. */
final class CafePricingLife {
    private CafePricingLife(){}
    static int cost(String item){return switch(item){case "espresso","water"->1;case "bread"->2;default->throw new IllegalArgumentException("Unknown cafe item.");};}
    static int legacy(String item){return item.equals("bread")?3:cost(item);}
    static String key(String account,String item,String metric){return "cafe:pricing:"+account+":"+item+":"+metric;}
    static int price(TownLife.Town t,String item){
        if(!StaffingLife.enabled(t))return legacy(item);
        int floor=cost(item)+1;
        return Math.max(floor,Math.min(floor+2,t.industryStocks.getOrDefault(key(CafeLife.ACCOUNT,item,"price"),floor)));
    }
    static void sale(TownLife.Town t,String item){
        t.industryStocks.merge(key(CafeLife.ACCOUNT,item,"sold"),1,Math::addExact);
    }
    static void review(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||s.minute!=390)return;
        String marker="cafe:pricing:"+CafeLife.ACCOUNT+":review-day";
        if(t.industryStocks.getOrDefault(marker,0)>=s.day)return;
        t.industryStocks.put(marker,s.day);
        for(String item:List.of("espresso","water","bread")){
            String salesKey=key(CafeLife.ACCOUNT,item,"sold");
            int sold=t.industryStocks.getOrDefault(salesKey,0),old=price(t,item),floor=cost(item)+1;
            int stock=item.equals("espresso")?CafeLife.stock(t):CafeLife.shelf(t,CafeLife.ACCOUNT,item);
            int capacity=switch(item){case "espresso"->CafeLife.CAPACITY;case "water"->CafeLife.WATER_CAPACITY;default->CafeLife.BREAD_CAPACITY;};
            boolean cashPressure=t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0)<8*BusinessManagementLife.wage(t,CafeLife.ACCOUNT);
            int next=old;
            if(sold<=2)next--;
            else if(sold>=8&&(stock<capacity/4||cashPressure))next++;
            t.industryStocks.put(key(CafeLife.ACCOUNT,item,"price"),Math.max(floor,Math.min(floor+2,next)));
            t.industryStocks.put(key(CafeLife.ACCOUNT,item,"yesterday"),sold);
            t.industryStocks.put(salesKey,0);
        }
    }
}
