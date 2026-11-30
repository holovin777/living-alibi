package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class RestaurantSupplyLifeTest {
    @Test void deliveryReservesRealGoodsAndPaymentThenArrivesOnce(){
        var s=new WorldState();s.day=2;s.minute=690;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        var worker=t.get("marco");worker.alive=true;worker.employed=true;worker.occupation="Warehouse worker";
        worker.place=LOGISTICS_DEPOT;worker.workplace=LOGISTICS_DEPOT;worker.activity="WORKING";worker.travelRemaining=0;
        t.employerFunds.put("restaurant",100);t.employerFunds.put(FarmLife.ACCOUNT,20);
        t.employerFunds.put(FreightLife.JOB,10);t.employerFunds.put(FuelLife.ACCOUNT,0);
        t.industryStocks.put(FuelLife.STOCK,2);FarmLife.set(t,FarmLife.barn("vegetables"),4);FarmLife.set(t,FarmLife.barn("rice"),2);
        assertTrue(RestaurantSupplyLife.dispatch(t,s,RestaurantSupplyLife.FARM_SOURCE));
        assertEquals(86,t.employerFunds.get("restaurant"));
        assertEquals(20,t.employerFunds.get(FarmLife.ACCOUNT));
        assertEquals(0,FarmLife.stock(t,FarmLife.barn("vegetables")));
        assertEquals(0,RestaurantSupplyLife.shelf(t,"vegetables"));
        assertEquals(1,FuelLife.stock(t));
        assertFalse(RestaurantSupplyLife.dispatch(t,s,RestaurantSupplyLife.FARM_SOURCE));
        t=t.copy();
        assertFalse(RestaurantSupplyLife.arrive(t,s,RestaurantSupplyLife.FARM_SOURCE));
        s.minute+=RestaurantSupplyLife.TRANSIT;
        assertTrue(RestaurantSupplyLife.arrive(t,s,RestaurantSupplyLife.FARM_SOURCE));
        assertEquals(30,t.employerFunds.get(FarmLife.ACCOUNT));
        assertEquals(12,t.employerFunds.get(FreightLife.JOB));
        assertEquals(4,RestaurantSupplyLife.shelf(t,"vegetables"));
        assertEquals(2,RestaurantSupplyLife.shelf(t,"rice"));
        assertFalse(RestaurantSupplyLife.arrive(t,s,RestaurantSupplyLife.FARM_SOURCE));
        t.retailStock.put("pasta",2);t.retailStock.put("vegetables",0);
        int before=t.employerFunds.get("restaurant");
        assertEquals(2,RestaurantKitchenLife.prepare(t,RestaurantKitchenLife.RECIPES.getFirst(),2));
        assertEquals(before-2,t.employerFunds.get("restaurant"));
        assertEquals(2,RestaurantSupplyLife.shelf(t,"vegetables"));
        assertEquals(2,RestaurantKitchenLife.stock(t,"pasta"));
    }
}
