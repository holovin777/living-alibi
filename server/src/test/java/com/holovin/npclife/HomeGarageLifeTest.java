package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class HomeGarageLifeTest {
    @Test void ownedHouseAndToolsAreRequiredAndHomeInstallConsumesOnlyChosenPart(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.player.place=SOUTH_RESIDENCES;t.player.carPlace=SOUTH_RESIDENCES;
        t.player.money=200;t.player.carCondition=50;
        assertFalse(HomeGarageLife.build(t,s));
        t.player.ownsHouse=true;
        assertTrue(HomeGarageLife.build(t,s));assertEquals(120,t.player.money);
        assertFalse(HomeGarageLife.build(t,s));
        var part=AutoPartsLife.PARTS.getFirst();
        assertEquals("brakes",part.id());
        PlayerAutoPartsLife.set(t,"inventory:"+part.id(),1);
        String key=VehicleDamageLife.own(t);t.industryStocks.put(key+"brakes",60);t.industryStocks.put(key+"engine",40);
        assertFalse(PlayerAutoPartsLife.startHome(t,s,part));
        PlayerAutoPartsLife.set(t,"tool:tools",1);
        assertFalse(PlayerAutoPartsLife.startHome(t,s,part));
        PlayerAutoPartsLife.set(t,"tool:jack",1);
        assertTrue(PlayerAutoPartsLife.startHome(t,s,part));
        assertFalse(PlayerAutoPartsLife.finish(t,s));
        t=t.copy();s.minute+=PlayerAutoPartsLife.minutes(part);
        t.player.carPlace=WORKSHOP;assertFalse(PlayerAutoPartsLife.finish(t,s));
        t.player.carPlace=SOUTH_RESIDENCES;assertTrue(PlayerAutoPartsLife.finish(t,s));
        assertEquals(0,VehicleDamageLife.get(t,key,"brakes"));assertEquals(40,VehicleDamageLife.get(t,key,"engine"));
        assertEquals(0,PlayerAutoPartsLife.carried(t,part));
    }
}
