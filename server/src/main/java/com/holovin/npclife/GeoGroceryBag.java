package com.holovin.npclife;

import java.util.*;

/** Linked adult grocery bag and private household supplies, using the persisted ledger. */
final class GeoGroceryBag {
    private GeoGroceryBag(){}
    static final int CAPACITY=12;
    static final List<String> GOODS=List.of("bread","water","milk","vegetables","eggs","pasta","rice","cheese","meat","flour","oil","apples","pears","plums","grapes","honey","grape-juice");
    static final List<String> LABELS=List.of("Bread / Pane","Water / Acqua","Milk / Latte","Vegetables / Verdure","Eggs / Uova","Pasta","Rice / Riso","Cheese / Formaggio","Meat / Carne","Flour / Farina","Oil / Olio","Apples / Mele","Pears / Pere","Plums / Prugne","Grapes / Uva","Honey / Miele","Grape juice / Succo d'uva");
    static String label(String id){return LABELS.get(GOODS.indexOf(id));}
    static String key(TownLife.Citizen c,String id,boolean home){return home?"groceries:home:"+c.id+":"+c.homeUnit+":"+id:"groceries:bag:"+c.id+":"+id;}
    static int count(TownLife.Town t,TownLife.Citizen c,String id,boolean home){
        if(home&&id.equals("bread"))return c.food;
        if(home&&id.equals("water"))return c.water;
        return t.industryStocks.getOrDefault(key(c,id,home),0);
    }
    static void change(TownLife.Town t,TownLife.Citizen c,String id,boolean home,int amount){
        int n=Math.addExact(count(t,c,id,home),amount);
        if(n<0)throw new IllegalArgumentException("Not enough groceries.");
        if(home&&id.equals("bread"))c.food=n;
        else if(home&&id.equals("water"))c.water=n;
        else if(n==0)t.industryStocks.remove(key(c,id,home));
        else t.industryStocks.put(key(c,id,home),n);
    }
    static int total(TownLife.Town t,TownLife.Citizen c){return GOODS.stream().mapToInt(id->count(t,c,id,false)).sum();}
    record Item(String id,String name,int count){}
    record View(int capacity,int used,List<Item> bag,List<Item> fridge){}
    static View view(TownLife.Town t){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedAdult(t,c))return null;
        return new View(CAPACITY,total(t,c),items(t,c,false),items(t,c,true));
    }
    static List<Item> items(TownLife.Town t,TownLife.Citizen c,boolean home){
        return GOODS.stream().map(id->new Item(id,label(id),count(t,c,id,home))).filter(i->i.count()>0).toList();
    }
    static boolean ownHome(TownLife.Citizen c,boolean home){return home&&RebirthLife.atHome(c);}
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,TownLife.Place room,boolean home,boolean close){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedAdult(t,c)||!RebirthLife.awakePresent(c)||JusticeLife.confined(t))return List.of();
        var result=new ArrayList<GeoProjection.Choice>();
        if(!home&&close&&room==TownLife.Place.SUPERMARKET&&VenueLife.open(room,s.minute)&&!FireRecoveryLife.closed(t,room)&&VenueLife.onDuty(t,s,room)&&total(t,c)<CAPACITY){
            for(String id:GOODS){
                var p=RetailLife.product(id);
                if(c.money>=p.price()&&t.retailStock.getOrDefault(id,0)>0)
                    result.add(new GeoProjection.Choice("local-grocery-buy-"+id,label(id)+" · €"+p.price()));
            }
        }
        if(ownHome(c,home)){
            if(total(t,c)>0)result.add(new GeoProjection.Choice("local-grocery-unload","Empty bag into fridge / Svuota borsa nel frigo"));
            for(String id:GOODS){
                if(count(t,c,id,false)>0)result.add(new GeoProjection.Choice("local-grocery-store-"+id,"Store / Riponi: "+label(id)));
                if(count(t,c,id,true)>0&&total(t,c)<CAPACITY)result.add(new GeoProjection.Choice("local-grocery-pack-"+id,"Pack / Metti in borsa: "+label(id)));
            }
            if(c.hunger>0)for(var recipe:FoodLife.RECIPES)
                if(recipe.ingredients().keySet().stream().allMatch(GOODS::contains)&&recipe.ingredients().entrySet().stream().allMatch(e->count(t,c,e.getKey(),true)>=e.getValue()))
                    result.add(new GeoProjection.Choice("local-grocery-cook-"+recipe.id(),"Cook / Cucina: "+recipe.label()));
        }
        return List.copyOf(result);
    }
    static String perform(TownLife.Town t,WorldState s,String action,TownLife.Place room,boolean home,boolean close){
        if(choices(t,s,room,home,close).stream().noneMatch(a->a.id().equals(action)))throw new IllegalArgumentException("Grocery action unavailable here.");
        var c=RebirthLife.requireAdult(t);
        if(action.startsWith("local-grocery-buy-")){
            String id=action.substring("local-grocery-buy-".length());
            var p=RetailLife.product(id);
            c.money-=p.price();t.retailStock.merge(id,-1,Integer::sum);
            t.employerFunds.merge(VenueLife.account(room),p.price(),Math::addExact);
            change(t,c,id,false,1);
            return "Added to bag / Aggiunto alla borsa: "+label(id);
        }
        if(action.equals("local-grocery-unload")){
            int n=total(t,c);
            for(String id:GOODS){int qty=count(t,c,id,false);if(qty>0){change(t,c,id,false,-qty);change(t,c,id,true,qty);}}
            return "Groceries stored / Spesa riposta: "+n;
        }
        if(action.startsWith("local-grocery-cook-")){
            var recipe=FoodLife.recipe(action.substring("local-grocery-cook-".length()));
            recipe.ingredients().forEach((id,n)->change(t,c,id,true,-n));
            c.hunger=Math.max(0,c.hunger-recipe.hunger());c.thirst=Math.max(0,c.thirst-recipe.thirst());
            RebirthLife.synchronize(t);
            return "Meal prepared / Pasto preparato: "+recipe.label();
        }
        boolean store=action.startsWith("local-grocery-store-");
        String id=action.substring((store?"local-grocery-store-":"local-grocery-pack-").length());
        change(t,c,id,!store,-1);change(t,c,id,store,1);
        return (store?"Stored / Riposto: ":"Packed / In borsa: ")+label(id);
    }
}
