package com.holovin.npclife;

import java.util.Locale;

/** Custody conversation only: never invokes free-world transactions or actions. */
final class GeoCustodyDialogue {
    static final String DUTY="institutional-duty-desk";
    // Stable fictional service character; never expose this name until introduction.
    private static final String DUTY_NAME="Andrea Riva";
    record Reply(String speaker,String text,boolean ended){}
    private static boolean oneOf(String text,String... values){
        for(String value:values)if(text.equals(value))return true;
        return false;
    }
    static boolean reasonQuestion(String text){
        String n=NaturalDialogue.normalize(text);
        if(oneOf(n,"motivo","il motivo","motivo della custodia","il motivo della custodia","motivo del mio arresto","motivo dell'arresto","motivo del fermo","motivo della detenzione","motivo della condanna","accusa","le accuse","reato","quale reato","perche","reason","reason for detention","reason for custody","reason for arrest","charges","why"))return true;
        if(n.matches(".*\\b(motivo (della (custodia|detenzione|condanna)|del (fermo|mio arresto)|dell'arresto)|per quale motivo (sono|mi avete|mi trovo)|per quale reato|perche sono stat[oa] (arrestat[oa]|fermat[oa]|condannat[oa])|reason for (my )?(detention|arrest|custody|sentence))\\b.*"))return true;
        return n.matches(".*\\b(perche (sono|mi trovo) (qui|in custodia|in carcere|in prigione|detenut[oa]|arrestat[oa])|perche mi avete arrestat[oa]|perche mi avete fermat[oa]|cosa ho fatto|che cosa ho fatto|di cosa sono accusat[oa]|qual e l'accusa|qual e il motivo|why (am i|was i) (here|in custody|in jail|in prison|arrested|detained)|what did i do|what am i accused of|what are the charges)\\b.*");
    }
    static boolean releaseQuestion(String text){
        return oneOf(NaturalDialogue.normalize(text),"quando esco","quando posso uscire","quando mi liberano",
                "quando mi rilasciate","quanto manca","quanto mi resta da scontare","quanto tempo devo restare qui",
                "when can i leave","when will i be released","how much time is left","how long is my sentence",
                "tempo residuo","pena residua","quanto tempo","quanto manca alla scarcerazione","quando finisce la pena","quando esco dal carcere","remaining time","sentence remaining");
    }
    static boolean yardQuestion(String text){
        return oneOf(NaturalDialogue.normalize(text),"quando posso andare in cortile","posso andare in cortile",
                "quando posso uscire in cortile","quando c'e l'ora d'aria","quando e l'ora d'aria","quando posso fare una passeggiata",
                "when can i go to the yard","can i go to the yard","when is outdoor recreation");
    }
    static boolean tattooQuestion(String text){
        return oneOf(NaturalDialogue.normalize(text),"dove posso fare tatuaggi","dove posso fare un tatuaggio",
                "dove posso farmi un tatuaggio","come posso fare un tatuaggio","posso farmi un tatuaggio",
                "where can i get a tattoo","how can i get a tattoo","can i get a tattoo");
    }
    private GeoCustodyDialogue(){}
    static final class ModelUnavailable extends RuntimeException {
        ModelUnavailable(boolean it){super(it?"Ollama non ha risposto. Riprova; controlla data/vigevano-server.log.":"Ollama did not respond. Retry; check data/vigevano-server.log.");}
    }
    static String requireGenerated(String reply,boolean it){
        if(reply==null||reply.isBlank())throw new ModelUnavailable(it);
        return reply;
    }
    static Reply reply(TownLife.Town t,WorldState s,String id,String message,String language,boolean model){
        if(!JusticeLife.confined(t)||message==null||message.isBlank()||message.strip().length()>1000)
            throw new IllegalArgumentException("Speak 1–1000 characters in custody.");
        boolean it=!"en".equals(language);
        var person=t.people.get(id);
        boolean desk=DUTY.equals(id),guard=desk||person!=null&&person==GeoCustody.officer(t,s);
        if(!guard&&(person==null||GeoCustody.yardResidents(t,s).stream().noneMatch(c->c.id.equals(id))))
            throw new IllegalArgumentException("This person is not available in custody.");
        String raw=message.strip(),lower=raw.toLowerCase(Locale.ROOT), normalized=NaturalDialogue.normalize(raw);
        var contact=t.player.contacts.computeIfAbsent(id,PlayerLife.Contact::new);
        String previous=contact.lastHeard;
        String intent=NaturalDialogue.canonical(raw,previous);
        boolean ended=lower.matches("(?s)^(ciao ciao|arrivederci|a dopo|ci vediamo|goodbye|bye)[!. ]*$");
        String answer;
        if(ended)answer=it?"Ci vediamo.":"See you.";
        else if(guard&&(reasonQuestion(raw)||oneOf(normalized,"spiegami","dimmi","si spiegami","tell me","explain")&&reasonQuestion(previous)))answer=JusticeLife.custodyExplanation(t,s,it);
        else if(guard&&releaseQuestion(raw)){
            int remaining=JusticeLife.view(t,s).minutesRemaining();
            answer=it?"Alla prossima fase mancano "+remaining+" minuti.":"There are "+remaining+" minutes until the next stage.";
        }else if(guard&&(yardQuestion(raw)||oneOf(normalized,"ora d'aria","cortile","orario del cortile","yard","recreation hours"))){
            answer=GeoCustody.prison(t,s)?(it?"Puoi chiedere di andare in cortile dalle 9 alle 11 e dalle 15 alle 17.":"You can request outdoor recreation from 9 to 11 and 15 to 17."):(it?"Sei ancora in custodia in attesa della prossima fase.":"You are still in detention awaiting the next stage.");
        }else if(guard&&oneOf(normalized,"quanti detenuti ci sono","quanti siamo in carcere","quanti prigionieri ci sono","how many inmates are there","how many prisoners are there")){
            long count=GeoCustody.inmateCount(t,s);
            answer=it?"Attualmente ci sono "+count+" detenuti, contando anche te se stai scontando una pena.":"There are currently "+count+" inmates, including you if you are serving a sentence.";
        }else if(tattooQuestion(raw)){
            if(!GeoCustody.prison(t,s))answer=it?"Qui in custodia non puoi farti tatuare.":"Tattooing is unavailable in detention.";
            else if(!GeoLocalActions.adult(t))answer=it?"Non è disponibile per te.":"That is not available to you.";
            else if(GeoLocalActions.money(t)<5)answer=it?"I tatuaggi costano cinque euro; al momento non hai abbastanza soldi.":"Tattoos cost five euros; you do not have enough money right now.";
            else if(GeoLocalActions.extras(t,s,null,false,false).stream().noneMatch(a->a.id().startsWith("local-tattoo-")))answer=it?"Non ci sono altri disegni disponibili per te.":"There are no other designs available to you.";
            else answer=it?"Puoi scegliere un tatuaggio tra le attività disponibili qui, per cinque euro. Non c’è uno studio separato.":"You can choose a tattoo among the available activities here for five euros. There is no separate studio.";
        }else if(intent.equalsIgnoreCase("Hello")){
            answer=guard?(it?"Buongiorno. Come posso aiutarti?":"Hello. How can I help?"):(contact.conversations>0?(it?"Ciao, come va oggi?":"Hello again. How are you today?"):(it?"Ciao. È la prima volta che ci vediamo qui?":"Hello. First time we've met here?"));
        }else if(!guard&&(intent.equalsIgnoreCase("What is your name?")||lower.contains("come ti chiami"))){
            PlayerLife.learnResident(t,id);answer=it?"Mi chiamo "+person.name+". E tu?":"My name is "+person.name+". And you?";
        }else if(intent.regionMatches(true,0,"My name is ",0,11)){
            String name=intent.substring(11).strip().replaceFirst("[.!]$","");
            if(name.length()<=80)contact.knownName=name;
            answer=it?"Piacere, "+name+". Come stai?":"Nice to meet you, "+name+". How are you?";
        }else if(ConversationMemory.recallQuestion(raw))answer=ConversationMemory.recall(contact,it?"it":"en");
        else if(guard&&(lower.contains("non puoi parlare")||lower.contains("possiamo parlare")||lower.contains("can we talk")||lower.contains("can you talk")))answer=it?"Certo, possiamo parlare. Cosa hai in mente?":"Of course we can talk. What's on your mind?";
        else if(guard&&(intent.equalsIgnoreCase("What is your name?")||lower.contains("come ti chiami"))){
            String ownName=desk?DUTY_NAME:person.name;
            PlayerLife.learnResident(t,id);
            answer=it?"Mi chiamo "+ownName+".":"My name is "+ownName+".";
        }else if(guard&&intent.equals("How are you?"))answer=it?"Bene, grazie. È un turno tranquillo per ora. E tu?":"Fine, thanks. How are you doing?";
        else if(guard&&(lower.contains("noia")||lower.contains("annoio")||lower.contains("bored")))answer=it?"Capisco, stare qui può essere pesante. Di cosa ti piacerebbe parlare?":"I understand. Being here can be difficult. What would you like to talk about?";
        else if(guard&&oneOf(normalized,"va bene","ok","okay","ho capito","capito","d'accordo","understood","all right"))answer=it?"D’accordo. Se hai altre domande, sono qui.":"All right. If you have other questions, I am here.";
        else if(guard&&oneOf(normalized,"grazie","grazie mille","ti ringrazio","thanks","thank you"))answer=it?"Di niente.":"You're welcome.";
        else {
            answer=guard?(it?"Non sono sicuro di aver capito. Puoi spiegarmi meglio?":"I'm not sure I understood. Could you explain?"):(it?"Ti ascolto. Come stai vivendo questo periodo?":"I'm listening. How are you getting through this?");
            if(model){
                String generated=guard?LocalDialogue.custodyOfficer(t,person,id,desk&&PlayerLife.knowsResident(t,id)?DUTY_NAME:null,contact,previous,raw,it?"it":"en",s):LocalDialogue.custody(t,person,contact,previous,raw,it?"it":"en",s);
                if(generated!=null&&!generated.isBlank())answer=generated;
                else if(guard)answer=JusticeLife.custodyExplanation(t,s,it)+(it?" Per altre informazioni, chiedimi del cortile o delle attività.":" For other information, ask about the yard or activities.");
            }
        }
        contact.conversations++;contact.lastDay=s.day;contact.lastMinute=s.minute;contact.lastHeard=raw;
        ConversationMemory.remember(contact,s.day,s.minute,it?"it":"en",raw,answer);
        String name=guard?(PlayerLife.knowsResident(t,id)?(desk?DUTY_NAME:person.name):it?"Agente sconosciuto":"Unknown officer"):(PlayerLife.knowsResident(t,id)?person.name:it?"Persona sconosciuta":"Unknown person");
        return new Reply(name,answer,ended);
    }
}
