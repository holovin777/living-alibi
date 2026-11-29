package com.holovin.npclife;

import java.util.Locale;

/** Custody conversation only: never invokes free-world transactions or actions. */
final class GeoCustodyDialogue {
    static final String DUTY="institutional-duty-desk";
    record Reply(String speaker,String text,boolean ended){}
    private GeoCustodyDialogue(){}
    static Reply reply(TownLife.Town t,WorldState s,String id,String message,String language,boolean model){
        if(!JusticeLife.confined(t)||message==null||message.isBlank()||message.strip().length()>1000)
            throw new IllegalArgumentException("Speak 1–1000 characters in custody.");
        boolean it=!"en".equals(language);
        var person=t.people.get(id);
        boolean desk=DUTY.equals(id),guard=desk||person!=null&&person==GeoCustody.officer(t,s);
        if(!guard&&(person==null||GeoCustody.yardResidents(t,s).stream().noneMatch(c->c.id.equals(id))))
            throw new IllegalArgumentException("This person is not available in custody.");
        String raw=message.strip(),lower=raw.toLowerCase(Locale.ROOT);
        var contact=t.player.contacts.computeIfAbsent(id,PlayerLife.Contact::new);
        String previous=contact.lastHeard;
        String intent=NaturalDialogue.canonical(raw,previous);
        boolean ended=lower.matches("(?s)^(ciao ciao|arrivederci|a dopo|ci vediamo|goodbye|bye)[!. ]*$");
        String answer;
        if(ended)answer=it?"Ci vediamo.":"See you.";
        else if(guard&&(lower.contains("usc")||lower.contains("rilasc")||lower.contains("quanto manca")||lower.contains("release")||lower.contains("sentence"))){
            int remaining=JusticeLife.view(t,s).minutesRemaining();
            answer=it?"Alla prossima fase mancano "+remaining+" minuti.":"There are "+remaining+" minutes until the next stage.";
        }else if(guard&&(lower.contains("cortile")||lower.contains("aria")||lower.contains("yard")||lower.contains("walk"))){
            answer=GeoCustody.prison(t,s)?(it?"Puoi chiedere di andare in cortile dalle 9 alle 11 e dalle 15 alle 17.":"You can request outdoor recreation from 9 to 11 and 15 to 17."):(it?"Sei ancora in custodia in attesa della prossima fase.":"You are still in detention awaiting the next stage.");
        }else if(intent.equalsIgnoreCase("Hello")){
            answer=guard?(it?"Buongiorno. Come posso aiutarti?":"Hello. How can I help?"):(contact.conversations>0?(it?"Ciao, come va oggi?":"Hello again. How are you today?"):(it?"Ciao. È la prima volta che ci vediamo qui?":"Hello. First time we've met here?"));
        }else if(!guard&&(intent.equalsIgnoreCase("What is your name?")||lower.contains("come ti chiami"))){
            PlayerLife.learnResident(t,id);answer=it?"Mi chiamo "+person.name+". E tu?":"My name is "+person.name+". And you?";
        }else if(!guard&&intent.regionMatches(true,0,"My name is ",0,11)){
            String name=intent.substring(11).strip();
            if(name.length()<=80)contact.knownName=name;
            answer=it?"Piacere. Come stai?":"Nice to meet you. How are you?";
        }else if(ConversationMemory.recallQuestion(raw))answer=ConversationMemory.recall(contact,it?"it":"en");
        else if(guard&&(lower.contains("non puoi parlare")||lower.contains("possiamo parlare")||lower.contains("can we talk")||lower.contains("can you talk")))answer=it?"Certo, possiamo parlare. Cosa hai in mente?":"Of course we can talk. What's on your mind?";
        else if(guard&&(intent.equalsIgnoreCase("What is your name?")||lower.contains("come ti chiami"))){
            if(person!=null){PlayerLife.learnResident(t,id);answer=it?"Mi chiamo "+person.name+".":"My name is "+person.name+".";}
            else answer=it?"Sono l'agente di servizio. Dimmi pure.":"I'm the officer on duty. Go ahead.";
        }else if(guard&&intent.equals("How are you?"))answer=it?"Bene, grazie. È un turno tranquillo per ora. E tu?":"Fine, thanks. How are you doing?";
        else if(guard&&(lower.contains("noia")||lower.contains("annoio")||lower.contains("bored")))answer=it?"Capisco, stare qui può essere pesante. Di cosa ti piacerebbe parlare?":"I understand. Being here can be difficult. What would you like to talk about?";
        else if(guard&&(lower.contains("grazie")||lower.equals("thanks")))answer=it?"Di niente.":"You're welcome.";
        else {
            answer=guard?(it?"Non sono sicuro di aver capito. Puoi spiegarmi meglio?":"I'm not sure I understood. Could you explain?"):(it?"Ti ascolto. Come stai vivendo questo periodo?":"I'm listening. How are you getting through this?");
            if(model){
                String generated=guard?LocalDialogue.custodyOfficer(t,person,id,contact,previous,raw,it?"it":"en",s):LocalDialogue.custody(t,person,contact,previous,raw,it?"it":"en",s);
                if(generated!=null)answer=generated;
                else if(guard&&raw.equals(previous))answer=it?"Scusami, non riesco a rispondere a questa domanda.":"Sorry, I can't answer that question.";
            }
        }
        contact.conversations++;contact.lastDay=s.day;contact.lastMinute=s.minute;contact.lastHeard=raw;
        ConversationMemory.remember(contact,s.day,s.minute,it?"it":"en",raw,answer);
        String name=guard?(person!=null&&PlayerLife.knowsResident(t,id)?person.name:it?"Agente di turno":"Duty officer"):PlayerLife.displayName(t,person);
        return new Reply(name,answer,ended);
    }
}
