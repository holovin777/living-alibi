package com.holovin.npclife;

import java.util.List;
import java.util.Comparator;
import static com.holovin.npclife.TownLife.Place.*;

/** Bounded price decisions by a real on-duty food venue employee.
 * Prices are integer gameplay credits, not real Italian restaurant tariffs. */
final class DiningManagementLife {
    private DiningManagementLife(){}
    static final List<TownLife.Place> PLACES=List.of(PIZZERIA,GELATERIA,RESTAURANT);
    static String key(TownLife.Place p,String field){return "dining:management:"+p.name()+":"+field;}
    static int floor(TownLife.Place p){return switch(p){case PIZZERIA->5;case GELATERIA->2;case RESTAURANT->4;default->throw new IllegalArgumentException("Not a dining venue");};}
    static int price(TownLife.Town t,TownLife.Place p,VenueLife.Offer offer){
        if(!StaffingLife.enabled(t)||!PLACES.contains(p))return offer.price();
        int baseline=VenueLife.offers(p).getFirst().price();
        int adjustment=t.industryStocks.getOrDefault(key(p,"price"),baseline)-baseline;
        return Math.max(floor(p),Math.min(offer.price()+2,offer.price()+adjustment));
    }
    static void sale(TownLife.Town t,TownLife.Place p,int amount){
        if(!StaffingLife.enabled(t)||!PLACES.contains(p))return;
        t.industryStocks.merge(key(p,"sold"),1,Math::addExact);
        t.industryStocks.merge(key(p,"revenue"),amount,Math::addExact);
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||s.minute<660||s.minute>=1320||s.minute%60!=0)return;
        for(var p:PLACES){
            if(t.industryStocks.getOrDefault(key(p,"decision-day"),0)>=s.day||FireRecoveryLife.closed(t,p)||!VenueLife.open(p,s.minute))continue;
            var manager=t.people.values().stream().filter(c->c.alive&&c.employed&&c.age>=18&&c.workplace==p&&c.place==p
                &&VenueLife.workplace(c.occupation)==p&&c.travelRemaining==0&&"WORKING".equals(c.activity)
                &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)&&!RebirthLife.linkedAdult(t,c))
                .max(Comparator.comparingInt((TownLife.Citizen c)->c.carefulness).thenComparing(c->c.id)).orElse(null);
            if(manager==null)continue;
            var offer=VenueLife.offers(p).getFirst();
            int old=price(t,p,offer),sold=t.industryStocks.getOrDefault(key(p,"sold"),0),next=old;
            int stock=VenueLife.stock(t,p,offer);
            boolean tight=t.employerFunds.getOrDefault(VenueLife.account(p),0)<48;
            // No adjustment until at least one prior review interval has elapsed.
            if(t.industryStocks.getOrDefault(key(p,"decision-day"),0)>0){
                if(sold<=2&&stock>=4)next--;
                else if(sold>=8&&(stock<=3||tight)&&DiningChoiceLife.rating(t,p)>=55)next++;
            }
            if(t.industryStocks.getOrDefault(key(p,"decision-day"),0)>0)
                DiningEquipmentLife.invest(t,s,p,sold,DiningChoiceLife.rating(t,p));
            t.industryStocks.put(key(p,"price"),Math.max(floor(p),Math.min(offer.price()+2,next)));
            t.industryStocks.put(key(p,"decision-day"),s.day);
            t.industryStocks.put(key(p,"manager"),manager.generationIndex);
            t.industryStocks.put(key(p,"last-sales"),sold);
            t.industryStocks.put(key(p,"last-revenue"),t.industryStocks.getOrDefault(key(p,"revenue"),0));
            t.industryStocks.put(key(p,"sold"),0);
            t.industryStocks.put(key(p,"revenue"),0);
        }
    }
}
