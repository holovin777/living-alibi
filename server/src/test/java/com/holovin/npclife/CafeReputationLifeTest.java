package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CafeReputationLifeTest {
    @Test void memoriesAndScoresSurviveCopyAndAvoidRepeatedFeedback(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        var c=t.get("elena");
        c.alive=true;
        assertEquals(60,CafeReputationLife.affinity(t,c));
        CafeReputationLife.feedback(t,c,s.day,20,false);
        int after=CafeReputationLife.affinity(t,c);
        assertTrue(after<60);
        assertEquals(20,CafeReputationLife.rating(t));
        CafeReputationLife.feedback(t,c,s.day,0,false);
        assertEquals(after,CafeReputationLife.affinity(t,c));
        CafeReputationLife.success(t,c,s.day,"espresso",2,false);
        assertTrue(CafeReputationLife.affinity(t,c)>after);
        assertEquals(1,CafeReputationLife.visits(t.copy(),c));
        CafeReputationLife.success(t,c,s.day,"espresso",2,false);
        assertEquals(1,CafeReputationLife.visits(t,c));
        assertEquals(CafeReputationLife.rating(t),CafeReputationLife.rating(t.copy()));
        assertEquals(TownLife.Place.PARK,CafeReputationLife.leisure(t,c,s,TownLife.Place.PARK));
        s.minute=1260;
        assertEquals(TownLife.Place.CENTRO,CafeReputationLife.leisure(t,c,s,TownLife.Place.CAFE));
    }
}
