package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class VenueLifeTest {
    @Test void shopRequiresStaffAndStockAndTransfersMoney(){
        var s=new WorldState();s.minute=720;
        var t=TownLife.create(s);
        var p=TownLife.Place.PIZZERIA;
        var worker=t.get("marco");
        t.player.place=p;t.player.money=20;t.player.hunger=80;
        t.retailStock.put("pizza",2);
        assertFalse(VenueLife.onDuty(t,s,p));
        assertTrue(GeoLocalActions.extras(t,s,p,false,true).stream().noneMatch(a->a.id().equals("local-venue-pizza")));
        worker.occupation="Pizzaiolo";worker.workplace=p;worker.place=p;worker.travelRemaining=0;worker.activity="WORKING";
        assertTrue(VenueLife.onDuty(t,s,p));
        int before=t.employerFunds.getOrDefault("pizzeria",0);
        GeoLocalActions.perform(t,s,"local-venue-pizza",p,false,true);
        assertEquals(13,t.player.money);
        assertEquals(15,t.player.hunger);
        assertEquals(1,t.retailStock.get("pizza"));
        assertEquals(before+7,t.employerFunds.get("pizzeria"));
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-venue-pizza",TownLife.Place.PARK,false,true));
        s.minute=60;
        assertThrows(IllegalArgumentException.class,()->GeoLocalActions.perform(t,s,"local-venue-pizza",p,false,true));
    }
    @Test void newDestinationsPreserveOldPlaceOrdinals(){
        for(var p:VenueLife.PLACES){
            assertTrue(p.ordinal()>TownLife.Place.OUTER_20_20.ordinal());
            assertEquals(p,PlayerLife.destination(p.name()));
            assertNotNull(CityExpansionLife.cell(p));
            assertTrue(GeoProjection.hasInterior(p));
        }
    }
}
