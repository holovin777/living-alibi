package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CafePricingLifeTest {
    @Test void reviewUsesSalesScarcityAndBoundedMargins(){
        var s=new WorldState();s.day=2;s.minute=390;
        var t=TownLife.create(s);
        assertEquals(1,CafePricingLife.price(t,"espresso"));
        t.industryStocks.put(StaffingLife.ENABLED,1);
        assertEquals(2,CafePricingLife.price(t,"espresso"));
        t.industryStocks.put(CafeLife.STOCK,2);
        for(int i=0;i<10;i++)CafePricingLife.sale(t,"espresso");
        CafePricingLife.review(t,s);
        assertEquals(3,CafePricingLife.price(t.copy(),"espresso"));
        CafePricingLife.review(t,s);
        assertEquals(3,CafePricingLife.price(t,"espresso"));
        s.day++;
        CafePricingLife.review(t,s);
        assertEquals(2,CafePricingLife.price(t,"espresso"));
        assertEquals(3,CafePricingLife.price(t,"bread"));
    }
}
