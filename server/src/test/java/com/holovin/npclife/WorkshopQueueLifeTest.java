package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class WorkshopQueueLifeTest {
    @Test void oneMechanicCannotRepairTwoTrucksAtOnce(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        var mechanic=t.get("marco");mechanic.alive=true;mechanic.employed=true;mechanic.occupation="Mechanic";
        mechanic.workplace=WORKSHOP;mechanic.place=WORKSHOP;mechanic.travelRemaining=0;mechanic.activity="WORKING";
        var a=RestaurantSupplyLife.FARM_SOURCE;var b=RestaurantSupplyLife.COOP_SOURCE;
        int now=RestaurantSupplyLife.now(s);
        for(var source:RestaurantSupplyLife.SOURCES){
            RestaurantFleetLife.set(t,source,"condition",40);
            RestaurantFleetLife.set(t,source,"service-start",now-30);
            RestaurantFleetLife.set(t,source,"workshop-arrival",source==a?now-2:now-1);
        }
        WorkshopQueueLife.tick(t,s);
        assertEquals(1,RestaurantFleetLife.get(t,a,"work-minutes"));
        var bays=WorkshopQueueLife.bays(t,s);
        assertEquals(1,bays.size());
        assertEquals("truck:farm",bays.getFirst().vehicleId());
        assertEquals(mechanic.id,bays.getFirst().mechanicId());
        assertEquals(mechanic.name,bays.getFirst().mechanicName());
        assertNull(bays.getFirst().damage());
        assertEquals(0,bays.getFirst().index());
        assertEquals(0,RestaurantFleetLife.get(t,b,"work-minutes"));
        WorkshopQueueLife.tick(t,s);
        assertEquals(1,RestaurantFleetLife.get(t,a,"work-minutes"));
        t=t.copy();
        for(int i=1;i<30;i++){s.minute++;WorkshopQueueLife.tick(t,s);}
        assertEquals(70,RestaurantFleetLife.condition(t,a));
        assertEquals(40,RestaurantFleetLife.condition(t,b));
        s.minute++;WorkshopQueueLife.tick(t,s);
        assertEquals(1,RestaurantFleetLife.get(t,b,"work-minutes"));
    }
    @Test void residentRepairRequiresPresencePartsAndCompletedWork(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);t.industryStocks.put(NpcTransportLife.ENABLED,1);
        var c=PopulationGenerator.add(t,1).getFirst();c.alive=true;c.age=30;c.money=80;c.place=WORKSHOP;c.travelRemaining=0;
        NpcTransportLife.set(t,c,"initialized",1);NpcTransportLife.set(t,c,"owned",1);
        NpcTransportLife.set(t,c,"parked",WORKSHOP.ordinal()+1);NpcTransportLife.set(t,c,"condition",40);
        var m=t.get("marco");m.alive=true;m.employed=true;m.occupation="Mechanic";m.place=WORKSHOP;m.workplace=WORKSHOP;
        m.activity="WORKING";m.travelRemaining=0;
        t.technicalMaterials.put("spare-parts",1);
        int cash=t.employerFunds.getOrDefault("technician",0);
        assertTrue(WorkshopQueueLife.request(t,s,c));
        for(int i=0;i<30;i++){WorkshopQueueLife.tick(t,s);if(i<29)s.minute++;}
        assertEquals(70,NpcTransportLife.get(t,c,"condition"));
        assertEquals(65,c.money);
        assertEquals(cash+15,t.employerFunds.get("technician"));
        assertEquals(0,t.technicalMaterials.get("spare-parts"));
        assertFalse(WorkshopQueueLife.waiting(t,s,c));
    }
}
