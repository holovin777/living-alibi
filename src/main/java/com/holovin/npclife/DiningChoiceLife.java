package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.*;

/** Compare actual available food offers, once per population tick, then choose
 * a stable discretionary destination without changing work or explicit meetings. */
final class DiningChoiceLife {
    private DiningChoiceLife(){}
    static final List<TownLife.Place> PLACES=List.of(CAFE,PIZZERIA,GELATERIA,RESTAURANT);
    record Menu(TownLife.Place place,int price,int relief,String stock,int rating){}
    static String key(TownLife.Place p,String suffix){return "dining:"+p.name()+":"+suffix;}
    static int rating(TownLife.Town t,TownLife.Place p){
        return p==CAFE?CafeReputationLife.rating(t):t.industryStocks.getOrDefault(key(p,"rating"),60);
    }
    static int affinity(TownLife.Town t,TownLife.Citizen c,TownLife.Place p){
        return p==CAFE?CafeReputationLife.affinity(t,c):t.industryStocks.getOrDefault(key(p,"guest:"+c.id),60);
    }
    static void feedback(TownLife.Town t,WorldState s,TownLife.Citizen c,TownLife.Place p,boolean served){
        if(!StaffingLife.enabled(t)||p==CAFE||!PLACES.contains(p))return;
        String marker=key(p,"day:"+c.id+":"+served);
        if(t.industryStocks.getOrDefault(marker,0)>=s.day)return;
        t.industryStocks.put(marker,s.day);
        int sample=served?85:35;
        t.industryStocks.put(key(p,"guest:"+c.id),(affinity(t,c,p)*3+sample+2)/4);
        int n=t.industryStocks.getOrDefault(key(p,"reviews"),0),weight=Math.min(19,n);
        t.industryStocks.put(key(p,"rating"),(rating(t,p)*weight+sample+(weight+1)/2)/(weight+1));
        t.industryStocks.put(key(p,"reviews"),Math.addExact(n,1));
    }
    static List<Menu> menus(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t))return List.of();
        var result=new ArrayList<Menu>();
        if(CafeLife.open(t,s)&&s.minute+5<=CafeLife.CLOSE&&CafeLife.shelf(t,CafeLife.ACCOUNT,"bread")>0)
            result.add(new Menu(CAFE,CafePricingLife.price(t,"bread"),35,"bread",rating(t,CAFE)));
        for(var p:List.of(PIZZERIA,GELATERIA,RESTAURANT)){
            if(FireRecoveryLife.closed(t,p)||!VenueLife.open(p,s.minute)||!VenueLife.onDuty(t,s,p))continue;
            for(var o:VenueLife.offers(t,p))
                if(s.minute+o.minutes()<=VenueLife.closes(p)&&t.retailStock.getOrDefault(o.stock(),0)>0)
                    result.add(new Menu(p,o.price(),o.relief(),o.stock(),rating(t,p)));
        }
        return List.copyOf(result);
    }
    static TownLife.Place choose(TownLife.Town t,WorldState s,TownLife.Citizen c,TownLife.Place desired,List<Menu> menus){
        if(!StaffingLife.enabled(t)||!PLACES.contains(desired)||RebirthLife.linkedAdult(t,c))return desired;
        if(c.hunger<35||c.thirst>c.hunger)return CafeReputationLife.leisure(t,c,s,desired);
        // Keep an ongoing trip or current food venue stable rather than oscillating
        // every minute when a worker arrives or the last portion is sold.
        if(c.travelRemaining>0&&PLACES.contains(c.destination))return c.destination;
        if(c.travelRemaining==0&&PLACES.contains(c.place)&&"FREE_TIME".equals(c.activity))return c.place;
        Menu best=null;double bestScore=Double.NEGATIVE_INFINITY;
        for(var m:menus){
            if(c.money-m.price()<10)continue;
            double taste=Math.floorMod(c.personalSeed+s.day*113L+m.place().ordinal()*71L,21)-10;
            double value=Math.min(c.hunger,m.relief())/(double)m.price();
            int travel=TownLife.travelTime(c.place,m.place());
            double score=value*(c.carefulness>=60?5:3)+m.rating()*.24+affinity(t,c,m.place())*.20
                -Math.min(90,travel)*.25+taste+(m.place()==desired?8:0);
            if(score>bestScore){best=m;bestScore=score;}
        }
        return best==null?CENTRO:best.place();
    }
}
