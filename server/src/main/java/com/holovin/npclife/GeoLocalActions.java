package com.holovin.npclife;

import java.util.*;
/** Geographic service context is shared by the menu and request validator. */
final class GeoLocalActions {
    private GeoLocalActions(){}
    static boolean allows(String id,TownLife.Place room,boolean home,boolean close){
        if(id.startsWith("rebirth-home-")&&!id.equals("rebirth-home-go"))return home;
        if(id.startsWith("rebirth-door-"))return home;
        if(id.startsWith("rebirth-cafe-"))return !home&&close&&room==TownLife.Place.CAFE;
        if(id.startsWith("rebirth-clinical-")||id.equals("rebirth-substance-support"))return !home&&close&&room==TownLife.Place.CLINIC;
        if(id.startsWith("rebirth-property-")||id.startsWith("rebirth-election-")||id.startsWith("rebirth-corruption-"))return !home&&close&&room==TownLife.Place.OFFICE;
        return true;
    }
    static List<GeoProjection.Choice> filter(List<GeoProjection.Choice> input,TownLife.Place room,boolean home,boolean close){
        return input.stream().filter(a->allows(a.id(),room,home,close)).toList();
    }
    // PORTICI is an existing fictional district; the salon is a fictional interior,
    // not a claim about a real Vigevano business.
    static boolean salon(TownLife.Place room,boolean home,boolean close){return room==TownLife.Place.PORTICI&&!home&&close;}
    static boolean prison(TownLife.Town t,WorldState s){return JusticeLife.confined(t)&&"PRISON".equals(JusticeLife.view(t,s).status());}
    enum Tattoo {
        LEAF("Leaf / Foglia",false),WAVE("Wave / Onda",false),STAR("Star / Stella",false),
        BROKEN_CHAIN("Broken chain / Catena spezzata",true),TALLY("Days remembered / Giorni ricordati",true),
        CLOSED_GATE("Closed gate / Cancello chiuso",true);
        final String label;final boolean prison;Tattoo(String label,boolean prison){this.label=label;this.prison=prison;}
    }
    record Mark(String name,String origin,String placement,int quality,int day){}
    record Item(String name,int count){}
    private static String owner(TownLife.Town t){var c=RebirthLife.child(t);return RebirthLife.linkedAdult(t,c)?c.id:"visitor:"+t.player.incarnation;}
    private static String markKey(TownLife.Town t,Tattoo mark){return "tattoo:"+owner(t)+":"+mark.name();}
    static List<Mark> marks(TownLife.Town t){
        var result=new ArrayList<Mark>();
        for(var m:Tattoo.values()){int day=t.industryStocks.getOrDefault(markKey(t,m),0);if(day>0)result.add(new Mark(m.label,m.prison?"PRISON":"SALON","Forearm / Avambraccio",m.prison?45:90,day));}
        return List.copyOf(result);
    }
    static List<Item> inventory(TownLife.Town t){
        var c=RebirthLife.child(t);if(!RebirthLife.linkedAdult(t,c))return List.of();
        var result=new ArrayList<Item>();
        for(var k:SubstanceLife.Kind.values()){int count=SubstanceLife.carried(t,c,k);if(count>0)result.add(new Item(k.label,count));}
        return List.copyOf(result);
    }
    // An intentionally abstract game encounter; no actual substance, real source or real pricing.
    static boolean encounter(TownLife.Town t,WorldState s,List<GeoProjection.Actor> actors,GeoProjection.Point point){
        return actors.stream().anyMatch(actor->{var c=t.people.get(actor.id());return c!=null&&c.age>=18&&actor.talkable()&&Math.hypot(actor.x()-point.x(),actor.z()-point.z())<=4&&Math.floorMod(c.personalSeed+s.day,17)==0;});
    }
    static int money(TownLife.Town t){var c=RebirthLife.child(t);return RebirthLife.linkedAdult(t,c)?c.money:t.player.money;}
    static boolean adult(TownLife.Town t){return RebirthLife.active(t)?RebirthLife.linkedAdult(t,RebirthLife.child(t)):t.player.alive;}
    static List<GeoProjection.Choice> extras(TownLife.Town t,WorldState s,TownLife.Place room,boolean home,boolean close){return extras(t,s,room,home,close,false);}
    static List<GeoProjection.Choice> extras(TownLife.Town t,WorldState s,TownLife.Place room,boolean home,boolean close,boolean encounter){
        if(!adult(t))return List.of();
        var result=new ArrayList<GeoProjection.Choice>(GeoGroceryBag.choices(t,s,room,home,close));
        if(home&&HomeGarageLife.here(t,s)){
            if(HomeGarageLife.canBuild(t,s))result.add(new GeoProjection.Choice("local-garage-build","Equip home garage / Attrezza garage · €"+HomeGarageLife.GARAGE_PRICE));
            for(var part:AutoPartsLife.PARTS)if(PlayerAutoPartsLife.canStartHome(t,s,part))
                result.add(new GeoProjection.Choice("local-garage-install-"+part.id(),"Home garage / Garage: "+part.id()+" · "+PlayerAutoPartsLife.minutes(part)+" min"));
            if(PlayerAutoPartsLife.homeJob(t)&&PlayerAutoPartsLife.canFinish(t,s))result.add(new GeoProjection.Choice("local-garage-finish","Finish home installation / Completa montaggio"));
            if(PlayerAutoPartsLife.canCancelHome(t,s))result.add(new GeoProjection.Choice("local-garage-cancel","Cancel installation / Annulla montaggio"));
        }
        if(!home&&close&&room==TownLife.Place.WORKSHOP){
            for(String tool:List.of("tools","jack"))if(HomeGarageLife.canBuyTool(t,s,tool))
                result.add(new GeoProjection.Choice("local-auto-tool-"+tool,(tool.equals("tools")?"Tool kit / Kit attrezzi":"Jack / Cric")+" · €"+HomeGarageLife.price(tool)));
            for(var part:AutoPartsLife.PARTS){
                if(PlayerAutoPartsLife.canBuy(t,s,part))result.add(new GeoProjection.Choice("local-auto-buy-"+part.id(),"Buy part / Compra ricambio: "+part.id()+" · €"+PlayerAutoPartsLife.price(part)));
                if(PlayerAutoPartsLife.canStart(t,s,part))result.add(new GeoProjection.Choice("local-auto-install-"+part.id(),"Self-service / Fai da te: "+part.id()+" · "+PlayerAutoPartsLife.minutes(part)+" min"));
            }
            if(!PlayerAutoPartsLife.homeJob(t)&&PlayerAutoPartsLife.canFinish(t,s))result.add(new GeoProjection.Choice("local-auto-finish","Finish installation / Completa montaggio"));
            if(PlayerAutoPartsLife.canCancel(t))result.add(new GeoProjection.Choice("local-auto-cancel","Cancel installation / Annulla montaggio"));
        }
        var self=RebirthLife.child(t);
        int health=RebirthLife.linkedAdult(t,self)?self.health:t.player.health;
        if(!JusticeLife.confined(t)&&!home&&close&&VenueLife.isVenue(room)&&!(room==TownLife.Place.SUPERMARKET&&RebirthLife.linkedAdult(t,self))){
            for(var offer:VenueLife.offers(t,room))if(VenueLife.available(t,s,room,offer,money(t),health))
                result.add(new GeoProjection.Choice("local-venue-"+offer.id(),offer.label()+" · €"+offer.price()+" · "+offer.minutes()+" min"));
        }
        boolean prison=prison(t,s),salon=!JusticeLife.confined(t)&&salon(room,home,close)&&s.minute>=540&&s.minute<1080;
        for(var mark:Tattoo.values())if((mark.prison?prison:salon)&&!t.industryStocks.containsKey(markKey(t,mark))&&money(t)>=(mark.prison?5:30))
            result.add(new GeoProjection.Choice("local-tattoo-"+mark.name(),mark.label+" · €"+(mark.prison?5:30)));
        var c=RebirthLife.child(t);
        if(!JusticeLife.confined(t)&&RebirthLife.linkedAdult(t,c)&&RebirthLife.awakePresent(c)&&!home&&close&&room==TownLife.Place.MARKET&&s.minute>=480&&s.minute<1080&&c.money>=3){
            for(var k:List.of(SubstanceLife.Kind.CAFFEINE,SubstanceLife.Kind.ALCOHOL,SubstanceLife.Kind.NICOTINE))
                if(SubstanceLife.carried(t,c,k)<3)result.add(new GeoProjection.Choice("local-buy-"+k.name(),"Buy / Compra "+k.label+" · €3"));
        }
        if(encounter&&room==null&&!home&&!JusticeLife.confined(t)&&RebirthLife.linkedAdult(t,c)&&RebirthLife.awakePresent(c)&&c.money>=12&&SubstanceLife.carried(t,c,SubstanceLife.Kind.OTHER)==0&&SubstanceLife.get(t,c,"fictional-offer-day")<s.day)
            result.add(new GeoProjection.Choice("local-buy-OTHER","Fictional contraband item / Oggetto vietato (simulazione) · 12 game credits"));
        return List.copyOf(result);
    }
    static String perform(TownLife.Town t,WorldState s,String id,TownLife.Place room,boolean home,boolean close){return perform(t,s,id,room,home,close,false);}
    static String perform(TownLife.Town t,WorldState s,String id,TownLife.Place room,boolean home,boolean close,boolean encounter){
        if(extras(t,s,room,home,close,encounter).stream().noneMatch(a->a.id().equals(id)))throw new IllegalArgumentException("Service or item unavailable here.");
        var c=RebirthLife.child(t);boolean linked=RebirthLife.linkedAdult(t,c);
        if(id.startsWith("local-garage-")){
            if(id.equals("local-garage-build")&&HomeGarageLife.build(t,s))return "Home garage equipped / Garage attrezzato.";
            if(id.equals("local-garage-finish")&&PlayerAutoPartsLife.finish(t,s))return "Component installed / Ricambio installato.";
            if(id.equals("local-garage-cancel")&&PlayerAutoPartsLife.canCancelHome(t,s)){PlayerAutoPartsLife.cancel(t);return "Installation cancelled / Montaggio annullato.";}
            for(var part:AutoPartsLife.PARTS)if(id.equals("local-garage-install-"+part.id())&&PlayerAutoPartsLife.startHome(t,s,part))return "Home installation scheduled / Montaggio programmato: "+PlayerAutoPartsLife.minutes(part)+" min.";
            throw new IllegalArgumentException("Garage action unavailable.");
        }
        if(id.startsWith("local-auto-")){
            for(String tool:List.of("tools","jack"))if(id.equals("local-auto-tool-"+tool)&&HomeGarageLife.buyTool(t,s,tool))return "Equipment purchased / Attrezzatura acquistata.";
            if(id.equals("local-auto-finish")&&PlayerAutoPartsLife.finish(t,s))return "Component replaced / Ricambio installato.";
            if(id.equals("local-auto-cancel")&&PlayerAutoPartsLife.canCancel(t)){PlayerAutoPartsLife.cancel(t);return "Installation cancelled / Montaggio annullato.";}
            for(var part:AutoPartsLife.PARTS){
                if(id.equals("local-auto-buy-"+part.id())&&PlayerAutoPartsLife.buy(t,s,part))return "Part purchased / Ricambio acquistato: "+part.id();
                if(id.equals("local-auto-install-"+part.id())&&PlayerAutoPartsLife.start(t,s,part))return "Installation scheduled / Montaggio programmato: "+PlayerAutoPartsLife.minutes(part)+" min. Return here to finish.";
            }
            throw new IllegalArgumentException("Part or installation unavailable.");
        }
        if(id.startsWith("local-grocery-"))return GeoGroceryBag.perform(t,s,id,room,home,close);
        if(id.startsWith("local-venue-")){
            var o=VenueLife.offers(t,room).stream().filter(v->id.equals("local-venue-"+v.id())).findFirst().orElseThrow();
            if(linked)c.money-=o.price();else t.player.money-=o.price();
            t.employerFunds.merge(VenueLife.account(room),o.price(),Math::addExact);
            DiningManagementLife.sale(t,room,o.price());
            if(!o.stock().isEmpty()){
                VenueLife.takeStock(t,room,o);
                if(room==TownLife.Place.SUPERMARKET&&linked&&(o.id().equals("bread")||o.id().equals("water"))){
                    if(o.id().equals("bread"))c.food++;else c.water++;
                }else if(room==TownLife.Place.SUPERMARKET&&!linked){
                    FoodLife.change(t.player,o.stock(),false,1);
                }else if(o.id().equals("water")){
                    if(linked)c.thirst=Math.max(0,c.thirst-o.relief());else t.player.thirst=Math.max(0,t.player.thirst-o.relief());
                }else{
                    if(linked)c.hunger=Math.max(0,c.hunger-o.relief());else t.player.hunger=Math.max(0,t.player.hunger-o.relief());
                }
            }
            if(room==TownLife.Place.PHARMACY){
                if(linked){c.health=Math.min(100,c.health+4);EducationLife.set(t,c,"last-first-aid",s.day);}
                else t.player.health=Math.min(100,t.player.health+4);
            }
            if(room==TownLife.Place.BARBERSHOP){
                if(o.id().equals("shave"))t.industryStocks.put(GameSession.barberKey(t,"beard"),1);
                else t.industryStocks.put(GameSession.barberKey(t,"hair"),o.id().equals("short")?1:2);
            }
            if(room==TownLife.Place.HOTEL){
                t.industryStocks.put(VenueLife.guestKey(t),s.day);
                t.industryStocks.merge("hotel:rooms:"+s.day,1,Integer::sum);
                if(linked)c.fatigue=Math.max(0,c.fatigue-25);else t.player.fatigue=Math.max(0,t.player.fatigue-25);
            }
            if(linked)RebirthLife.synchronize(t);
            return "Service completed / Servizio completato: "+o.label()+" · €"+o.price();
        }
        if(id.startsWith("local-buy-")){
            var kind=SubstanceLife.Kind.valueOf(id.substring("local-buy-".length()));
            c.money-=kind==SubstanceLife.Kind.OTHER?12:3;
            if(kind==SubstanceLife.Kind.OTHER)SubstanceLife.set(t,c,"fictional-offer-day",s.day);
            SubstanceLife.set(t,c,"carried:"+kind.name(),SubstanceLife.carried(t,c,kind)+1);
            return "Item added to pockets / Articolo in tasca.";
        }
        var mark=Tattoo.valueOf(id.substring("local-tattoo-".length()));int price=mark.prison?5:30;
        if(linked){c.money-=price;if(mark.prison){c.health=Math.max(1,c.health-2);EducationLife.set(t,c,"dirt",Math.min(100,100-RebirthLife.hygiene(t,c)+10));}RebirthLife.synchronize(t);}
        else {t.player.money-=price;if(mark.prison){t.player.health=Math.max(1,t.player.health-2);t.player.hygiene=Math.max(0,t.player.hygiene-10);}}
        t.industryStocks.put(markKey(t,mark),s.day);
        return "Tattoo recorded / Tatuaggio registrato: "+mark.label;
    }
}
