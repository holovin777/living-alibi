package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class DiningManagementLifeTest {
    @Test void pricesChangeOnlyWithPresentEmployeeAndActualDemand(){
        var s=new WorldState();s.day=2;s.minute=720;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        var c=t.get("marco");
        c.alive=true;c.employed=true;c.age=30;c.occupation="Pizzaiolo";
        c.workplace=PIZZERIA;c.place=PIZZERIA;c.travelRemaining=0;c.activity="WORKING";
        t.retailStock.put("pizza",12);
        DiningManagementLife.tick(t,s);
        assertEquals(7,VenueLife.offers(t,PIZZERIA).getFirst().price());
        s.day++;
        c.activity="AT_HOME";
        DiningManagementLife.tick(t,s);
        assertEquals(7,VenueLife.offers(t,PIZZERIA).getFirst().price());
        c.activity="WORKING";
        DiningManagementLife.tick(t,s);
        assertEquals(6,VenueLife.offers(t,PIZZERIA).getFirst().price());
        DiningManagementLife.tick(t,s);
        assertEquals(6,VenueLife.offers(t,PIZZERIA).getFirst().price());
        for(int i=0;i<8;i++)DiningManagementLife.sale(t,PIZZERIA,6);
        t.retailStock.put("pizza",2);
        s.day++;
        DiningManagementLife.tick(t,s);
        assertEquals(7,VenueLife.offers(t.copy(),PIZZERIA).getFirst().price());
        assertEquals(48,t.industryStocks.get(DiningManagementLife.key(PIZZERIA,"last-revenue")));
        assertEquals(3,VenueLife.offers(t,GELATERIA).getFirst().price());
    }
}
