package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class AutoPartsLifeTest {
    @Test void distinctPartProductionPurchaseAndRepairConserveResources(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);t.industryStocks.put(NpcTransportLife.ENABLED,1);
        var c=PopulationGenerator.add(t,1).getFirst();c.alive=true;c.age=30;c.money=100;c.place=WORKSHOP;c.travelRemaining=0;
        NpcTransportLife.set(t,c,"initialized",1);NpcTransportLife.set(t,c,"owned",1);
        NpcTransportLife.set(t,c,"parked",WORKSHOP.ordinal()+1);NpcTransportLife.set(t,c,"condition",40);
        String key=VehicleDamageLife.resident(c.generationIndex);
        t.industryStocks.put(key+"engine",65);t.industryStocks.put(key+"brakes",50);
        var part=AutoPartsLife.preferred(t,c);
        assertEquals("engine",part.id());
        t.industryStocks.put(IndustryLife.FACTORY_PARTS,2);
        t.employerFunds.put("technician",100);t.employerFunds.put("machinist",10);
        assertTrue(AutoPartsLife.manufacture(t,part));
        assertEquals(0,t.industryStocks.get(IndustryLife.FACTORY_PARTS));
        assertFalse(AutoPartsLife.manufacture(t,part));
        assertTrue(AutoPartsLife.purchase(t,part));
        assertEquals(82,t.employerFunds.get("technician"));assertEquals(28,t.employerFunds.get("machinist"));
        assertTrue(WorkshopQueueLife.request(t,s,c));
        assertEquals(part,AutoPartsLife.quoted(t.copy(),c));
        for(int i=0;i<part.minutes();i++){WorkshopQueueLife.advanceCar(t,s,c);if(i<part.minutes()-1)s.minute++;}
        assertEquals(50,c.money);assertEquals(132,t.employerFunds.get("technician"));
        assertEquals(0,VehicleDamageLife.get(t,key,"engine"));
        assertEquals(50,VehicleDamageLife.get(t,key,"brakes"));
        assertEquals(0,AutoPartsLife.stock(t,"workshop",part));
        assertEquals(0,NpcTransportLife.get(t,c,"repair-since"));
    }
}
