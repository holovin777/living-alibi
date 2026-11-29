package com.holovin.npclife;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pairwise social life for all residents beyond the legacy Marco/Elena prototype. */
final class SocialNetwork {
    private SocialNetwork() { }
    static String key(String first,String second) {
        return first.compareTo(second)<=0?first+"|"+second:second+"|"+first;
    }
    private static int clamp(int n){return Math.max(0,Math.min(100,n));}
    private static long seed(String key) {
        long v=0xcbf29ce484222325L;
        for(int i=0;i<key.length();i++){v^=key.charAt(i);v*=0x100000001b3L;}
        return v==0?1:v;
    }

    /** A shared district alone is not proof of a shared employer. Until employer
     * IDs exist for every NPC, require matching occupation and workplace. */
    static boolean coworkersOnShift(TownLife.Citizen a,TownLife.Citizen b,int day) {
        return a!=b && a.alive && b.alive && a.employed && b.employed &&
                a.workplace!=null && a.workplace==b.workplace &&
                java.util.Objects.equals(a.occupation,b.occupation) &&
                a.presentAt(a.workplace) && b.presentAt(b.workplace) &&
                a.currentSpace().equals(b.currentSpace()) &&
                "WORKING".equals(a.activity) && "WORKING".equals(b.activity) &&
                !EmploymentLife.sick(a,day) && !EmploymentLife.sick(b,day);
    }

    private static String workTopic(TownLife.Citizen a,TownLife.Citizen b,SocialLife.Relationship r) {
        String names=a.name+" and "+b.name;
        if(Math.max(a.fatigue,b.fatigue)>=70)
            return names+" discussed workload and when to take a break";
        if(r.trust>=55 && Math.max(a.sociability,b.sociability)>=75 &&
                Math.min(a.carefulness,b.carefulness)<80)
            return names+" shared a workplace joke";
        if(Math.max(a.carefulness,b.carefulness)>=75)
            return names+" exchanged advice about checking the quality of their work";
        return names+" discussed "+switch(a.occupation==null?"":a.occupation) {
            case "Programmer" -> "the ticket board and code review";
            case "Baker" -> "ingredients and the next baking batch";
            case "Market vendor" -> "stock and customer orders";
            case "Engineer","Mechanic","Factory machinist" -> "work orders and equipment";
            case "Teacher" -> "lessons and classroom preparation";
            case "Transport driver" -> "the route and vehicle checks";
            default -> "today's assignments and priorities";
        };
    }

