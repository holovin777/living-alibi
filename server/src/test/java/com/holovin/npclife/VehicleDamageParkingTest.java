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
    @Test void mechanicalWearPersistsAndAffectsIndependentDrivingFactors(){
        var town=TownLife.create(new WorldState());
        String key=VehicleDamageLife.own(town);
        VehicleDamageLife.travel(town,key,20);
        var view=VehicleDamageLife.view(town.copy(),key);
        assertEquals(40,view.engine());assertEquals(20,view.gearbox());
        assertEquals(40,view.brakes());assertEquals(20,view.suspension());
        assertEquals(20,view.battery());assertEquals(20,view.electronics());
        assertEquals(0,view.front());
        var space=new GeoFreeSpace();
        var healthy=new GeoDrive(false,"unused");healthy.enableFree(new GeoProjection.Point(0,0),0);
        var worn=healthy.copy();worn.mechanical=view;
        for(int i=0;i<30;i++){
            healthy.arcadeStep(space,"step",0,.1,20);
            worn.arcadeStep(space,"step",0,.1,20);
        }
        assertTrue(worn.speed<healthy.speed);
        healthy.speed=8;worn.speed=8;
        healthy.arcadeStep(space,"brake",0,.2,20);
        worn.arcadeStep(space,"brake",0,.2,20);
        assertTrue(worn.speed>healthy.speed);
        VehicleDamageLife.serviceMechanical(town,key,30);
        assertEquals(10,VehicleDamageLife.view(town,key).engine());
        assertEquals(0,VehicleDamageLife.view(town,key).gearbox());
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
