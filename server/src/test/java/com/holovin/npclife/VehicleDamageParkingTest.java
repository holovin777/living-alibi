package com.holovin.npclife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VehicleDamageParkingTest {
    @Test void partsRemainIndependentAndRepairClearsThem(){
        var t=TownLife.create(new WorldState());
        String own=VehicleDamageLife.own(t);
        VehicleDamageLife.collision(t,own,20,false,.8);
        var damage=VehicleDamageLife.view(t,own);
        assertEquals(40,damage.front());
        assertEquals(20,damage.right());
        assertEquals(0,damage.rear());
        assertEquals(2,damage.tires());
        assertEquals(40,damage.glass());
        VehicleDamageLife.collision(t,own,20,true,-.8);
        var saved=t.copy();
        assertEquals(6,VehicleDamageLife.view(saved,own).tires());
        assertTrue(VehicleDamageLife.tireGrip(6)<VehicleDamageLife.tireGrip(2));
        assertEquals(VehicleDamageLife.NONE,VehicleDamageLife.view(saved,VehicleDamageLife.resident(3)));
        VehicleDamageLife.repair(saved,own);
        assertEquals(VehicleDamageLife.NONE,VehicleDamageLife.view(saved,own));
    }
    @Test void parkedPosePreservesCoordinatesAndIsInvalidatedByDistrictChange(){
        var t=TownLife.create(new WorldState());
        t.player.carPlace=TownLife.Place.PARK;
        VehicleParkingLife.save(t,-123.456,89.125,-1.25);
        var saved=t.copy();
        var pose=VehicleParkingLife.view(saved);
        assertNotNull(pose);
        assertEquals(-123.456,pose.x(),.001);
        assertEquals(89.125,pose.z(),.001);
        assertEquals(-1.25,pose.heading(),.0001);
        saved.player.carPlace=TownLife.Place.CENTRO;
        assertNull(VehicleParkingLife.view(saved));
        VehicleParkingLife.clear(t);
        assertNull(VehicleParkingLife.view(t));
    }
    @Test void puncturesReduceSpeedAndBraking(){
        var space=new GeoFreeSpace();
        var good=new GeoDrive(false,"unused");
        good.enableFree(new GeoProjection.Point(0,0),0);
        var damaged=good.copy();damaged.tireMask=3;
        for(int i=0;i<200;i++){
            good.arcadeStep(space,"step",0,.1,20);
            damaged.arcadeStep(space,"step",0,.1,20);
        }
        assertTrue(damaged.speed<good.speed);
        good.speed=8;damaged.speed=8;
        good.arcadeStep(space,"brake",0,.2,20);
        damaged.arcadeStep(space,"brake",0,.2,20);
        assertTrue(damaged.speed>good.speed);
    }
}
