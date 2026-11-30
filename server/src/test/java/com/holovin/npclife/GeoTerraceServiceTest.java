package com.holovin.npclife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeoTerraceServiceTest {
    @Test void paidOrderRequiresSeatStaffAndStock(){
        var s=new WorldState();s.day=2;s.minute=600;
        // Select a clear weather day, independent of the seasonal weather seed.
        while(WeatherLife.at(s.day,s.minute).raining()||WeatherLife.at(s.day,s.minute).snowing())s.day++;
        var t=TownLife.create(s);
        t.player.money=20;t.player.fatigue=40;
        var worker=t.get("marco");
        worker.alive=true;worker.employed=true;worker.occupation="Barista";
        worker.workplace=TownLife.Place.CAFE;worker.place=worker.workplace;
        worker.travelRemaining=0;worker.activity="WORKING";worker.sickUntilDay=0;
        t.industryStocks.put(CafeLife.STOCK,1);
        int before=t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0);
        assertTrue(GeoTerraceService.choices(t,s,"").isEmpty());
        worker.activity="AT_HOME";
        assertTrue(GeoTerraceService.choices(t,s,"table:-1").isEmpty());
        worker.activity="WORKING";
        assertTrue(GeoTerraceService.choices(t,s,"table:-1").stream().anyMatch(o->o.id().equals("local-terrace-espresso")));
        GeoTerraceService.perform(t,s,"local-terrace-espresso","table:-1");
        assertEquals(20,t.player.money);assertEquals(40,t.player.fatigue);
        assertEquals(1,CafeLife.stock(t));assertEquals(before,t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0));
        assertEquals("table:-1",GeoTerraceService.reservedSeat(t.copy(),s));
        assertThrows(IllegalArgumentException.class,()->GeoTerraceService.perform(t,s,"local-terrace-collect","table:-1"));
        t.industryStocks.put(StaffingLife.ENABLED,1);
        t.industryStocks.put(CafePricingLife.key(CafeLife.ACCOUNT,"espresso","price"),4);
        assertEquals(4,CafePricingLife.price(t,"espresso"));
        s.minute+=GeoTerraceService.PREPARE;
        assertThrows(IllegalArgumentException.class,()->GeoTerraceService.perform(t,s,"local-terrace-collect","table:1"));
        GeoTerraceService.perform(t,s,"local-terrace-collect","table:-1");
        assertEquals(19,t.player.money);assertEquals(35,t.player.fatigue);
        assertEquals(0,CafeLife.stock(t));assertEquals(before+1,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals("table:-1",GeoTerraceService.cleanup(t.copy(),s).seat());
        assertThrows(IllegalArgumentException.class,()->GeoTerraceService.perform(t,s,"local-terrace-collect","table:-1"));
        t.industryStocks.put(CafeLife.shelfKey(CafeLife.ACCOUNT,"water"),2);
        GeoTerraceService.perform(t,s,"local-terrace-water","table:-1");
        GeoTerraceService.perform(t,s,"local-terrace-cancel","table:-1");
        assertEquals(19,t.player.money);assertEquals(2,CafeLife.shelf(t,CafeLife.ACCOUNT,"water"));
        GeoTerraceService.perform(t,s,"local-terrace-water","table:-1");
        s.minute+=GeoTerraceService.PREPARE+GeoTerraceService.HOLD;
        assertNull(GeoTerraceService.pending(t,s));
        assertEquals(19,t.player.money);
        s.minute=1260;
        assertTrue(GeoTerraceService.choices(t,s,"table:-1").isEmpty());
    }
}
