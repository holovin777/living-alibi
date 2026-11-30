package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class GeoGarageTest {
    @Test void openGarageAllowsEntryButClosedGateAndWallsStopVehicle(){
        var center=new GeoProjection.Point(0,0);
        var space=new GeoFreeSpace();
        var good=new GeoDrive(false,"unused");good.enableFree(new GeoProjection.Point(0,6),0);
        var closed=good.copy();
        for(int i=0;i<60;i++){
            good.arcadeStep(space,"step",0,.1,2,List.of(),GeoGarage.obstacles(center,true,false));
            closed.arcadeStep(space,"step",0,.1,2,List.of(),GeoGarage.obstacles(center,false,false));
        }
        assertTrue(good.position(null).z()<2);
        assertTrue(closed.position(null).z()>5);
        assertTrue(closed.buildingImpact);
        assertTrue(GeoGarage.fitsInside(center,new GeoProjection.Point(.3,.3),0));
        assertFalse(GeoGarage.fitsInside(center,new GeoProjection.Point(0,2),0));
        assertTrue(GeoGarage.obstacles(center,true,false).stream().anyMatch(o->GeoDrive.overlaps(new GeoProjection.Point(2,0),0,2,.92,o)));
    }
    @Test void gateAndExactCarPoseSurviveCopy(){
        var t=TownLife.create(new WorldState());
        t.player.ownsHouse=true;t.player.place=HousingLife.HOUSE_DISTRICT;t.player.carPlace=HousingLife.HOUSE_DISTRICT;
        var center=new GeoProjection.Point(123,456);
        assertFalse(GeoGarage.open(t));
        t.industryStocks.put(GeoGarage.doorKey(t),1);
        VehicleParkingLife.save(t,center.x(),center.z(),0);
        var saved=t.copy();
        assertTrue(GeoGarage.open(saved));assertTrue(GeoGarage.parked(saved,center));
        var entry=GeoGarage.entrance(center);
        VehicleParkingLife.save(saved,entry.x(),entry.z(),0);
        assertFalse(GeoGarage.parked(saved,center));
        assertTrue(GeoGarage.parked(t,center));
    }
}
