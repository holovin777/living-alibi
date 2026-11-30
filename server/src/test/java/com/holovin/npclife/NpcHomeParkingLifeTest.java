package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class NpcHomeParkingLifeTest {
    @Test void reservationsStayWithOwnersAcrossTravelAndCopy(){
        var s=new WorldState();s.day=3;s.minute=360;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);t.industryStocks.put(NpcTransportLife.ENABLED,1);
        var owners=PopulationGenerator.add(t,10);
        for(var c:owners){
            c.alive=true;c.age=30;c.occupation="Mechanic";c.home=NORTH_RESIDENCES;c.place=NORTH_RESIDENCES;
            NpcTransportLife.set(t,c,"initialized",1);NpcTransportLife.set(t,c,"owned",1);
            NpcTransportLife.set(t,c,"parked",NORTH_RESIDENCES.ordinal()+1);
        }
        NpcHomeParkingLife.tick(t,s);
        assertEquals(8,owners.stream().filter(c->NpcHomeParkingLife.slot(t,c)>=0).count());
        var first=owners.getFirst();int n=NpcHomeParkingLife.slot(t,first);assertTrue(n>=0);
        first.place=WORKSHOP;NpcTransportLife.set(t,first,"parked",WORKSHOP.ordinal()+1);
        var saved=t.copy();s.day++;NpcHomeParkingLife.tick(saved,s);
        assertEquals(n,NpcHomeParkingLife.slot(saved,saved.get(first.id)));
        assertFalse(NpcHomeParkingLife.atHomeParking(saved,saved.get(first.id)));
    }
    @Test void owningCurrentListingIsRequiredForPaidGarage(){
        var t=TownLife.create(new WorldState());
        var c=PopulationGenerator.add(t,1).getFirst();c.alive=true;c.age=30;c.occupation="Mechanic";
        c.home=NORTH_RESIDENCES;c.place=c.home;c.travelRemaining=0;c.money=200;
        NpcTransportLife.set(t,c,"initialized",1);NpcTransportLife.set(t,c,"owned",1);
        assertFalse(NpcHomeParkingLife.equip(t,c));
        var l=HomeMarketLife.LISTINGS.getFirst();c.homeUnit=HomeMarketLife.unit(l);
        t.industryStocks.put(HomeMarketLife.key(l),c.generationIndex);
        assertTrue(NpcHomeParkingLife.equip(t,c));assertEquals(120,c.money);
        assertEquals(l,NpcHomeParkingLife.garage(t,c));assertFalse(NpcHomeParkingLife.equip(t,c));
    }
}
