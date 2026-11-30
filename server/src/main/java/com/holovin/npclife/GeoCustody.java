package com.holovin.npclife;

import java.util.ArrayList;
import java.util.List;

/** Short institutional activities. The living citizen is authoritative after rebirth. */
final class GeoCustody {
    private GeoCustody(){}
    record Activity(int minutes,String message){}
    private static String key(TownLife.Town t,String action){return "custody-activity:"+t.player.incarnation+":"+action;}
    private static int time(WorldState s){return (s.day-1)*1440+s.minute+1;}
    private static boolean ready(TownLife.Town t,WorldState s,String action){return t.industryStocks.getOrDefault(key(t,action),0)<=time(s);}
    private static void add(List<GeoProjection.Choice> list,TownLife.Town t,WorldState s,String action,String label){
        if(ready(t,s,action))list.add(new GeoProjection.Choice("custody-"+action,label));
    }
    // Fictional ordinary prison routine, not the operating schedule of a real facility.
    static boolean prison(TownLife.Town t,WorldState s){return "PRISON".equals(JusticeLife.view(t,s).status());}
    private static String yardKey(TownLife.Town t,WorldState s){return key(t,"yard:"+JusticeLife.view(t,s).convictions());}
    static boolean yardHours(WorldState s){return s.minute>=540&&s.minute<660||s.minute>=900&&s.minute<1020;}
    static boolean inYard(TownLife.Town t,WorldState s){
        return prison(t,s)&&yardHours(s)&&t.industryStocks.getOrDefault(yardKey(t,s),0)>time(s);
    }
    static String roomId(TownLife.Town t,WorldState s){return inYard(t,s)?"PRISON_YARD":prison(t,s)?"PRISON_CELL":"CUSTODY";}
    static int nextYard(WorldState s){
        if(s.minute<540)return 540-s.minute;
        if(s.minute<900)return 900-s.minute;
        return 1440-s.minute+540;
    }
    static long inmateCount(TownLife.Town t,WorldState s){
        var self=RebirthLife.child(t);
        return t.people.values().stream().filter(c->c!=self&&NpcJusticeLife.confined(t,c,s)).count()+(prison(t,s)?1:0);
    }
    static List<TownLife.Citizen> yardResidents(TownLife.Town t,WorldState s){
        if(!inYard(t,s))return List.of();
        var self=RebirthLife.child(t);
        return t.people.values().stream().filter(c->c!=self&&NpcJusticeLife.confined(t,c,s))
            .sorted(java.util.Comparator.comparing(c->c.id)).limit(12).toList();
    }
    static int fastForwardMinutes(TownLife.Town t,WorldState s){
        // Commit each hour (or phase boundary) separately, with normal world ticks.
        return JusticeLife.waitDuration(t,s,60);
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s){
        if(!JusticeLife.confined(t))return List.of();
        var result=new ArrayList<GeoProjection.Choice>();
        result.add(new GeoProjection.Choice("custody-fast-forward","Fast-forward until release / Avanza fino alla liberazione"));
        if(prison(t,s))result.add(new GeoProjection.Choice("custody-population","Inmates: "+inmateCount(t,s)+" / Detenuti: "+inmateCount(t,s)));
        if(inYard(t,s)){
            result.add(new GeoProjection.Choice("custody-yard-return","Return to cell / Torna in cella"));
            add(result,t,s,"exercise","Exercise / Fai esercizi · 10 min");
            add(result,t,s,"yard-sit","Sit outdoors / Siediti all’aperto · 15 min");
            add(result,t,s,"water","Drink water / Bevi · 2 min");
            add(result,t,s,"read","Read a book / Leggi un libro · 20 min");
            add(result,t,s,"work","Institutional chores / Lavori interni · 30 min");
            return List.copyOf(result);
        }
        if(prison(t,s)){
            if(s.minute>=480&&s.minute<1080){
                add(result,t,s,"library","Borrow a book / Prendi un libro · 10 min");
                add(result,t,s,"work","Institutional chores / Lavori interni · 30 min");
            }
            if(yardHours(s))result.add(new GeoProjection.Choice("custody-yard-enter","Go to exercise yard / Esci in cortile"));
            else if(nextYard(s)<JusticeLife.view(t,s).minutesRemaining())result.add(new GeoProjection.Choice("custody-yard-wait","Wait toward outdoor recreation (max 30 min) / Attendi l’ora d’aria (max 30 min)"));
        }
        add(result,t,s,"meal","Eat a meal / Mangia · 15 min");
        add(result,t,s,"water","Drink water / Bevi · 2 min");
        add(result,t,s,"wash","Wash at the sink / Lavati · 5 min");
        add(result,t,s,"rest","Rest on the bed / Riposa · 30 min");
        add(result,t,s,"read","Read a book / Leggi · 20 min");
        add(result,t,s,"exercise","Exercise / Fai esercizi · 10 min");
        result.add(new GeoProjection.Choice("custody-reason","Ask why you are detained / Chiedi il motivo della custodia"));
        result.add(new GeoProjection.Choice("custody-question","Ask duty officer about release / Chiedi quando esci"));
        result.add(new GeoProjection.Choice("custody-wait","Wait 15 minutes / Attendi 15 minuti"));
        return List.copyOf(result);
    }
    static TownLife.Citizen officer(TownLife.Town t,WorldState s){
        var self=RebirthLife.child(t);
        return t.people.values().stream().filter(c->c!=self&&c.alive&&PoliceLife.officer(c)&&c.place==TownLife.Place.OFFICE
                &&c.travelRemaining==0&&PoliceLife.scheduled(c,s.day,s.minute)&&!NpcJusticeLife.confined(t,c,s))
                .sorted(java.util.Comparator.comparing(c->c.id)).findFirst().orElse(null);
    }
    static Activity perform(TownLife.Town t,WorldState s,String id){
        if(!JusticeLife.confined(t)||choices(t,s).stream().noneMatch(a->a.id().equals(id))||id.equals("custody-wait")||id.equals("custody-fast-forward"))
            throw new IllegalArgumentException("Activity unavailable in custody / Attività non disponibile.");
        if(id.equals("custody-population"))return new Activity(0,"Current inmate population / Detenuti presenti: "+inmateCount(t,s));
        if(id.equals("custody-yard-enter")){
            int end=s.minute<660?660:1020;
            t.industryStocks.put(yardKey(t,s),time(s)+Math.min(end-s.minute,JusticeLife.view(t,s).minutesRemaining()));
            return new Activity(0,"Outdoor recreation / Ora d’aria");
        }
        if(id.equals("custody-yard-return")){
            t.industryStocks.remove(yardKey(t,s));
            return new Activity(0,"Returned to cell / Rientrato in cella");
        }
        if(id.equals("custody-yard-wait"))return new Activity(Math.min(30,nextYard(s)),"Waited toward outdoor recreation / Attesa verso l’ora d’aria.");
        var c=RebirthLife.child(t);
        boolean linked=RebirthLife.linkedAdult(t,c);
        var player=t.player;
        int hunger=linked?c.hunger:player.hunger,thirst=linked?c.thirst:player.thirst,fatigue=linked?c.fatigue:player.fatigue;
        int hygiene=linked?RebirthLife.hygiene(t,c):player.hygiene;
        String action=id.substring("custody-".length());
        int minutes,cooldown;
        String message;
        switch(action){
            case "meal" -> {hunger=Math.max(0,hunger-35);minutes=15;cooldown=240;message="Meal served. / Pasto servito.";}
            case "water" -> {thirst=Math.max(0,thirst-30);minutes=2;cooldown=15;message="You drank water. / Hai bevuto acqua.";}
            case "wash" -> {hygiene=Math.min(100,hygiene+30);minutes=5;cooldown=30;message="You washed at the sink. / Ti sei lavato.";}
            case "rest" -> {fatigue=Math.max(0,fatigue-25);minutes=30;cooldown=30;message="You rested on the bed. / Hai riposato.";}
            case "read" -> {
                int page=t.industryStocks.merge(key(t,"pages"),1,Integer::sum);
                String[] passages={"The town was quiet before dawn. / La città era silenziosa prima dell'alba.",
                    "Every choice opens a different road. / Ogni scelta apre una strada diversa.",
                    "Time changes people, even in silence. / Il tempo cambia le persone, anche nel silenzio."};
                minutes=20;cooldown=20;message="Read page "+page+". "+passages[(page-1)%passages.length];
            }
            case "library" -> {t.industryStocks.put(key(t,"borrowed-book"),1);minutes=10;cooldown=1440;message="A library book was delivered to your cell. / Un libro è arrivato in cella.";}
            case "work" -> {
                if(linked)c.money+=2;else player.money+=2;
                fatigue=Math.min(100,fatigue+12);thirst=Math.min(100,thirst+8);
                minutes=30;cooldown=120;message="Institutional chores completed. Earned €2. / Lavori completati. Guadagnati 2 euro.";
            }
            case "yard-sit" -> {fatigue=Math.max(0,fatigue-8);minutes=15;cooldown=15;message="You relaxed outdoors. / Ti sei riposato all’aperto.";}
            case "exercise" -> {fatigue=Math.min(100,fatigue+8);thirst=Math.min(100,thirst+5);minutes=10;cooldown=20;message="You finished a short exercise session. / Hai finito gli esercizi.";}
            case "reason" -> {return new Activity(0,JusticeLife.custodyExplanation(t,s,true)+" / "+JusticeLife.custodyExplanation(t,s,false));}
            case "question" -> {
                var view=JusticeLife.view(t,s);var guard=officer(t,s);
                String who=guard==null?"Duty desk / Centralino":guard.name;
                String stage=view.status().equals("DETAINED")?"Next court stage / Prossima fase":"Sentence remaining / Pena residua";
                return new Activity(0,who+": "+stage+" · "+view.minutesRemaining()+" min.");
            }
            default -> throw new IllegalArgumentException("Unknown custody activity.");
        }
        if(linked){
            c.hunger=hunger;c.thirst=thirst;c.fatigue=fatigue;
            EducationLife.set(t,c,"dirt",100-hygiene);
            RebirthLife.synchronize(t);
        }else{
            player.hunger=hunger;player.thirst=thirst;player.fatigue=fatigue;player.hygiene=hygiene;
        }
        t.industryStocks.put(key(t,action),time(s)+cooldown);
        return new Activity(minutes,message);
    }
}
