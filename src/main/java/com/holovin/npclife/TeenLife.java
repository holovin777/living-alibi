package com.holovin.npclife;

/** Optional youth activities: no adult job or diploma is granted by a shortcut. */
final class TeenLife {
    private TeenLife(){}
    static final int PAY=6,DURATION=30,RESERVE=20;
    enum Path {
        TECHNOLOGY("Technology / Tecnologia","technical"),
        HEALTH("Healthcare / Sanità","academic"),
        PEOPLE("People and services / Persone e servizi","social"),
        BUSINESS("Business / Commercio","commerce");
        final String label,skill;
        Path(String label,String skill){this.label=label;this.skill=skill;}
    }
    record View(String path,String pathLabel,int earned,int shifts,int chores,boolean canChore,boolean canStart,boolean active,int progress){}
    private static int get(TownLife.Town t,TownLife.Citizen c,String f){return t.industryStocks.getOrDefault("teen:"+c.id+":"+f,0);}
    private static void set(TownLife.Town t,TownLife.Citizen c,String f,int n){t.industryStocks.put("teen:"+c.id+":"+f,n);}
    private static boolean teen(TownLife.Citizen c){return c!=null&&c.alive&&c.generationIndex>0&&c.age>=13&&c.age<18;}
    private static boolean ready(TownLife.Town t,TownLife.Citizen c,WorldState s){
        return teen(c)&&CultureLife.ready(c,s)&&!NpcJusticeLife.confined(t,c,s);
    }
    private static Path path(TownLife.Town t,TownLife.Citizen c){
        int n=get(t,c,"path");return n>0&&n<=Path.values().length?Path.values()[n-1]:null;
    }
    private static void choose(TownLife.Town t,TownLife.Citizen c,Path p){set(t,c,"path",p.ordinal()+1);}
    private static boolean hours(WorldState s){return !SchoolCommunityLife.classHours(s)&&s.minute>=840&&s.minute<1050;}
    private static boolean active(TownLife.Town t,TownLife.Citizen c,WorldState s){return get(t,c,"active")==s.day;}
    private static boolean atLibrary(TownLife.Citizen c){return c.place==TownLife.Place.LIBRARY&&!HomeRoutineLife.atHome(c);}
    private static boolean funded(TownLife.Town t){return t.employerFunds.getOrDefault("library",0)>=RESERVE+PAY;}
    private static boolean startable(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return ready(t,c,s)&&c.age>=16&&hours(s)&&s.minute+DURATION<=1050&&atLibrary(c)
            &&funded(t)&&!active(t,c,s)&&get(t,c,"worked")<s.day;
    }
    private static TownLife.Citizen payer(TownLife.Town t,TownLife.Citizen c){
        var a=DemographyLife.guardian(t,c);
        return a!=null&&a.alive&&a.money>=82&&HomeRoutineLife.atHome(a)&&RebirthLife.awakePresent(a)&&a.homeUnit.equals(c.homeUnit)?a:null;
    }
    private static boolean choreable(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return ready(t,c,s)&&hours(s)&&HomeRoutineLife.atHome(c)&&get(t,c,"chore-day")<s.day&&payer(t,c)!=null;
    }
    private static void credit(TownLife.Town t,TownLife.Citizen c,int n){
        c.money=Math.addExact(c.money,n);set(t,c,"earned",Math.addExact(get(t,c,"earned"),n));
    }
    private static void chore(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!choreable(t,s,c))throw new IllegalArgumentException("Household task unavailable / Aiuto in casa non disponibile.");
        payer(t,c).money-=2;credit(t,c,2);
        set(t,c,"chore-day",s.day);set(t,c,"chores",get(t,c,"chores")+1);
        c.fatigue=Math.min(100,c.fatigue+3);EducationLife.learn(t,c,"social",1);
    }
    private static void start(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!startable(t,s,c))throw new IllegalArgumentException("Library shift unavailable / Turno non disponibile.");
        set(t,c,"active",s.day);set(t,c,"progress",0);set(t,c,"last-minute",s.minute);
    }
    private static void stop(TownLife.Town t,TownLife.Citizen c){set(t,c,"active",0);set(t,c,"progress",0);}
    private static boolean wantsShift(TownLife.Town t,TownLife.Citizen c,WorldState s){
        return teen(c)&&c.age>=16&&!RelationshipBoundaryLife.controlled(t,c)&&Math.floorMod(c.personalSeed+s.day,4)==0
            &&get(t,c,"worked")<s.day&&funded(t)&&s.minute>=870&&s.minute<=970;
    }
    static TownLife.Place destination(TownLife.Town t,TownLife.Citizen c,WorldState s){
        return wantsShift(t,c,s)||teen(c)&&!RelationshipBoundaryLife.controlled(t,c)&&active(t,c,s)?TownLife.Place.LIBRARY:null;
    }
    static View view(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(c==null)return new View("","",0,0,0,false,false,false,0);
        var p=path(t,c);
        return new View(p==null?"":p.name(),p==null?"Undecided / Da scegliere":p.label,get(t,c,"earned"),get(t,c,"shifts"),get(t,c,"chores"),
            choreable(t,s,c),startable(t,s,c),teen(c)&&active(t,c,s),get(t,c,"progress"));
    }
    static String act(TownLife.Town t,WorldState s,String action){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedChild(t,c)||!teen(c))throw new IllegalArgumentException("Teen activity unavailable.");
        if(action.startsWith("path-")){
            if(!HomeRoutineLife.atHome(c))throw new IllegalArgumentException("Choose your career interest at home.");
            choose(t,c,Path.valueOf(action.substring(5)));
            return "Career interest saved / Interesse professionale salvato.";
        }
        return switch(action){
            case "chore"->{chore(t,s,c);yield "Earned EUR 2 helping at home / Hai guadagnato 2 EUR aiutando in casa.";}
            case "shift"->{start(t,s,c);yield "Library shift started / Turno iniziato.";}
            case "cancel"->{stop(t,c);yield "Shift cancelled / Turno interrotto.";}
            default->throw new IllegalArgumentException("Unknown teen activity.");
        };
    }
    static void tick(TownLife.Town t,WorldState s){
        for(var c:t.people.values()){
            if(!teen(c))continue;
            boolean autonomous=!RelationshipBoundaryLife.controlled(t,c);
            if(s.minute==360&&autonomous&&path(t,c)==null){
                Path best=Path.TECHNOLOGY;
                for(var p:Path.values())if(EducationLife.aptitude(c,p.skill)>EducationLife.aptitude(c,best.skill))best=p;
                choose(t,c,best);
            }
            if(s.minute==960&&autonomous&&choreable(t,s,c))chore(t,s,c);
            if(active(t,c,s)){
                if(!ready(t,c,s)||!hours(s)||!atLibrary(c)||!funded(t)){stop(t,c);continue;}
                int last=get(t,c,"last-minute");
                if(last==s.minute)continue;
                if(last+1!=s.minute){stop(t,c);continue;}
                set(t,c,"last-minute",s.minute);
                int progress=get(t,c,"progress")+1;set(t,c,"progress",progress);
                if(progress>=DURATION){
                    t.employerFunds.put("library",t.employerFunds.getOrDefault("library",0)-PAY);
                    credit(t,c,PAY);set(t,c,"worked",s.day);set(t,c,"shifts",get(t,c,"shifts")+1);
                    EducationLife.learn(t,c,"technical",1);c.fatigue=Math.min(100,c.fatigue+4);
                    stop(t,c);
                }
            }else if(autonomous&&wantsShift(t,c,s)&&startable(t,s,c))start(t,s,c);
        }
    }
}
