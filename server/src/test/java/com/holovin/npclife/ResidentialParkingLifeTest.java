package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class ResidentialParkingLifeTest {
    @Test void finiteReservationsAndStoredVehicleSurviveExpiry(){
        var s=new WorldState();s.day=3;s.minute=370;
        var t=TownLife.create(s);t.player.money=100;t.player.carPlace=NORTH_RESIDENCES;
        t.industryStocks.put(StaffingLife.ENABLED,1);
        assertTrue(ResidentialParkingLife.rentPlayer(t,NORTH_RESIDENCES,s));assertEquals(86,t.player.money);
        int h=ResidentialParkingLife.player(t),i=ResidentialParkingLife.slot(t,NORTH_RESIDENCES,h);
        ResidentialParkingLife.set(t,NORTH_RESIDENCES,i,"stored",1);
        assertTrue(ResidentialParkingLife.stored(t));
        for(int j=1;j<=5;j++)ResidentialParkingLife.reserve(t,NORTH_RESIDENCES,1000+j,s.day);
        assertEquals(-1,ResidentialParkingLife.free(t,NORTH_RESIDENCES));
        assertFalse(ResidentialParkingLife.canRent(t,NORTH_RESIDENCES,2000,s.day));
        var saved=t.copy();s.day+=7;ResidentialParkingLife.tick(saved,s);
        assertTrue(ResidentialParkingLife.stored(saved));
        assertFalse(ResidentialParkingLife.active(saved,NORTH_RESIDENCES,h,s.day));
        assertThrows(IllegalArgumentException.class,()->TowServiceLife.requireAvailable(saved,"car"));
        assertTrue(ResidentialParkingLife.rentPlayer(saved,NORTH_RESIDENCES,s));
        assertEquals(i,ResidentialParkingLife.slot(saved,NORTH_RESIDENCES,h));
    }
}
