package com.holovin.npclife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeoSuspensionTest {
    static void settle(GeoSuspension s,double acceleration,double lateral,int mask){
        for(int i=0;i<240;i++)s.step(1.0/120,acceleration,lateral,0,0,mask,false);
    }
    @Test void loadTransferAndIndependentCopy(){
        var s=new GeoSuspension();
        settle(s,5,0,0);
        assertTrue(s.view().pitch()>0);
        assertTrue(s.view().fl()>s.view().rl());
        var copy=s.copy();
        assertEquals(s.view(),copy.view());
        settle(copy,-8,0,0);
        assertTrue(copy.view().pitch()<0);
        assertTrue(s.view().pitch()>0);
        settle(s,0,5,0);
        assertTrue(s.view().roll()>0);
    }
    @Test void flatTireAndImpactRecover(){
        var s=new GeoSuspension();
        settle(s,0,0,1);
        assertTrue(s.view().fl()<s.view().fr());
        settle(s,0,0,0);
        assertEquals(0,s.view().heave(),.00001);
        s.impact(40,false);
        s.step(1.0/120,0,0,0,0,0,false);
        assertTrue(s.view().fl()<s.view().rl());
        settle(s,0,0,0);
        assertEquals(0,s.view().pitch(),.00001);
    }
}
