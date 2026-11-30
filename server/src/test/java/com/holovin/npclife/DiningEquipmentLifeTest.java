package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class DiningEquipmentLifeTest {
    @Test void upgradeConsumesMetalsAndCashAndRaisesRealProductionCapacity(){
        var s=new WorldState();s.day=8;s.minute=720;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        t.employerFunds.put("pizzeria",300);
        t.employerFunds.put("machinist",100);
        t.industryStocks.put(IndustryLife.FACTORY_STEEL,2);
        t.industryStocks.put(IndustryLife.FACTORY_COPPER,0);
        int capacity=FoodSupplyLife.capacity(t,"pizza");
        assertFalse(DiningEquipmentLife.invest(t,s,PIZZERIA,10,80));
        t.industryStocks.put(IndustryLife.FACTORY_COPPER,1);
        assertFalse(DiningEquipmentLife.invest(t,s,PIZZERIA,2,80));
        assertTrue(DiningEquipmentLife.invest(t,s,PIZZERIA,10,80));
        assertEquals(240,t.employerFunds.get("pizzeria"));
        assertEquals(160,t.employerFunds.get("machinist"));
        assertEquals(0,t.industryStocks.get(IndustryLife.FACTORY_STEEL));
        assertEquals(0,t.industryStocks.get(IndustryLife.FACTORY_COPPER));
        assertEquals(capacity+8,FoodSupplyLife.capacity(t.copy(),"pizza"));
        assertEquals(3,DiningEquipmentLife.batch(t,"pizza"));
        assertEquals(2,DiningEquipmentLife.batch(t,"gelato"));
        t.retailStock.put("pizza",capacity);
        t.retailStock.put("flour",3);
        t.retailStock.put("vegetables",3);
        assertEquals(3,FoodSupplyLife.prepare(t,"pizza",DiningEquipmentLife.batch(t,"pizza")));
        assertEquals(capacity+3,t.retailStock.get("pizza"));
        assertEquals(0,t.retailStock.get("flour"));
        assertEquals(0,FoodSupplyLife.prepare(t,"pizza",3));
        t.industryStocks.put(IndustryLife.FACTORY_STEEL,2);
        t.industryStocks.put(IndustryLife.FACTORY_COPPER,1);
        assertFalse(DiningEquipmentLife.invest(t,s,PIZZERIA,10,80));
    }
}
