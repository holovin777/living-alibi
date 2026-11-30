package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class RestaurantKitchenLifeTest {
    @Test void mealsRequireIngredientsAndPaidPurchases(){
        var t=TownLife.create(new WorldState());
        t.industryStocks.put(StaffingLife.ENABLED,1);
        t.employerFunds.put("restaurant",20);
        t.employerFunds.put("shop-assistant",100);
        t.retailStock.put("pasta",4);t.retailStock.put("vegetables",2);
        var recipe=RestaurantKitchenLife.RECIPES.getFirst();
        assertEquals(2,RestaurantKitchenLife.prepare(t,recipe,4));
        assertEquals(14,t.employerFunds.get("restaurant"));
        assertEquals(106,t.employerFunds.get("shop-assistant"));
        assertEquals(2,t.retailStock.get("pasta"));
        assertEquals(0,t.retailStock.get("vegetables"));
        var offer=VenueLife.offers(t,RESTAURANT).getFirst();
        assertEquals(2,VenueLife.stock(t.copy(),RESTAURANT,offer));
        VenueLife.takeStock(t,RESTAURANT,offer);
        assertEquals(1,RestaurantKitchenLife.stock(t,"pasta"));
        assertEquals(2,t.retailStock.get("pasta"));
        assertEquals(0,RestaurantKitchenLife.prepare(t,recipe,4));
    }
    @Test void legacyCafeDoesNotDrainRetailAtStartup(){
        var t=TownLife.create(new WorldState());
        assertEquals(480,t.employerFunds.get("shop-assistant"));
        assertEquals(RetailLife.product("bread").capacity(),t.retailStock.get("bread"));
        t.retailStock.put("water",1);
        assertEquals(1,CafeLife.serviceStock(t,"water"));
        CafeLife.takeServiceStock(t,"water");
        assertEquals(0,CafeLife.serviceStock(t,"water"));
    }
}
