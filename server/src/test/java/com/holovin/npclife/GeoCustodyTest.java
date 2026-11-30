package com.holovin.npclife;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeoCustodyTest {
    @Test void fastForwardBatchesRespectBothCustodyStages(){
        var s=new WorldState();s.day=2;s.minute=600;var t=TownLife.create(s);
        assertThrows(IllegalArgumentException.class,()->GeoCustody.fastForwardMinutes(t,s));
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        assertTrue(GeoCustody.choices(t,s).stream().anyMatch(a->a.id().equals("custody-fast-forward")));
        assertEquals(60,GeoCustody.fastForwardMinutes(t,s));
        s.minute=650;
        assertEquals(10,GeoCustody.fastForwardMinutes(t,s));
        s.minute=660;JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertEquals("PRISON",JusticeLife.view(t,s).status());
        assertEquals(60,GeoCustody.fastForwardMinutes(t,s));
        s.day=3;s.minute=655;
        assertEquals(5,GeoCustody.fastForwardMinutes(t,s));
        s.minute=660;JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertEquals("RELEASED",JusticeLife.view(t,s).status());
        assertFalse(JusticeLife.confined(t));
        assertTrue(GeoCustody.choices(t,s).isEmpty());
        assertThrows(IllegalArgumentException.class,()->GeoCustody.fastForwardMinutes(t,s));
    }
    @Test void linkedNeedsAndCooldownsPersistWithoutChargingMoney(){
        var s=new WorldState();s.day=2;s.minute=600;
        var t=TownLife.create(s);var c=PopulationGenerator.add(t,1).getFirst();
        c.age=18;c.money=8;c.hunger=40;c.thirst=40;c.fatigue=40;
        t.industryStocks.put("rebirth:phase",RebirthLife.LINKED_ADULT);
        t.industryStocks.put("rebirth:child",c.generationIndex);
        t.player.alive=false;
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        assertTrue(JusticeLife.confined(t));
        assertEquals(15,GeoCustody.perform(t,s,"custody-meal").minutes());
        assertEquals(5,c.hunger);assertEquals(8,c.money);
        assertThrows(IllegalArgumentException.class,()->GeoCustody.perform(t.copy(),s,"custody-meal"));
        GeoCustody.perform(t,s,"custody-water");assertEquals(10,c.thirst);
        GeoCustody.perform(t,s,"custody-rest");assertEquals(15,c.fatigue);
        assertTrue(GeoCustody.perform(t,s,"custody-question").message().contains("60 min"));
        assertTrue(GeoCustody.perform(t,s,"custody-read").message().contains("page 1"));
        assertTrue(JusticeLife.confined(t));
    }
    @Test void washingAndBoundedWaitingRemainAvailableInCustody(){
        var s=new WorldState();s.day=2;s.minute=120;
        var t=TownLife.create(s);
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        s.minute=180;JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertTrue(GeoCustody.prison(t,s));
        t.player.hygiene=40;
        var wash=GeoCustody.perform(t,s,"custody-wash");
        assertEquals(5,wash.minutes());
        assertEquals(70,t.player.hygiene);
        assertEquals(30,GeoCustody.perform(t,s,"custody-yard-wait").minutes());
        assertTrue(GeoCustody.choices(t,s).stream().anyMatch(a->a.id().equals("custody-wait")));
    }
    @Test void prisonYardIsScheduledAndPersisted(){
        var s=new WorldState();s.day=2;s.minute=480;
        var t=TownLife.create(s);
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        assertEquals("CUSTODY",GeoCustody.roomId(t,s));
        assertThrows(IllegalArgumentException.class,()->GeoCustody.perform(t,s,"custody-yard-enter"));
        s.minute=540;JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertEquals("PRISON_CELL",GeoCustody.roomId(t,s));
        GeoCustody.perform(t,s,"custody-yard-enter");
        assertEquals("PRISON_YARD",GeoCustody.roomId(t.copy(),s));
        int cash=t.player.money;
        assertEquals(30,GeoCustody.perform(t,s,"custody-work").minutes());
        assertEquals(cash+2,t.player.money);
        assertThrows(IllegalArgumentException.class,()->GeoCustody.perform(t,s,"custody-work"));
        assertTrue(GeoCustody.perform(t,s,"custody-read").message().contains("page 1"));
        assertThrows(IllegalArgumentException.class,()->GeoCustody.perform(t,s,"custody-rest"));
        GeoCustody.perform(t,s,"custody-yard-return");
        assertEquals("PRISON_CELL",GeoCustody.roomId(t,s));
        GeoCustody.perform(t,s,"custody-yard-enter");
        s.minute=660;
        assertEquals("PRISON_CELL",GeoCustody.roomId(t,s));
        assertEquals(240,GeoCustody.nextYard(s));
    }
    @Test void dutyDeskConversationWorksDuringCustody(){
        var s=new WorldState();s.day=2;s.minute=600;var t=TownLife.create(s);
        assertThrows(IllegalArgumentException.class,()->GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Ciao","it",false));
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        var reply=GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Quando esco?","it",false);
        assertTrue(reply.text().contains("60 minuti"));assertFalse(reply.ended());
        assertEquals("Agente sconosciuto",reply.speaker());
        assertFalse(PlayerLife.knowsResident(t,GeoCustodyDialogue.DUTY));
        var talk=GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Non puoi parlare?","it",false);
        assertTrue(talk.text().contains("possiamo parlare"));assertFalse(talk.text().contains("menu F"));
        assertNotEquals(talk.text(),reply.text());
        assertEquals(2,t.player.contacts.get(GeoCustodyDialogue.DUTY).conversations);
        var intro=GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Sono Lorenzo","it",false);
        assertEquals("Agente sconosciuto",intro.speaker());
        assertEquals("Lorenzo",t.player.contacts.get(GeoCustodyDialogue.DUTY).knownName);
        var name=GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Come ti chiami?","it",false);
        assertTrue(name.text().contains(name.speaker()));
        assertTrue(PlayerLife.knowsResident(t,GeoCustodyDialogue.DUTY));
        assertEquals(name.speaker(),GeoCustodyDialogue.reply(t.copy(),s,GeoCustodyDialogue.DUTY,"Ciao","it",false).speaker());
        assertFalse(GeoCustodyDialogue.releaseQuestion("A che ora esci dal lavoro?"));
        assertFalse(GeoCustodyDialogue.yardQuestion("Ti piace camminare in cortile?"));
        assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Arrivederci","it",false).ended());
        assertThrows(IllegalArgumentException.class,()->GeoCustodyDialogue.reply(t,s,"missing","Ciao","it",false));
    }
    @Test void officerExplainsRecordedReasonWithoutModel(){
        var s=new WorldState();s.day=2;s.minute=600;var t=TownLife.create(s);
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        var reply=GeoCustodyDialogue.reply(t.copy(),s,GeoCustodyDialogue.DUTY,"Perche sono qui?","it",true);
        assertTrue(reply.text().contains("sospetto furto di veicolo"));
        assertTrue(reply.text().contains("60 minuti"));
        assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Why am I here?","en",true).text().contains("suspected vehicle theft"));
        assertTrue(GeoCustody.perform(t,s,"custody-reason").message().contains("furto"));
        assertFalse(GeoCustodyDialogue.reasonQuestion("Perché sei qui?"));
        s.minute=660;JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertTrue(JusticeLife.custodyExplanation(t.copy(),s,true).contains("Stai scontando una pena"));
        t.industryStocks.remove("combat:"+t.player.incarnation+":justice:case-offenses");
        var oldSave=GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Di cosa sono accusato?","it",true);
        assertTrue(oldSave.text().contains("non è disponibile"));
        assertFalse(oldSave.text().contains("furto"));
    }
    @Test void custodyFragmentsAndAcknowledgementsWorkWithoutModel(){
        var s=new WorldState();s.day=2;s.minute=600;var t=TownLife.create(s);
        JusticeLife.reportTheft(t,s,true,new ArrayList<>(),new ArrayList<>());
        for(String question:new String[]{"motivo della custodia","Il motivo della detenzione?","Perché sono stata arrestata?","Accusa","Quale reato?"}){
            assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,question,"it",true).text().contains("furto"),question);
        }
        assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"Spiegami","it",true).text().contains("furto"));
        assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"tempo residuo","it",true).text().contains("60 minuti"));
        assertTrue(GeoCustodyDialogue.reply(t,s,GeoCustodyDialogue.DUTY,"va bene","it",true).text().startsWith("D’accordo"));
        assertFalse(GeoCustodyDialogue.reasonQuestion("Perché sei qui?"));
    }
    @Test void truncatedDialogueKeepsOnlyCompleteSentences(){
        assertEquals("Certo!",LocalDialogue.completeReply("Certo! Posso chiedere ma",true));
        assertNull(LocalDialogue.completeReply("Potremmo aggiungere ma",true));
        assertEquals("Va bene",LocalDialogue.completeReply("Va bene",false));
    }
    @Test void modelFailureIsNotNpcMisunderstanding(){
        assertThrows(GeoCustodyDialogue.ModelUnavailable.class,()->GeoCustodyDialogue.requireGenerated(null,true));
        assertThrows(GeoCustodyDialogue.ModelUnavailable.class,()->GeoCustodyDialogue.requireGenerated(" ",false));
        assertEquals("Certo!",GeoCustodyDialogue.requireGenerated("Certo!",true));
    }
    @Test void freePlayerCannotUseInstitutionalActivities(){
        var s=new WorldState();var t=TownLife.create(s);
        assertTrue(GeoCustody.choices(t,s).isEmpty());
        assertThrows(IllegalArgumentException.class,()->GeoCustody.perform(t,s,"custody-meal"));
    }
}
