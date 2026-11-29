package com.holovin.npclife;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class OccupiedVehicleTest {
    @Test void transfersActualCarAndRecordsDriverAsWitness(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        var driver=PopulationGenerator.add(t,1).get(0);
        driver.age=32;driver.place=TownLife.Place.CENTRO;
        driver.destination=TownLife.Place.PARK;driver.travelRemaining=4;driver.activity="TRAVELING";
        t.industryStocks.put(NpcTransportLife.ENABLED,1);
        NpcTransportLife.set(t,driver,"initialized",1);
        NpcTransportLife.set(t,driver,"owned",1);
        NpcTransportLife.set(t,driver,"fuel",4);
        NpcTransportLife.set(t,driver,"condition",72);
        NpcTransportLife.set(t,driver,"mode",NpcTransportLife.CAR);
        var events=new ArrayList<TownLife.Event>();
        var observations=new ArrayList<TownLife.Observation>();
        VehicleTheftLife.takeOccupied(t,s,driver,TownLife.Place.PARK,events,observations,Set.of());
        assertTrue(VehicleTheftLife.active(t));
        assertEquals(4,VehicleTheftLife.get(t,"fuel"));
        assertEquals(72,VehicleTheftLife.get(t,"condition"));
        assertTrue(VehicleTheftLife.missing(t,driver));
        assertEquals(0,driver.travelRemaining);
        assertEquals(NpcTransportLife.WALK,NpcTransportLife.mode(t,driver));
        assertTrue(observations.stream().anyMatch(o->o.witnessId().equals(driver.id)));
        assertEquals("REPORTED",JusticeLife.view(t,s).status());
        assertFalse(JusticeLife.sufficientEvidence(t));
        NpcTransportLife.rememberDisplaced(t,driver,s,-123.25,44.5);
        var copy=t.copy();var saved=copy.get(driver.id);
        assertTrue(NpcTransportLife.displaced(copy,saved,s));
        assertEquals(-123.25,NpcTransportLife.displacedX(copy,saved),.001);
        s.minute+=5;assertFalse(NpcTransportLife.displaced(copy,saved,s));
        assertThrows(IllegalArgumentException.class,()->VehicleTheftLife.takeOccupied(t,s,driver,TownLife.Place.PARK,events,observations,Set.of()));
    }
}
