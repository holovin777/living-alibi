package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeoGroceryBagTest {
    @Test void groceriesTravelInBagAndTransferOnlyAtHome(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        var pair=PopulationGenerator.add(t,2);var c=pair.get(0);var clerk=pair.get(1);
        c.age=30;c.money=100;c.food=2;c.water=3;c.hunger=70;
        c.place=TownLife.Place.SUPERMARKET;c.destination=c.place;c.travelRemaining=0;c.activity="FREE_TIME";
        c.home=TownLife.Place.NORTH_RESIDENCES;
        t.industryStocks.put("rebirth:phase",RebirthLife.LINKED_ADULT);
        t.industryStocks.put("rebirth:child",c.generationIndex);
        clerk.age=30;clerk.employed=true;clerk.occupation="Supermarket clerk";clerk.workplace=c.place;
        clerk.place=c.place;clerk.activity="WORKING";clerk.travelRemaining=0;
        t.retailStock.put("bread",20);t.retailStock.put("milk",2);
        int cash=t.employerFunds.getOrDefault("shop-assistant",0);
        GeoGroceryBag.perform(t,s,"local-grocery-buy-bread",c.place,false,true);
        GeoGroceryBag.perform(t,s,"local-grocery-buy-milk",c.place,false,true);
        assertEquals(95,c.money);assertEquals(cash+5,t.employerFunds.get("shop-assistant"));
        assertEquals(19,t.retailStock.get("bread"));assertEquals(70,c.hunger);
        assertEquals(2,c.food);assertEquals(2,GeoGroceryBag.view(t).used());
        assertThrows(IllegalArgumentException.class,()->GeoGroceryBag.perform(t,s,"local-grocery-unload",null,false,false));
        var copy=t.copy();assertEquals(2,GeoGroceryBag.view(copy).used());
        c.place=c.home;c.destination=c.home;c.activity="AT_HOME";
        GeoGroceryBag.perform(t,s,"local-grocery-unload",null,true,false);
        assertEquals(0,GeoGroceryBag.view(t).used());assertEquals(3,c.food);
        assertEquals(1,GeoGroceryBag.count(t,c,"milk",true));
        assertThrows(IllegalArgumentException.class,()->GeoGroceryBag.perform(t,s,"local-grocery-unload",null,true,false));
        GeoGroceryBag.perform(t,s,"local-grocery-pack-bread",null,true,false);
        assertEquals(2,c.food);assertEquals(1,GeoGroceryBag.view(t).used());
        GeoGroceryBag.perform(t,s,"local-grocery-store-bread",null,true,false);
        assertEquals(3,c.food);assertEquals(0,GeoGroceryBag.view(t).used());
        GeoGroceryBag.perform(t,s,"local-grocery-cook-bread-soup",null,true,false);
        assertEquals(2,c.food);assertEquals(2,c.water);assertEquals(25,c.hunger);
        GeoGroceryBag.change(t,c,"bread",false,12);
        assertFalse(GeoGroceryBag.choices(t,s,c.home,true,false).stream().anyMatch(a->a.id().startsWith("local-grocery-pack-")));
    }
}
