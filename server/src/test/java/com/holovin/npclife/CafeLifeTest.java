package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CafeLifeTest {
    @Test void inventoryAndPaidRestockPersistInTownCopy(){
        var s=new WorldState();var t=TownLife.create(s);
        t.industryStocks.put(CafeLife.STOCK,1);
        t.employerFunds.put(CafeLife.ACCOUNT,3);
        int before=t.employerFunds.getOrDefault(CafeLife.SUPPLIER,0);
        CafeLife.consume(t);
        assertEquals(0,CafeLife.stock(t.copy()));
        assertThrows(IllegalArgumentException.class,()->CafeLife.consume(t));
        assertEquals(3,CafeLife.restock(t,24));
        assertEquals(3,CafeLife.stock(t));
        assertEquals(0,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals(before+3,t.employerFunds.get(CafeLife.SUPPLIER));
        assertEquals(0,CafeLife.restock(t,24));
    }
    @Test void staffedCafeNeedsAnActualPresentBarista(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        for(var c:t.people.values())if("Barista".equals(c.occupation))c.activity="AT_HOME";
        assertFalse(CafeLife.open(t,s));
        var c=t.get("marco");
        c.alive=true;c.employed=true;c.occupation="Barista";c.workplace=TownLife.Place.CAFE;
        c.place=TownLife.Place.CAFE;c.travelRemaining=0;c.activity="WORKING";
        assertEquals(1,CafeLife.onDuty(t,s));
        assertTrue(CafeLife.open(t,s));
        c.travelRemaining=1;
        assertFalse(CafeLife.open(t,s));
        s.minute=1260;
        assertFalse(CafeLife.open(t,s));
    }
}
