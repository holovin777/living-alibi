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
        return offer.id().equals("espresso")?CafeLife.stock(t)>0:CafeLife.shelf(t,CafeLife.ACCOUNT,offer.id())>0;
    }
    private static final String PREFIX="terrace:pending:";
    private static final String QUOTE="terrace:quote:";
    static String quoteKey(TownLife.Town t){return QUOTE+t.player.incarnation;}
    static int quoted(TownLife.Town t,Offer o){return t.industryStocks.getOrDefault(quoteKey(t),o.price());}
    static final int PREPARE=3, HOLD=15, RETURN=3;
    private static final String CLEANUP="terrace:cleanup:";
    record Cleanup(String seat,int start){}
    record Pending(String seat,String item,int ready,String key){}
    static int now(WorldState s){return Math.addExact(Math.multiplyExact(s.day-1,1440),s.minute);}
    static String prefix(TownLife.Town t){return PREFIX+t.player.incarnation+":";}
    static Pending pending(TownLife.Town t,WorldState s){
        String prefix=prefix(t);
        for(var entry:t.industryStocks.entrySet()){
            if(!entry.getKey().startsWith(prefix)||now(s)>=entry.getValue()+HOLD)continue;
            String suffix=entry.getKey().substring(prefix.length());
            int split=suffix.lastIndexOf(':');
            if(split<1)continue;
            String item=suffix.substring(split+1);
            if(MENU.stream().noneMatch(o->o.id().equals(item)))continue;
            return new Pending(suffix.substring(0,split),item,entry.getValue(),entry.getKey());
        }
        return null;
    }
    static Cleanup cleanup(TownLife.Town t,WorldState s){
        String prefix=CLEANUP+t.player.incarnation+":";
        for(var entry:t.industryStocks.entrySet()){
            if(entry.getKey().startsWith(prefix)&&now(s)>=entry.getValue()&&now(s)<entry.getValue()+RETURN)
                return new Cleanup(entry.getKey().substring(prefix.length()),entry.getValue());
        }
        return null;
    }
    static String reservedSeat(TownLife.Town t,WorldState s){
        var order=pending(t,s);return order==null?"":order.seat();
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,String seat){
        if(seat==null||seat.isEmpty())return List.of();
        var order=pending(t,s);
        if(order!=null){
            if(!seat.equals(order.seat()))return List.of();
            var o=MENU.stream().filter(x->x.id().equals(order.item())).findFirst().orElseThrow();
            var result=new ArrayList<GeoProjection.Choice>();
            if(now(s)>=order.ready()&&eligible(t,s)&&GeoLocalActions.money(t)>=quoted(t,o)&&stocked(t,o))
                result.add(new GeoProjection.Choice("local-terrace-collect","Ricevi e paga "+o.label()+" · €"+quoted(t,o)));
            String status=now(s)<order.ready()?"Preparazione: "+(order.ready()-now(s))+" min":"Ordine in attesa";
            result.add(new GeoProjection.Choice("local-terrace-cancel",status+" · Annulla ordine"));
            return List.copyOf(result);
        }
        if(!eligible(t,s))return List.of();
        return MENU.stream().filter(o->GeoLocalActions.money(t)>=CafePricingLife.price(t,o.id())&&stocked(t,o))
            .map(o->new GeoProjection.Choice("local-terrace-"+o.id(),"Ordina "+o.label()+" · €"+CafePricingLife.price(t,o.id()))).toList();
    }
    static String perform(TownLife.Town t,WorldState s,String id,String seat){
        if(choices(t,s,seat).stream().noneMatch(o->o.id().equals(id)))
            throw new IllegalArgumentException("Ordine non disponibile: posto, orario, personale, denaro o scorte.");
        var order=pending(t,s);
        if(id.equals("local-terrace-cancel")){
            t.industryStocks.remove(order.key());
            t.industryStocks.remove(quoteKey(t));
            return "Ordine annullato. Nessun addebito.";
        }
        if(!id.equals("local-terrace-collect")){
            var o=MENU.stream().filter(x->id.equals("local-terrace-"+x.id())).findFirst().orElseThrow();
            // No debit or inventory consumption until collection. Revalidate both then.
            t.industryStocks.keySet().removeIf(k->k.startsWith(PREFIX));
            t.industryStocks.put(prefix(t)+seat+":"+o.id(),Math.addExact(now(s),PREPARE));
            t.industryStocks.keySet().removeIf(k->k.startsWith(QUOTE));
            t.industryStocks.put(quoteKey(t),CafePricingLife.price(t,o.id()));
            return "Ordine ricevuto: "+o.label()+". Preparazione: "+PREPARE+" min. Premi F per ritirare.";
        }
        var o=MENU.stream().filter(x->x.id().equals(order.item())).findFirst().orElseThrow();
        int price=quoted(t,o);
        int cash=Math.addExact(t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0),price);
        var c=RebirthLife.child(t);
        boolean linked=RebirthLife.linkedAdult(t,c);
        if(o.id().equals("espresso")){
            CafeLife.consume(t);
            if(linked)c.fatigue=Math.max(0,c.fatigue-5);else t.player.fatigue=Math.max(0,t.player.fatigue-5);
        }else{
            CafeLife.takeShelf(t,CafeLife.ACCOUNT,o.id());
            if(o.id().equals("water")){
                if(linked)c.thirst=Math.max(0,c.thirst-40);else t.player.thirst=Math.max(0,t.player.thirst-40);
            }else{
                if(linked)c.hunger=Math.max(0,c.hunger-35);else t.player.hunger=Math.max(0,t.player.hunger-35);
            }
        }
        if(linked){c.money-=price;RebirthLife.synchronize(t);}else t.player.money-=price;
        t.employerFunds.put(CafeLife.ACCOUNT,cash);
        CafePricingLife.sale(t,o.id());
        t.industryStocks.remove(order.key());
        t.industryStocks.remove(quoteKey(t));
        t.industryStocks.keySet().removeIf(k->k.startsWith(CLEANUP));
        t.industryStocks.put(CLEANUP+t.player.incarnation+":"+order.seat(),now(s));
        return "Servito e pagato: "+o.label()+" · €"+price+".";
    }
}
