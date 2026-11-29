package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeoLocalActionsTest {
    @Test void contextAndPocketValidation(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);var c=PopulationGenerator.add(t,1).getFirst();
        c.age=25;c.money=100;c.activity="FREE_TIME";c.travelRemaining=0;
        t.industryStocks.put("rebirth:phase",RebirthLife.LINKED_ADULT);
        t.industryStocks.put("rebirth:child",c.generationIndex);
        assertFalse(GeoLocalActions.allows("rebirth-cafe-coffee",null,false,false));
        assertTrue(GeoLocalActions.allows("rebirth-cafe-coffee",TownLife.Place.CAFE,false,true));
        assertFalse(GeoLocalActions.allows("rebirth-home-meal",null,false,true));
        assertFalse(SubstanceLife.canConsume(t,c,s,SubstanceLife.Kind.CAFFEINE));
        assertThrows(IllegalArgumentException.class,()->SubstanceLife.consume(t,c,s,SubstanceLife.Kind.CAFFEINE));
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-tattoo-LEAF",null,false,false));
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-buy-OTHER",null,false,false));
        GeoLocalActions.perform(t,s,"local-buy-CAFFEINE",TownLife.Place.MARKET,false,true);
        assertEquals(97,c.money);assertEquals(1,SubstanceLife.carried(t,c,SubstanceLife.Kind.CAFFEINE));
        SubstanceLife.consume(t,c,s,SubstanceLife.Kind.CAFFEINE);
        assertEquals(0,SubstanceLife.carried(t,c,SubstanceLife.Kind.CAFFEINE));
        GeoLocalActions.perform(t,s,"local-buy-OTHER",null,false,false,true);
        assertEquals(1,SubstanceLife.carried(t,c,SubstanceLife.Kind.OTHER));
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-buy-OTHER",null,false,false,true));
        GeoLocalActions.perform(t,s,"local-tattoo-LEAF",TownLife.Place.PORTICI,false,true);
        assertEquals(1,GeoLocalActions.marks(t.copy()).size());
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-tattoo-BROKEN_CHAIN",TownLife.Place.PORTICI,false,true));
    }
}
