package com.holovin.npclife;

import java.util.List;

/** Fictional, compressed justice system. No real-world sentencing rules are implied. */
final class JusticeLife {
    private JusticeLife(){}
    private static String key(TownLife.Town t,String field){return "combat:"+t.player.incarnation+":justice:"+field;}
    private static int get(TownLife.Town t,String field){return t.industryStocks.getOrDefault(key(t,field),0);}
    private static void put(TownLife.Town t,String field,int value){t.industryStocks.put(key(t,field),value);}
    private static int time(WorldState s){return Math.addExact(Math.multiplyExact(s.day-1,1440),s.minute)+1;}
    // Fictional prison district; distinct from the municipal office, not a surveyed real prison.
    static final TownLife.Place PRISON_DISTRICT=TownLife.Place.BORGO_SUD;
    static boolean confined(TownLife.Town t){return get(t,"phase")==2||get(t,"phase")==3;}
    record View(String status,int minutesRemaining,int convictions,int finePaid,int fineOutstanding,int assaults){}
    static View view(TownLife.Town t,WorldState s){
        int phase=get(t,"phase");
        return new View(switch(phase){case 1->"REPORTED";case 2->"DETAINED";case 3->"PRISON";case 4->"RELEASED";default->"NONE";},
                phase>=1&&phase<=3?Math.max(0,get(t,"until")-time(s)):0,
                get(t,"convictions"),get(t,"fine-paid"),get(t,"fine-outstanding"),get(t,"assaults"));
    }
    // Persist the offense types for the current case, never infer them from
    // lifetime counters (older saves may not have these fields).
    private static final int ASSAULT=1, DISCHARGE=2, THEFT=4;
    static String custodyExplanation(TownLife.Town t,WorldState s,boolean it){
        var v=view(t,s);
        if(!confined(t))return it?"Non sei in custodia.":"You are not in custody.";
        int mask=get(t,"case-offenses");
        var reasons=new java.util.ArrayList<String>();
        if((mask&THEFT)!=0)reasons.add(it?"sospetto furto di veicolo":"suspected vehicle theft");
        if((mask&ASSAULT)!=0)reasons.add(it?"sospetta aggressione":"suspected assault");
        if((mask&DISCHARGE)!=0)reasons.add(it?"spari segnalati":"reported gunfire");
        String reason=reasons.isEmpty()?(it?"Un procedimento registrato; il dettaglio del motivo non è disponibile in questo salvataggio.":"A recorded case; the exact reason is unavailable in this save."):
                (it?"Motivo registrato: ":"Recorded reason: ")+String.join(", ",reasons)+".";
        if(v.status().equals("DETAINED"))return reason+(it?" Sei in custodia in attesa della decisione. Mancano ":" You are detained pending a decision. Time until the next stage: ")+v.minutesRemaining()+(it?" minuti.":" minutes.");
        return reason+(it?" Stai scontando una pena. Tempo residuo: ":" You are serving a sentence. Time remaining: ")+v.minutesRemaining()+(it?" minuti.":" minutes.");
    }
    // Police knowledge is not the world's ground truth. Persist named testimony,
    // and corroborate each incident independently before authorizing detention.
    private static void recordReport(TownLife.Town t,WorldState s,boolean officer,boolean armed,int offense,List<TownLife.Event> truth,List<TownLife.Observation> observations){
        String actor="visitor:"+t.player.incarnation;
        var self=RebirthLife.child(t);
        var event=truth.stream().filter(e->e.day()==s.day&&e.minute()==s.minute&&e.actorId().equals(actor)).reduce((a,b)->b).orElse(null);
        var witnesses=new java.util.TreeSet<String>();
        if(event!=null)for(var o:observations){
            var witness=t.people.get(o.witnessId());
            if(witness==null||witness==self||!witness.alive||"SLEEPING".equals(witness.activity)||o.day()!=s.day||o.minute()!=s.minute||o.place()!=event.place()||!o.spaceId().equals(event.spaceId())||!o.text().equals(event.text()))continue;
            witnesses.add(witness.id);
        }
        if(!officer&&witnesses.isEmpty())return;
        int sequence=Math.addExact(get(t,"case-sequence"),1);
        put(t,"case-sequence",sequence);
        put(t,"evidence:"+sequence+":day",s.day);
        put(t,"evidence:"+sequence+":minute",s.minute);
        put(t,"evidence:"+sequence+":count",witnesses.size());
        put(t,"evidence:"+sequence+":officer",officer?1:0);
        for(String id:witnesses)put(t,"evidence:"+sequence+":witness:"+id,1);
        if(get(t,"phase")!=1){
            put(t,"pending",0);put(t,"armed",0);put(t,"confirmed-evidence",0);put(t,"case-offenses",0);
        }
        if(officer||witnesses.size()>=2){
            put(t,"case-offenses",get(t,"case-offenses")|offense);
            put(t,"confirmed-evidence",get(t,"confirmed-evidence")+1);
            put(t,"pending",Math.addExact(get(t,"pending"),1));
            if(armed)put(t,"armed",1);
            WeaponLicenseLife.revoke(t);
        }
        if(officer)arrest(t,s,truth,observations);
        else if(get(t,"phase")!=1){put(t,"phase",1);put(t,"until",Math.addExact(time(s),60));}
    }
    static boolean sufficientEvidence(TownLife.Town t){return get(t,"confirmed-evidence")>0;}
    static int evidenceCount(TownLife.Town t){return get(t,"evidence:"+get(t,"case-sequence")+":count");}
    static void requireFree(TownLife.Town t){
        if(confined(t))throw new IllegalArgumentException("You are in custody. Use the custody controls.");
    }
    static void report(TownLife.Town t,WorldState s,boolean officer,boolean armed,
                       List<TownLife.Event> truth,List<TownLife.Observation> observations){
        requireFree(t);
        put(t,"assaults",Math.addExact(get(t,"assaults"),1));
        recordReport(t,s,officer,armed,ASSAULT,truth,observations);
    }
    static int discharges(TownLife.Town t){return get(t,"discharges");}
    static void reportDischarge(TownLife.Town t,WorldState s,boolean officer,
                                List<TownLife.Event> truth,List<TownLife.Observation> observations){
        requireFree(t);
        put(t,"discharges",Math.addExact(discharges(t),1));
        recordReport(t,s,officer,true,DISCHARGE,truth,observations);
    }
    static int thefts(TownLife.Town t){return get(t,"vehicle-thefts");}
    static void reportTheft(TownLife.Town t,WorldState s,boolean officer,List<TownLife.Event> truth,List<TownLife.Observation> observations){
        requireFree(t);
        put(t,"vehicle-thefts",Math.addExact(thefts(t),1));
        recordReport(t,s,officer,false,THEFT,truth,observations);
    }
    static void dispatchDetain(TownLife.Town t,WorldState s,List<TownLife.Event> truth,List<TownLife.Observation> observations){
        if(get(t,"phase")!=1||!sufficientEvidence(t))throw new IllegalArgumentException("No corroborated evidence for detention.");
        arrest(t,s,truth,observations);
    }
    private static void arrest(TownLife.Town t,WorldState s,List<TownLife.Event> truth,List<TownLife.Observation> observations){
        put(t,"phase",2);put(t,"until",Math.addExact(time(s),60));
        // Abstract police transfer to custody; no simulated chase.
        t.player.place=TownLife.Place.OFFICE;t.player.destination=t.player.place;
        t.player.travelRemaining=0;t.player.cycling=false;
        var linked=RebirthLife.child(t);
        if(RebirthLife.linkedAdult(t,linked)){RebirthLife.releaseManualRoutine(t);NpcJusticeLife.custody(linked);RebirthLife.synchronize(t);}
        VehicleTheftLife.recover(t);
        t.industryStocks.put("combat:"+t.player.incarnation+":baton",0);
        truth.add(new TownLife.Event(s.day,s.minute,"visitor:"+t.player.incarnation,
                t.player.place,"custody:"+t.player.incarnation,"Police detained a visitor following a recorded offense."));
    }
    static void tick(TownLife.Town t,WorldState s,List<TownLife.Event> truth,List<TownLife.Observation> observations){
        var linked=RebirthLife.child(t);
        boolean controlled=RebirthLife.linkedAdult(t,linked);
        if(!controlled&&(!t.player.alive||RebirthLife.active(t)))return;
        int phase=get(t,"phase");
        if(phase==1&&time(s)>=get(t,"until")){
            if(sufficientEvidence(t))arrest(t,s,truth,observations);
            else {put(t,"phase",0);put(t,"until",0);put(t,"pending",0);put(t,"armed",0);}
            return;
        }
        if(phase==2||phase==3){
            // Basic institutional meals and rest; ordinary citizens continue their lives.
            t.player.hunger=Math.min(45,t.player.hunger);
            t.player.thirst=Math.min(40,t.player.thirst);
            t.player.fatigue=Math.min(50,t.player.fatigue);
            if(controlled)NpcJusticeLife.custody(linked);
        }
        if(phase==2&&time(s)>=get(t,"until")){
            if(!sufficientEvidence(t)){
                put(t,"phase",4);put(t,"until",0);put(t,"pending",0);put(t,"armed",0);
                if(controlled){linked.activity="FREE_TIME";RebirthLife.holdPublicPlace(t,linked);RebirthLife.synchronize(t);}
                return;
            }
            int days=Math.min(7,Math.max(1,get(t,"pending")+get(t,"armed")+get(t,"convictions")));
            int fine=30*days;
            int paid=Math.min(controlled?linked.money:t.player.money,fine);
            if(controlled)linked.money-=paid;else t.player.money-=paid;
            put(t,"fine-paid",Math.addExact(get(t,"fine-paid"),paid));
            put(t,"fine-outstanding",Math.addExact(get(t,"fine-outstanding"),fine-paid));
            put(t,"convictions",Math.addExact(get(t,"convictions"),1));
            put(t,"pending",0);put(t,"armed",0);
            put(t,"phase",3);put(t,"until",Math.addExact(time(s),days*1440));
            truth.add(new TownLife.Event(s.day,s.minute,"visitor:"+t.player.incarnation,
                    t.player.place,"custody:"+t.player.incarnation,"A fictional court imposed a prison sentence."));
        } else if(phase==3&&time(s)>=get(t,"until")){
            put(t,"phase",4);put(t,"until",0);
            t.player.place=PRISON_DISTRICT;t.player.destination=PRISON_DISTRICT;t.player.travelRemaining=0;
            if(controlled){
                linked.place=PRISON_DISTRICT;linked.destination=PRISON_DISTRICT;linked.travelRemaining=0;
                linked.activity="FREE_TIME";RebirthLife.holdPublicPlace(t,linked);RebirthLife.synchronize(t);
            }
            truth.add(new TownLife.Event(s.day,s.minute,"visitor:"+t.player.incarnation,
                    t.player.place,"custody:"+t.player.incarnation,"The visitor completed the prison sentence."));
        }
    }
    static int waitDuration(TownLife.Town t,WorldState s,int requested){
        if(!confined(t))throw new IllegalArgumentException("You are not in custody.");
        return Math.max(1,Math.min(requested,get(t,"until")-time(s)));
    }
    static String payFine(TownLife.Town t){
        requireFree(t);
        PlayerLife.requireAlive(t.player);
        if(t.player.place!=TownLife.Place.OFFICE||t.player.travelRemaining>0)throw new IllegalArgumentException("Visit the municipal office to pay a fine.");
        int payment=Math.min(t.player.money,get(t,"fine-outstanding"));
        if(payment<=0)throw new IllegalArgumentException("No payable fine or insufficient funds.");
        t.player.money-=payment;
        put(t,"fine-outstanding",get(t,"fine-outstanding")-payment);
        put(t,"fine-paid",Math.addExact(get(t,"fine-paid"),payment));
        return "Fine payment recorded.";
    }
}
