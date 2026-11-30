package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CafeLifeTest {
    @Test void independentShelvesConserveGoodsAndCash(){
        var t=TownLife.create(new WorldState());
        String second="test-cafe";
        t.employerFunds.put(second,5);
        t.employerFunds.put(CafeLife.LEGACY_ACCOUNT,100);
        t.retailStock.put("bread",10);
        int central=CafeLife.shelf(t,CafeLife.ACCOUNT,"bread");
        assertEquals(2,CafeLife.buyShelf(t,second,"bread",10));
        assertEquals(1,t.employerFunds.get(second));
        assertEquals(104,t.employerFunds.get(CafeLife.LEGACY_ACCOUNT));
        assertEquals(8,t.retailStock.get("bread"));
        assertEquals(2,CafeLife.shelf(t.copy(),second,"bread"));
        assertEquals(central,CafeLife.shelf(t,CafeLife.ACCOUNT,"bread"));
        CafeLife.takeShelf(t,second,"bread");
        CafeLife.takeShelf(t,second,"bread");
        assertThrows(IllegalArgumentException.class,()->CafeLife.takeShelf(t,second,"bread"));
        assertEquals(0,CafeLife.buyShelf(t,second,"bread",10));
    }
    @Test void inventoryAndPaidRestockPersistInTownCopy(){
        var s=new WorldState();var t=TownLife.create(s);
        t.industryStocks.put(CafeLife.STOCK,1);
        t.employerFunds.put(CafeLife.ACCOUNT,3);
        int before=t.employerFunds.getOrDefault(CafeLife.SUPPLIER,0);
        CafeLife.consume(t);
        assertEquals(0,CafeLife.stock(t.copy()));
        assertThrows(IllegalArgumentException.class,()->CafeLife.consume(t));
        assertEquals(3,CafeLife.restock(t,24));
        assertEquals(3,CafeLife.stock(t));
        assertEquals(0,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals(before+3,t.employerFunds.get(CafeLife.SUPPLIER));
        assertEquals(0,CafeLife.restock(t,24));
    }
    @Test void separateCafeAccountConservesExistingCashAndPaysRealWages(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        t.employerFunds.remove(CafeLife.ACCOUNT);
        t.employerFunds.put(CafeLife.LEGACY_ACCOUNT,1000);
        CafeLife.ensure(t);
        assertEquals(200,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals(800,t.employerFunds.get(CafeLife.LEGACY_ACCOUNT));
        t.employerFunds.put(CafeLife.ACCOUNT,0);
        CafeLife.ensure(t);
        assertEquals(0,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals(800,t.employerFunds.get(CafeLife.LEGACY_ACCOUNT));
        t.industryStocks.put(StaffingLife.ENABLED,1);
        t.employerFunds.put(CafeLife.ACCOUNT,10);
        var worker=t.get("marco");
        worker.occupation="Barista";worker.workplace=TownLife.Place.CAFE;
        int cash=worker.money,wage=BusinessManagementLife.wage(t,CafeLife.ACCOUNT);
        assertTrue(BusinessSolvencyLife.payHour(t,worker,s));
        assertEquals(cash+wage,worker.money);
        assertEquals(10-wage,t.employerFunds.get(CafeLife.ACCOUNT));
        assertEquals(800,t.employerFunds.get(CafeLife.LEGACY_ACCOUNT));
        assertTrue(BusinessSolvencyLife.accounts(t).contains(CafeLife.ACCOUNT));
        assertTrue(BusinessSolvencyLife.payHour(t,worker,s));
        assertEquals(cash+wage,worker.money);
    }
    @Test void guestsPayOnceAndCannotBuyWithoutStaff(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        var worker=t.get("marco");
        worker.alive=true;worker.employed=true;worker.occupation="Barista";
        worker.workplace=TownLife.Place.CAFE;worker.place=worker.workplace;
        worker.travelRemaining=0;worker.activity="AT_HOME";
        var guest=t.get("elena");
        guest.alive=true;guest.age=30;guest.place=TownLife.Place.CAFE;
        guest.travelRemaining=0;guest.activity="FREE_TIME";guest.money=20;
        guest.thirst=0;guest.hunger=0;guest.fatigue=40;
        t.industryStocks.put(CafeLife.STOCK,1);
        int before=t.employerFunds.getOrDefault(CafeLife.ACCOUNT,0);
        assertEquals(0,CafeLife.customers(t,s));
        worker.activity="WORKING";
        assertEquals(1,CafeLife.customers(t,s));
        assertEquals(19,guest.money);assertEquals(35,guest.fatigue);
        assertEquals(0,CafeLife.stock(t));
        assertEquals(before+1,t.employerFunds.get(CafeLife.ACCOUNT));
        s.minute=615;
        guest.thirst=50;
        assertEquals(0,CafeLife.customers(t,s));
        assertEquals(19,guest.money);
    }
    @Test void staffedCafeNeedsAnActualPresentBarista(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        for(var c:t.people.values())if("Barista".equals(c.occupation))c.activity="AT_HOME";
        assertFalse(CafeLife.open(t,s));
        var c=t.get("marco");
        c.alive=true;c.employed=true;c.occupation="Barista";c.workplace=TownLife.Place.CAFE;
        c.place=TownLife.Place.CAFE;c.travelRemaining=0;c.activity="WORKING";
        assertEquals(1,CafeLife.onDuty(t,s));
        assertTrue(CafeLife.open(t,s));
        c.travelRemaining=1;
        assertFalse(CafeLife.open(t,s));
        s.minute=1260;
        assertFalse(CafeLife.open(t,s));
    }
}
