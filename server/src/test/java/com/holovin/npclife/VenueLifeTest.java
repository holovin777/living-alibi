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
    @Test void supermarketShiftsCoverBothEndsOfTheDayAndRequireAttendance(){
        var s=new WorldState();s.minute=497;
        var t=TownLife.create(s);
        var p=TownLife.Place.SUPERMARKET;
        var a=t.get("marco");var b=t.get("elena");
        for(var c:java.util.List.of(a,b)){
            c.age=35;c.employed=true;c.occupation="Supermarket clerk";c.workplace=p;
            c.personalSeed=2;c.activity="AT_HOME";c.travelRemaining=0;
        }
        VenueLife.balanceShifts(t);
        assertNotEquals(VenueLife.shift(t,a),VenueLife.shift(t,b));
        var morning=VenueLife.shift(t,a)==0?a:b;
        var evening=morning==a?b:a;
        assertTrue(VenueLife.preparing(t,morning,470));
        assertTrue(VenueLife.scheduled(t,morning,s.day,497));
        assertTrue(VenueLife.scheduled(t,evening,s.day,1199));
        assertFalse(GeoProjection.serviceAccessible(t,s,p));
        morning.place=p;morning.activity="WORKING";
        assertEquals(2,VenueLife.staffCount(t,p));
        assertEquals(1,VenueLife.dutyCount(t,s,p));
        assertTrue(GeoProjection.serviceAccessible(t,s,p));
        morning.activity="SLEEPING";
        assertFalse(GeoProjection.serviceAccessible(t,s,p));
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
