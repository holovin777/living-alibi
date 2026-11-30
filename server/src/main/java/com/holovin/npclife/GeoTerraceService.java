package com.holovin.npclife;

import java.util.*;

/** First table service adapter, backed by the existing fictional cafe.
 * Physical delivery and separate licensed businesses are not simulated yet.
 */
final class GeoTerraceService {
    private GeoTerraceService(){}
    record Offer(String id,String label,int price){}
    static final List<Offer> MENU=List.of(new Offer("espresso","Espresso",1),
        new Offer("water","Acqua",1),new Offer("bread","Panino semplice",3));
    static boolean eligible(TownLife.Town t,WorldState s){
        if(JusticeLife.confined(t)||!t.player.alive||t.player.cycling||t.player.travelRemaining>0)return false;
        var c=RebirthLife.child(t);
        if(RebirthLife.active(t)&&(!RebirthLife.linkedAdult(t,c)||!GeoLife.canWalk(t,s)||GeoLife.atHome(c)))return false;
        var weather=WeatherLife.at(s.day,s.minute);
        return !weather.raining()&&!weather.snowing()&&CafeLife.open(t,s)&&CafeLife.onDuty(t,s)>0&&s.minute+5<=CafeLife.CLOSE;
    }
    static boolean stocked(TownLife.Town t,Offer offer){
        return offer.id().equals("espresso")?CafeLife.stock(t)>0:t.retailStock.getOrDefault(offer.id(),0)>0;
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,boolean nearFreeSeat){
        if(!nearFreeSeat||!eligible(t,s))return List.of();
        return MENU.stream().filter(o->GeoLocalActions.money(t)>=o.price()&&stocked(t,o))
            .map(o->new GeoProjection.Choice("local-terrace-"+o.id(),"Ordina "+o.label()+" · €"+o.price())).toList();
    }
    static String perform(TownLife.Town t,WorldState s,String id,boolean nearFreeSeat){
        if(choices(t,s,nearFreeSeat).stream().noneMatch(o->o.id().equals(id)))
            throw new IllegalArgumentException("Ordine non disponibile: posto, orario, personale, denaro o scorte.");
        var o=MENU.stream().filter(x->id.equals("local-terrace-"+x.id())).findFirst().orElseThrow();
        int cash=Math.addExact(t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0),o.price());
        var c=RebirthLife.child(t);
        boolean linked=RebirthLife.linkedAdult(t,c);
        if(o.id().equals("espresso")){
            CafeLife.consume(t);
            if(linked)c.fatigue=Math.max(0,c.fatigue-5);else t.player.fatigue=Math.max(0,t.player.fatigue-5);
        }else{
            t.retailStock.merge(o.id(),-1,Integer::sum);
            if(o.id().equals("water")){
                if(linked)c.thirst=Math.max(0,c.thirst-40);else t.player.thirst=Math.max(0,t.player.thirst-40);
            }else{
                if(linked)c.hunger=Math.max(0,c.hunger-35);else t.player.hunger=Math.max(0,t.player.hunger-35);
            }
        }
        if(linked){c.money-=o.price();RebirthLife.synchronize(t);}else t.player.money-=o.price();
        t.employerFunds.put(CafeLife.ACCOUNT,cash);
        return "Servito: "+o.label()+" · €"+o.price()+".";
    }
}