    static void tick(TownLife.Town town,WorldState clock,
                     List<TownLife.Event> truth,List<TownLife.Observation> witnesses,
                     List<SocialLife.Interaction> social) {
        // Group by exact scene, not Place: neighboring apartments are different scenes.
        Map<String,List<TownLife.Citizen>> byScene=new LinkedHashMap<>();
        for(var citizen:town.people.values()) {
            if(!citizen.alive || citizen.travelRemaining>0 ||
                    citizen.activity.equals("SLEEPING") || citizen.activity.equals("TRAVELING"))continue;
            byScene.computeIfAbsent(citizen.currentSpace(),ignored->new ArrayList<>()).add(citizen);
        }
        long now=(long)(clock.day-1)*1440L+clock.minute;
        for(var group:byScene.values()) {
            // Keep small households exact. In crowded public scenes, model a bounded local contact circle.
            int reach=group.size()<=32?group.size():5;
            for(int i=0;i<group.size();i++)for(int j=i+1;j<group.size()&&j<=i+reach;j++) {
                var first=group.get(i);var second=group.get(j);
                if((first.id.equals("marco")&&second.id.equals("elena")) ||
                   (first.id.equals("elena")&&second.id.equals("marco")))continue;
                // Ambient dialogue must not autonomously change a player's romantic bond.
                if(!RelationshipBoundaryLife.canAutoPair(town,first,second)&&RebirthLife.partner(town,first)==second)continue;
                String k=key(first.id,second.id);
                var relation=town.peerRelationships.get(k);
                if(relation==null) {
                    String a=first.id.compareTo(second.id)<=0?first.id:second.id;
                    String b=a.equals(first.id)?second.id:first.id;
                    relation=new SocialLife.Relationship(a,b);
                    relation.rng=seed(k);
                    town.peerRelationships.put(k,relation);
                }
                if(relation.lastSeenTick!=now-1) {
                    relation.encounters++;
                    relation.meetingSinceTick=now;
                }
                relation.lastSeenTick=now;
                // One conversation per encounter and at most one per pair per game day.
                if(now-relation.meetingSinceTick<10 || clock.minute%15!=0 ||
                        relation.lastInteractionTick>=relation.meetingSinceTick ||
                        (relation.lastInteractionTick>=0 && relation.lastInteractionTick/1440==now/1440))continue;
                if(relation.lastAttemptDay==clock.day)continue;
                relation.lastAttemptDay=clock.day;
                // A single approach opportunity per pair per game day. This keeps a
                // small town from turning into hundreds of conversations per day.
                int chance=clamp(7+(first.sociability+second.sociability)/10-
                        (first.fatigue+second.fatigue)/15-relation.tension/5);
                boolean coworkers=coworkersOnShift(first,second,clock.day);
                // A modest boost for shared duties, not an extra approach or a forced chat.
                if(coworkers)chance=clamp(chance+12);
                if(relation.nextInt(100)>=chance)continue;
                int pressure=(first.hunger+second.hunger+first.thirst+second.thirst)/4+
                        relation.tension/2;
                boolean generatedPair=first.generationIndex>0 && second.generationIndex>0;
                if(generatedPair)pressure+=PersonalityLife.conflictBias(first,second);
                int affinityBonus=generatedPair?PersonalityLife.affinityBonus(first,second):0;
                boolean argue=pressure>85 && relation.nextInt(100)<35;
                boolean reconcile=!argue && relation.tension>35 && relation.nextInt(100)<45;
                SocialLife.Kind kind;
                String description;
                String names=first.name+" and "+second.name;
                if(argue) {
                    kind=SocialLife.Kind.TENSE_EXCHANGE;
                    relation.affinity=clamp(relation.affinity-6);
                    relation.trust=clamp(relation.trust-4);
                    relation.tension=clamp(relation.tension+17);
                    relation.arguments++;
                    description=names+(coworkers?" disagreed about their workload at ":" had an argument at ")+first.place.label+".";
                } else if(reconcile) {
                    kind=SocialLife.Kind.RECONCILIATION;
                    relation.affinity=clamp(relation.affinity+3);
                    relation.trust=clamp(relation.trust+4);
                    relation.tension=clamp(relation.tension-18);
                    description=names+(coworkers?" cleared up a workplace disagreement at ":" reconciled at ")+first.place.label+".";
                } else if(coworkers) {
                    kind=relation.conversations<2?SocialLife.Kind.SMALL_TALK:SocialLife.Kind.FRIENDLY_CHAT;
                    relation.affinity=clamp(relation.affinity+2+affinityBonus);
                    relation.trust=clamp(relation.trust+2);
                    relation.tension=clamp(relation.tension-2);
                    description=workTopic(first,second,relation)+" at "+first.place.label+".";
                } else if(relation.conversations<2) {
                    kind=SocialLife.Kind.SMALL_TALK;
                    relation.affinity=clamp(relation.affinity+2+affinityBonus);
                    relation.trust=clamp(relation.trust+1);
                    relation.tension=clamp(relation.tension-1);
                    description=names+" exchanged a few words at "+first.place.label+".";
                } else {
                    kind=SocialLife.Kind.FRIENDLY_CHAT;
                    relation.affinity=clamp(relation.affinity+2+affinityBonus);
                    relation.trust=clamp(relation.trust+2);
                    relation.tension=clamp(relation.tension-2);
                    String[] topics={"their neighborhood","work","recent town life","their plans"};
                    description=names+" chatted about "+topics[relation.nextInt(topics.length)]+
                            " at "+first.place.label+".";
                }
                relation.lastInteractionTick=now;
                relation.conversations++;
                social.add(new SocialLife.Interaction(clock.day,clock.minute,
                        relation.firstId,relation.secondId,first.place,kind,description));
                if(group.size()<=32)TownLife.publish(town,clock,first.id,first.place,description,truth,witnesses);
                else {
                    // Ambient conversations are heard by the participants and nearby contacts, not an entire city district.
                    var event=new TownLife.Event(clock.day,clock.minute,first.id,first.place,first.currentSpace(),description);
                    truth.add(event);
                    for(int w=Math.max(0,i-2);w<Math.min(group.size(),j+3);w++){
                        var witness=group.get(w);
                        if(witness.presentAt(first.place)&&witness.currentSpace().equals(first.currentSpace())){
                            witnesses.add(new TownLife.Observation(witness.id,clock.day,clock.minute,first.place,first.currentSpace(),description));
                            KnowledgeLife.witnessed(town,event,witness.id);
                        }
                    }
                }
                // Social contact also benefits Marco without any AI calls.
                if(first.id.equals("marco") || second.id.equals("marco")) {
                    clock.loneliness=clamp(clock.loneliness-5);
                    clock.mood=clamp(clock.mood+1);
                }
            }
        }
    }
}
