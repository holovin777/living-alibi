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
