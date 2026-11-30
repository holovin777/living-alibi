package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeoGarageTest {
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
