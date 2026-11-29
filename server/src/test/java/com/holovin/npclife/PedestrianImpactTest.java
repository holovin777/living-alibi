package com.holovin.npclife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PedestrianImpactTest {
    @Test void sweptContactDoesNotHitAdjacentSidewalk(){
        var a=new GeoProjection.Point(0,0);
        var b=new GeoProjection.Point(0,-8);
        assertTrue(GameSession.pedestrianContact(a,b,new GeoProjection.Point(0,-4),0,.92,2));
        assertFalse(GameSession.pedestrianContact(a,b,new GeoProjection.Point(2,-4),0,.92,2));
        assertFalse(GameSession.pedestrianContact(a,a,new GeoProjection.Point(0,0),0,.92,2));
    }
    @Test void emergencyCrewTransportsActualInjuredResident(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);var c=PopulationGenerator.add(t,1).get(0);
        c.age=32;c.health=70;c.place=TownLife.Place.PARK;
        c.destination=c.place;c.travelRemaining=0;
        t.industryStocks.put(FuelLife.STOCK,48);
        t.employerFunds.put("city-maintenance",1000);
        PedestrianEmergencyLife.request(t,s,c);
        PedestrianEmergencyLife.tick(t,s);
        assertEquals(c,PedestrianEmergencyLife.patient(t));
        assertEquals(TownLife.Place.PARK,PedestrianEmergencyLife.pickup(t));
        assertTrue(PedestrianImpactLife.fallen(t,s,c));
        var saved=t.copy();
        assertEquals(c.id,PedestrianEmergencyLife.patient(saved).id);
        s.minute+=AmbulanceLife.responseMinutes(TownLife.Place.PARK);
        PedestrianEmergencyLife.tick(t,s);
        assertTrue(PedestrianEmergencyLife.transporting(t));
        s.minute+=AmbulanceLife.tripMinutes(TownLife.Place.PARK);
        PedestrianEmergencyLife.tick(t,s);
        assertNull(PedestrianEmergencyLife.patient(t));
        assertEquals(TownLife.Place.CLINIC,c.place);
        assertEquals(85,c.health);
        assertFalse(PedestrianImpactLife.fallen(t,s,c));
        assertTrue(FuelLife.stock(t)<48);
    }
    @Test void fatalInjuryEndsResidentLife(){
        var s=new WorldState();var t=TownLife.create(s);
        var c=PopulationGenerator.add(t,1).get(0);c.health=5;
        assertTrue(PedestrianImpactLife.strike(t,s,c,30));
        assertFalse(c.alive);assertEquals(0,c.health);
        assertEquals("DECEASED",c.activity);
        assertFalse(PedestrianImpactLife.strike(t,s,c,30));
    }
    @Test void injuryPersistsAndRepeatedContactDoesNotStack(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);var c=t.get("marco");c.health=100;
        assertTrue(PedestrianImpactLife.strike(t,s,c,30));
        assertTrue(c.health<100);
        int remaining=c.health;
        assertFalse(PedestrianImpactLife.strike(t,s,c,30));
        assertEquals(remaining,c.health);
        var copy=t.copy();
        assertTrue(PedestrianImpactLife.fallen(copy,s,copy.get("marco")));
        s.minute+=15;
        assertFalse(PedestrianImpactLife.fallen(copy,s,copy.get("marco")));
    }
}
