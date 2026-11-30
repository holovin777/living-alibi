package com.holovin.npclife;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class DiningChoiceLifeTest {
    @Test void affordableAvailableOffersCompeteWithoutOverridingOtherDestinations(){
        var s=new WorldState();s.day=2;s.minute=720;
        var t=TownLife.create(s);
        t.industryStocks.put(StaffingLife.ENABLED,1);
        var c=t.get("elena");
        c.alive=true;c.place=CENTRO;c.destination=CENTRO;c.travelRemaining=0;
        c.hunger=70;c.thirst=0;c.money=15;
        var pizza=new DiningChoiceLife.Menu(PIZZERIA,7,65,"pizza",90);
        var gelato=new DiningChoiceLife.Menu(GELATERIA,3,20,"gelato",60);
        assertEquals(GELATERIA,DiningChoiceLife.choose(t,s,c,CAFE,List.of(pizza,gelato)));
        assertEquals(CENTRO,DiningChoiceLife.choose(t,s,c,CAFE,List.of(pizza)));
        assertEquals(PARK,DiningChoiceLife.choose(t,s,c,PARK,List.of(gelato)));
        c.travelRemaining=2;c.destination=PIZZERIA;
        assertEquals(PIZZERIA,DiningChoiceLife.choose(t,s,c,CAFE,List.of(gelato)));
    }
    @Test void venueFeedbackIsIndividualAndPersistent(){
        var s=new WorldState();s.day=2;s.minute=720;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        var c=t.get("elena");
        DiningChoiceLife.feedback(t,s,c,PIZZERIA,true);
        assertEquals(85,DiningChoiceLife.rating(t.copy(),PIZZERIA));
        assertEquals(60,DiningChoiceLife.rating(t,GELATERIA));
        DiningChoiceLife.feedback(t,s,c,PIZZERIA,false);
        int rating=DiningChoiceLife.rating(t,PIZZERIA);
        assertTrue(rating<85);
        DiningChoiceLife.feedback(t,s,c,PIZZERIA,false);
        assertEquals(rating,DiningChoiceLife.rating(t,PIZZERIA));
    }
}
