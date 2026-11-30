package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class ResidentialParkingLifeTest {
    @Test void physicalGateAndOccupiedBaysBlockVehicles(){
        var c=new GeoProjection.Point(0,0);
        var space=new GeoFreeSpace();
        var open=new GeoDrive(false,"unused");
        open.enableFree(new GeoProjection.Point(0,8),0);
        var closed=open.copy();
        for(int i=0;i<180;i++){
            open.arcadeStep(space,"step",0,.1,3,java.util.List.of(),GeoResidentialParking.layoutObstacles(c,true,java.util.List.of(1)));
            closed.arcadeStep(space,"step",0,.1,3,java.util.List.of(),GeoResidentialParking.layoutObstacles(c,false,java.util.List.of(1)));
        }
        assertTrue(open.position(null).z()<-11);
        assertTrue(closed.position(null).z()>3);
        assertTrue(GeoResidentialParking.layoutObstacles(c,true,java.util.List.of(1)).stream()
            .anyMatch(o->GeoDrive.overlaps(new GeoProjection.Point(-6,-16),Math.PI/2,2,.92,o)));
        assertFalse(GeoResidentialParking.layoutObstacles(c,true,java.util.List.of()).stream()
            .anyMatch(o->GeoDrive.overlaps(new GeoProjection.Point(-6,-16),Math.PI/2,2,.92,o)));
    }
    @Test void physicalParkingRemainsAccessibleAndSurvivesExpiry(){
        var s=new WorldState();s.day=3;s.minute=370;
        var t=TownLife.create(s);t.player.money=100;t.player.carPlace=NORTH_RESIDENCES;
        t.industryStocks.put(StaffingLife.ENABLED,1);
        assertTrue(ResidentialParkingLife.rentPlayer(t,NORTH_RESIDENCES,s));
        int h=ResidentialParkingLife.player(t),i=ResidentialParkingLife.slot(t,NORTH_RESIDENCES,h);
        ResidentialParkingLife.set(t,NORTH_RESIDENCES,i,"stored",2);
        VehicleParkingLife.save(t,100,200,0);
        assertFalse(ResidentialParkingLife.stored(t));
        assertNotNull(VehicleParkingLife.view(t));
        s.day+=7;ResidentialParkingLife.tick(t,s);
        assertEquals(i,ResidentialParkingLife.slot(t,NORTH_RESIDENCES,h));
        assertFalse(ResidentialParkingLife.active(t,NORTH_RESIDENCES,h,s.day));
        assertEquals(2,ResidentialParkingLife.get(t,NORTH_RESIDENCES,i,"stored"));
    }
    @Test void finiteReservationsAndStoredVehicleSurviveExpiry(){
        var s=new WorldState();s.day=3;s.minute=370;
        var t=TownLife.create(s);t.player.money=100;t.player.carPlace=NORTH_RESIDENCES;
        t.industryStocks.put(StaffingLife.ENABLED,1);
        assertTrue(ResidentialParkingLife.rentPlayer(t,NORTH_RESIDENCES,s));assertEquals(86,t.player.money);
        int h=ResidentialParkingLife.player(t),i=ResidentialParkingLife.slot(t,NORTH_RESIDENCES,h);
        ResidentialParkingLife.set(t,NORTH_RESIDENCES,i,"stored",1);
        assertTrue(ResidentialParkingLife.stored(t));
        for(int j=1;j<=5;j++)ResidentialParkingLife.reserve(t,NORTH_RESIDENCES,1000+j,s.day);
        assertEquals(-1,ResidentialParkingLife.free(t,NORTH_RESIDENCES));
        assertFalse(ResidentialParkingLife.canRent(t,NORTH_RESIDENCES,2000,s.day));
        var saved=t.copy();s.day+=7;ResidentialParkingLife.tick(saved,s);
        assertTrue(ResidentialParkingLife.stored(saved));
        assertFalse(ResidentialParkingLife.active(saved,NORTH_RESIDENCES,h,s.day));
        assertThrows(IllegalArgumentException.class,()->TowServiceLife.requireAvailable(saved,"car"));
        assertTrue(ResidentialParkingLife.rentPlayer(saved,NORTH_RESIDENCES,s));
        assertEquals(i,ResidentialParkingLife.slot(saved,NORTH_RESIDENCES,h));
    }
}
