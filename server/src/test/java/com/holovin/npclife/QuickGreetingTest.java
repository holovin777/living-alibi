package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class QuickGreetingTest {
    @Test void simpleGreetingsUseStateAwareLocalReply(){
        assertEquals("Ciao, piacere di conoscerti.",LocalDialogue.quickGreeting("Ciao!","it","Hello, stranger. Nice to meet someone around here."));
        assertEquals("Che piacere rivederti! Come stai?",LocalDialogue.quickGreeting("Buongiorno","it","It's good to see you, Lorenzo! How have you been?"));
        assertNull(LocalDialogue.quickGreeting("Ciao, dove lavori?","it","Hello, stranger."));
        assertNull(LocalDialogue.quickGreeting("Come ti chiami?","it","I would rather not say."));
    }
}
