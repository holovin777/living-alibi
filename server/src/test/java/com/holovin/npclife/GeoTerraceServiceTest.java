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
        assertTrue(GeoTerraceService.choices(t,s,false).isEmpty());
        worker.activity="AT_HOME";
        assertTrue(GeoTerraceService.choices(t,s,true).isEmpty());
        worker.activity="WORKING";
        assertTrue(GeoTerraceService.choices(t,s,true).stream().anyMatch(o->o.id().equals("local-terrace-espresso")));
        GeoTerraceService.perform(t,s,"local-terrace-espresso",true);
        assertEquals(19,t.player.money);assertEquals(35,t.player.fatigue);
        assertEquals(0,CafeLife.stock(t));assertEquals(before+1,t.employerFunds.get(CafeLife.ACCOUNT));
        assertThrows(IllegalArgumentException.class,()->GeoTerraceService.perform(t,s,"local-terrace-espresso",true));
        s.minute=1260;
        assertTrue(GeoTerraceService.choices(t,s,true).isEmpty());
    }
}
