package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class PlayerAutoPartsLifeTest {
    @Test void partPurchaseAndTimedInstallationPersistAndDoNotRepairOtherComponents(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        t.player.place=WORKSHOP;t.player.carPlace=WORKSHOP;t.player.money=100;t.player.carCondition=50;
        var m=t.get("marco");m.alive=true;m.employed=true;m.occupation="Mechanic";m.place=WORKSHOP;m.workplace=WORKSHOP;m.travelRemaining=0;m.activity="WORKING";
        var part=AutoPartsLife.PARTS.stream().filter(p->p.id().equals("engine")).findFirst().orElseThrow();
        t.industryStocks.put(AutoPartsLife.key("workshop",part),1);
        String key=VehicleDamageLife.own(t);
        t.industryStocks.put(key+"engine",60);t.industryStocks.put(key+"brakes",50);
        int before=t.employerFunds.getOrDefault("technician",0);
        assertTrue(PlayerAutoPartsLife.buy(t,s,part));
        assertEquals(100-PlayerAutoPartsLife.price(part),t.player.money);
        assertEquals(before+PlayerAutoPartsLife.price(part),t.employerFunds.get("technician"));
        assertFalse(PlayerAutoPartsLife.buy(t,s,part));
        assertTrue(PlayerAutoPartsLife.start(t,s,part));
        assertFalse(PlayerAutoPartsLife.finish(t,s));
        t=t.copy();s.minute+=PlayerAutoPartsLife.minutes(part);
        assertTrue(PlayerAutoPartsLife.finish(t,s));assertFalse(PlayerAutoPartsLife.finish(t,s));
        assertEquals(0,VehicleDamageLife.get(t,key,"engine"));
        assertEquals(50,VehicleDamageLife.get(t,key,"brakes"));
        assertEquals(0,PlayerAutoPartsLife.carried(t,part));
        assertEquals(60,t.player.carCondition);
    }
}
