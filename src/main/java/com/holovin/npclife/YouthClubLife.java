package com.holovin.npclife;
import java.util.*;

/** Youth coding club and supervised, time-limited visits in the existing world. */
final class YouthClubLife {
    private YouthClubLife(){}
    record Invite(String id,String name){}
    record View(boolean member,boolean canJoin,boolean canTrain,int sessions,List<Invite> invitable,String guest,boolean canPlay){}
    private static int get(TownLife.Town t,TownLife.Citizen c,String f){return t.industryStocks.getOrDefault("youth:"+c.id+":"+f,0);}
    private static void set(TownLife.Town t,TownLife.Citizen c,String f,int n){t.industryStocks.put("youth:"+c.id+":"+f,n);}
    private static boolean minor(TownLife.Citizen c){return c!=null&&c.alive&&c.generationIndex>0&&c.age>=6&&c.age<18;}
    private static boolean ready(TownLife.Town t,TownLife.Citizen c,WorldState s){return minor(c)&&CultureLife.ready(c,s)&&!NpcJusticeLife.confined(t,c,s);}
    private static boolean clubHours(WorldState s){return s.minute>=1020&&s.minute<1140;}
    private static boolean visitHours(WorldState s){return s.minute>=900&&s.minute<1140;}
    static boolean member(TownLife.Town t,TownLife.Citizen c){return get(t,c,"coding")==1;}
    private static boolean joinable(TownLife.Town t,WorldState s,TownLife.Citizen c){return ready(t,c,s)&&c.age>=10&&!member(t,c)&&c.place==TownLife.Place.LIBRARY&&s.minute>=780&&s.minute<1140;}
    private static boolean trainable(TownLife.Town t,WorldState s,TownLife.Citizen c){return ready(t,c,s)&&member(t,c)&&c.place==TownLife.Place.LIBRARY&&clubHours(s)&&get(t,c,"trained")<s.day;}
    private static void train(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!trainable(t,s,c))throw new IllegalArgumentException("Coding session unavailable / Lezione non disponibile.");
        set(t,c,"trained",s.day);set(t,c,"sessions",get(t,c,"sessions")+1);
        EducationLife.learn(t,c,"technical",2);c.fatigue=Math.min(100,c.fatigue+4);
    }
    static TownLife.Place destination(TownLife.Town t,TownLife.Citizen c,WorldState s){
        if(!minor(c)||RelationshipBoundaryLife.controlled(t,c)||!member(t,c)||s.day%3!=2||s.minute<990||s.minute>1110)return null;
        return TownLife.Place.LIBRARY;
    }
    private static TownLife.Citizen host(TownLife.Town t,TownLife.Citizen guest,WorldState s){
        if(!minor(guest)||get(t,guest,"visit-day")!=s.day||!visitHours(s))return null;
        var h=DemographyLife.byIndex(t,get(t,guest,"visit-host"));
        return minor(h)&&HomeRoutineLife.atHome(h)?h:null;
    }
    static TownLife.Place visitDestination(TownLife.Town t,TownLife.Citizen guest,WorldState s){
        var h=host(t,guest,s);return h!=null&&!RelationshipBoundaryLife.controlled(t,guest)?h.home:null;
    }
    static List<TownLife.Citizen> guests(TownLife.Town t,WorldState s,TownLife.Citizen h){
        if(!minor(h)||!HomeRoutineLife.atHome(h)||!visitHours(s))return List.of();
        var g=DemographyLife.byIndex(t,get(t,h,"guest"));
        return g!=null&&host(t,g,s)==h&&g.place==h.home&&g.travelRemaining==0&&"VISITING_FRIEND".equals(g.activity)?List.of(g):List.of();
    }
    private static boolean eligible(TownLife.Town t,WorldState s,TownLife.Citizen h,TownLife.Citizen g){
        if(h==g||!ready(t,g,s)||RelationshipBoundaryLife.controlled(t,g)||Math.abs(h.age-g.age)>3||h.homeUnit.equals(g.homeUnit)||get(t,g,"visit-day")==s.day)return false;
        if(s.minute+TownLife.travelTime(g.place,h.home)+20>=1140)return false;
        var r=t.peerRelationships.get(SocialNetwork.key(h.id,g.id));
        return r!=null&&r.conversations>=2&&r.affinity>=60&&r.trust>=50&&g.sociability>=30;
    }
    private static List<Invite> invitable(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!ready(t,c,s)||!HomeRoutineLife.atHome(c)||!visitHours(s)||get(t,c,"invited")==s.day)return List.of();
        var list=new ArrayList<Invite>();
        for(var g:t.people.values())if(eligible(t,s,c,g)){
            list.add(new Invite(g.id,g.name));if(list.size()>=6)break;
        }
        return List.copyOf(list);
    }
    static View view(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!minor(c))return new View(false,false,false,0,List.of(),"",false);
        var guests=guests(t,s,c);
        return new View(member(t,c),joinable(t,s,c),trainable(t,s,c),get(t,c,"sessions"),invitable(t,s,c),
            guests.isEmpty()?"":guests.getFirst().name,!guests.isEmpty()&&ready(t,c,s)&&get(t,c,"played")<s.day);
    }
    static String act(TownLife.Town t,WorldState s,String action){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedChild(t,c)||!minor(c))throw new IllegalArgumentException("Youth activity unavailable.");
        if(action.equals("join")){
            if(!joinable(t,s,c))throw new IllegalArgumentException("Join at the library / Iscriviti in biblioteca.");
            set(t,c,"coding",1);return "Joined coding club / Iscrizione al club completata.";
        }
        if(action.equals("leave")){set(t,c,"coding",0);return "Left coding club / Hai lasciato il club.";}
        if(action.equals("train")){train(t,s,c);return "Coding session completed / Lezione di programmazione completata.";}
        if(action.startsWith("invite-")){
            String id=action.substring(7);
            if(invitable(t,s,c).stream().noneMatch(g->g.id().equals(id)))throw new IllegalArgumentException("Friend unavailable / Amico non disponibile.");
            var g=t.people.get(id);
            set(t,c,"invited",s.day);set(t,c,"guest",g.generationIndex);
            set(t,g,"visit-day",s.day);set(t,g,"visit-host",c.generationIndex);
            return g.name+" accepted the invitation / "+g.name+" ha accettato l'invito.";
        }
        if(action.equals("play")){
            if(!view(t,s,c).canPlay())throw new IllegalArgumentException("Wait for your guest / Aspetta il tuo ospite.");
            var g=guests(t,s,c).getFirst();
            var r=t.peerRelationships.get(SocialNetwork.key(c.id,g.id));
            r.affinity=Math.min(100,r.affinity+3);r.trust=Math.min(100,r.trust+2);r.conversations++;r.encounters++;
            EducationLife.learn(t,c,"social",1);EducationLife.learn(t,g,"social",1);set(t,c,"played",s.day);
            return "Played together / Avete giocato insieme.";
        }
        throw new IllegalArgumentException("Unknown youth activity.");
    }
    static void tick(TownLife.Town t,WorldState s){
        if(s.minute==360)for(var c:t.people.values()){
            if(!minor(c)||c.age<10||RelationshipBoundaryLife.controlled(t,c)||get(t,c,"considered")>0)continue;
            set(t,c,"considered",1);
            if(EducationLife.aptitude(c,"technical")>=4&&Math.floorMod(c.personalSeed,3)==0)set(t,c,"coding",1);
        }
        if(s.minute==1110&&s.day%3==2)for(var c:t.people.values())
            if(!RelationshipBoundaryLife.controlled(t,c)&&trainable(t,s,c))train(t,s,c);
    }
}
