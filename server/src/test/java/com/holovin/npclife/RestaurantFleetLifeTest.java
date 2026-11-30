package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class RestaurantFleetLifeTest {
    @Test void conditionPersistsAndWorkshopConsumesCashAndParts(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        var source=RestaurantSupplyLife.FARM_SOURCE;
        assertEquals(100,RestaurantFleetLife.condition(t,source));
        for(int i=0;i<13;i++)RestaurantFleetLife.completeTrip(t,source);
        assertEquals(22,RestaurantFleetLife.condition(t.copy(),source));
        assertFalse(RestaurantFleetLife.roadworthy(t,source));
        assertEquals(100,RestaurantFleetLife.condition(t,RestaurantSupplyLife.COOP_SOURCE));
        t.employerFunds.put(RestaurantSupplyLife.CARRIER,100);
        t.industryStocks.put(FuelLife.STOCK,10);
        int fuel=TowServiceLife.units(RestaurantSupplyLife.origin(source))+1;
        t.employerFunds.put("technician",10);
        t.technicalMaterials.put("spare-parts",1);
        var c=t.get("marco");c.alive=true;c.employed=true;c.occupation="Mechanic";
        c.place=WORKSHOP;c.workplace=WORKSHOP;c.travelRemaining=0;c.activity="AT_HOME";
        assertFalse(RestaurantFleetLife.service(t,s,source));
        c.activity="WORKING";
        t.industryStocks.put(RestaurantSupplyLife.key(source,"return"),RestaurantSupplyLife.now(s)+10);
        assertFalse(RestaurantFleetLife.service(t,s,source));
        t.industryStocks.remove(RestaurantSupplyLife.key(source,"return"));
        assertTrue(RestaurantFleetLife.service(t,s,source));
        assertEquals(22,RestaurantFleetLife.condition(t,source));
        assertTrue(RestaurantFleetLife.busy(t,source));
        assertEquals("RECOVERY",RestaurantFleetLife.trip(t,s,source).phase());
        assertEquals(100-27-fuel*FuelLife.PRICE,t.employerFunds.get(RestaurantSupplyLife.CARRIER));
        assertEquals(37,t.employerFunds.get("technician"));
        assertEquals(10-fuel,FuelLife.stock(t));
        assertEquals(0,t.technicalMaterials.get("spare-parts"));
        assertFalse(RestaurantFleetLife.service(t,s,source));
        t=t.copy();c=t.get("marco");
        s.minute+=TowServiceLife.duration(RestaurantSupplyLife.origin(source));
        c.activity="AT_HOME";
        RestaurantFleetLife.advance(t,s,source);
        assertEquals(0,RestaurantFleetLife.get(t,source,"work-minutes"));
        assertEquals("REPAIR",RestaurantFleetLife.trip(t,s,source).phase());
        c.activity="WORKING";
        for(int i=0;i<RestaurantFleetLife.REPAIR;i++){
            RestaurantFleetLife.advance(t,s,source);
            RestaurantFleetLife.advance(t,s,source);
            if(i<RestaurantFleetLife.REPAIR-1)s.minute++;
        }
        assertEquals(52,RestaurantFleetLife.condition(t,source));
        assertTrue(RestaurantFleetLife.roadworthy(t,source));
        assertEquals("SERVICE_RETURN",RestaurantFleetLife.trip(t,s,source).phase());
        s.minute+=RestaurantFleetLife.TRAVEL;
        RestaurantFleetLife.advance(t,s,source);
        assertFalse(RestaurantFleetLife.busy(t,source));
        assertNull(RestaurantFleetLife.trip(t,s,source));
    }
}
