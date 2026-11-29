package com.holovin.npclife;

import java.util.*;

/** Shared child welfare rules for every generated resident. */
final class ChildProtectionLife {
    private ChildProtectionLife(){}
    static final int CARE_CAPACITY=6;
    private static String key(TownLife.Citizen c){return "child-protection:"+c.id+":carer";}
    private static String staffKey(TownLife.Citizen c){return "child-protection:"+c.id+":staff";}
    private static boolean minor(TownLife.Citizen c){return c!=null&&c.alive&&DemographyLife.child(c);}
    private static boolean capable(TownLife.Town t,TownLife.Citizen c){
        return c!=null&&c.alive&&c.age>=18&&c.health>25&&!"IN_CUSTODY".equals(c.activity)
            &&!"REGIONAL_TRIP".equals(c.activity)&&!FirstLifeChoice.accountOwned(t,c)&&!RebirthLife.linkedAdult(t,c);
    }
    static boolean isCarer(TownLife.Town t,TownLife.Citizen child,TownLife.Citizen adult){
        return child!=null&&adult!=null&&adult.generationIndex>0&&t.industryStocks.getOrDefault(key(child),0)==adult.generationIndex;
    }
    private static TownLife.Citizen parent(TownLife.Town t,TownLife.Citizen c,String field){
        if(c==null)return null;
        var p=DemographyLife.byIndex(t,DemographyLife.get(t,c,field));
        return p!=null&&p.alive&&p.age>=18?p:null;
    }
    static TownLife.Citizen assigned(TownLife.Town t,TownLife.Citizen c){
        var p=DemographyLife.byIndex(t,t.industryStocks.getOrDefault(key(c),0));
        return p!=null&&p.alive&&p.age>=18?p:null;
    }
    private static boolean staff(TownLife.Town t,TownLife.Citizen a){
        return capable(t,a)&&(t.industryStocks.getOrDefault(staffKey(a),0)==1||"Caregiver".equals(a.occupation));
    }
    private static TownLife.Citizen relative(TownLife.Town t,TownLife.Citizen c){
        var ids=new LinkedHashSet<Integer>();
        for(String f:List.of("parent-a","parent-b")){
            var p=DemographyLife.byIndex(t,DemographyLife.get(t,c,f));
            if(p==null)continue;
            for(String g:List.of("parent-a","parent-b"))ids.add(DemographyLife.get(t,p,g));
        }
        for(int id:ids){
            var a=DemographyLife.byIndex(t,id);
            if(capable(t,a))return a;
        }
        return null;
    }
    /** Once per simulation step, not once per adult. */
    static Set<String> dutyAdults(TownLife.Town t,WorldState s){
        var duty=new HashSet<String>();
        for(var c:t.people.values()){
            if(!minor(c))continue;
            var carer=assigned(t,c);
            if(carer!=null&&carer.homeUnit.equals(c.homeUnit)){if(capable(t,carer))duty.add(carer.id);continue;}
            // School-age children still need an adult at home outside lessons.
            if(c.age>=12||c.age>=6&&(!HomeRoutineLife.atHome(c)||SchoolCommunityLife.classHours(s)))continue;
            var a=parent(t,c,"parent-a");var b=parent(t,c,"parent-b");
            boolean first=capable(t,a)&&a.homeUnit.equals(c.homeUnit);
            boolean second=capable(t,b)&&b.homeUnit.equals(c.homeUnit);
            // Rotate the home duty between co-resident parents in the daytime.
            if(first&&second){
                // Prefer an adult already present to avoid leaving a gap at handover.
                boolean aHome=HomeRoutineLife.atHome(a),bHome=HomeRoutineLife.atHome(b);
                duty.add((aHome!=bHome?(aHome?a:b):(s.minute<840?a:b)).id);
            }
            else if(first)duty.add(a.id);
            else if(second)duty.add(b.id);
        }
        return duty;
    }
    private static void place(TownLife.Town t,TownLife.Citizen c,TownLife.Citizen adult,WorldState s){
        RentalLife.moveHome(t,c,adult.home,adult.homeUnit);
        c.place=c.home;c.destination=c.home;c.travelRemaining=0;c.activity="AT_HOME";
        t.industryStocks.put(key(c),adult.generationIndex);
        if(RebirthLife.linkedChild(t,c))RebirthLife.childEnterHome(t);
        ArchiveLife.record(t,"child-care:"+c.id+":"+adult.id+":"+s.day,s.day,s.minute,"Population",c.name+" entered care with "+adult.name+".");
    }
    /** A single census. Existing placements are reused; allocate new staff in batches. */
    static boolean ensure(TownLife.Town t,WorldState s){
        var waiting=new ArrayList<TownLife.Citizen>();
        var load=new HashMap<Integer,Integer>();
        var carers=new ArrayList<TownLife.Citizen>();
        boolean changed=false;
        for(var c:t.people.values()){
            if(staff(t,c))carers.add(c);
            if(!minor(c))continue;
            var previous=assigned(t,c);
            if(previous!=null&&previous.homeUnit.equals(c.homeUnit))load.merge(previous.generationIndex,1,Integer::sum);
        }
        for(var c:t.people.values()){
            if(!minor(c))continue;
            var a=parent(t,c,"parent-a");var b=parent(t,c,"parent-b");
            // A living parent is not lost merely because they are ill, travelling, or player-controlled.
            var living=a!=null&&a.homeUnit.equals(c.homeUnit)?a:b!=null&&b.homeUnit.equals(c.homeUnit)?b:a!=null?a:b;
            if(living!=null){
                // Preserve normal households; reunite a child only when both
                // existing parents live elsewhere, or a care placement ends.
                if(t.industryStocks.getOrDefault(key(c),0)!=0||
                   !(a!=null&&a.homeUnit.equals(c.homeUnit)||b!=null&&b.homeUnit.equals(c.homeUnit))){
                    RentalLife.moveHome(t,c,living.home,living.homeUnit);
                    c.place=c.home;c.destination=c.home;c.travelRemaining=0;c.activity="AT_HOME";
                    t.industryStocks.put(key(c),0);
                    if(RebirthLife.linkedChild(t,c))RebirthLife.childEnterHome(t);
                    changed=true;
                }
                continue;
            }
            var previous=assigned(t,c);
            if(previous!=null&&previous.homeUnit.equals(c.homeUnit))continue;
            var kin=relative(t,c);
            if(kin!=null){place(t,c,kin,s);changed=true;}
            else waiting.add(c);
        }
        int free=carers.stream().mapToInt(a->Math.max(0,CARE_CAPACITY-load.getOrDefault(a.generationIndex,0))).sum();
        if(waiting.size()>free){
            int need=(waiting.size()-free+CARE_CAPACITY-1)/CARE_CAPACITY;
            int last=t.people.values().stream().mapToInt(a->a.generationIndex).max().orElse(0);
            int count=(int)Math.min(need,Math.min(PopulationGenerator.MAX_GENERATED-DemographyLife.living(t),PopulationGenerator.MAX_HISTORICAL_ID-last));
            if(count>0)for(var adult:PopulationGenerator.addBulk(t,count)){
                adult.age=35;adult.occupation="Caregiver";adult.employed=false;
                RentalLife.moveHome(t,adult,TownLife.Place.NORTH_RESIDENCES,TownLife.privateUnit(adult.id));
                adult.place=adult.home;adult.destination=adult.home;adult.travelRemaining=0;adult.activity="AT_HOME";
                t.industryStocks.put(staffKey(adult),1);carers.add(adult);
            }
        }
        int i=0;
        for(var c:waiting){
            while(i<carers.size()&&load.getOrDefault(carers.get(i).generationIndex,0)>=CARE_CAPACITY)i++;
            if(i>=carers.size())break; // retry at the next welfare check if capacity is exhausted
            var adult=carers.get(i);place(t,c,adult,s);load.merge(adult.generationIndex,1,Integer::sum);changed=true;
        }
        return changed;
    }
    private static TownLife.Citizen presentAdult(TownLife.Town t,TownLife.Citizen c){
        var a=assigned(t,c);
        if(a!=null&&HomeRoutineLife.atHome(a)&&a.homeUnit.equals(c.homeUnit))return a;
        for(String f:List.of("parent-a","parent-b")){
            var p=parent(t,c,f);
            if(p!=null&&HomeRoutineLife.atHome(p)&&p.homeUnit.equals(c.homeUnit))return p;
        }
        return null;
    }
    static boolean canPlay(TownLife.Town t,TownLife.Citizen c){
        return minor(c)&&c.age>=3&&RebirthLife.awakePresent(c)&&HomeRoutineLife.atHome(c);
    }
    static boolean birthday(TownLife.Town t,WorldState s,TownLife.Citizen c){
        int born=c==null?0:DemographyLife.get(t,c,"born");
        return minor(c)&&born>0&&s.day>born&&(s.day-born)%365==0
            &&HomeRoutineLife.atHome(c)&&RebirthLife.awakePresent(c)&&t.industryStocks.getOrDefault("birthday:"+c.id,0)!=s.day;
    }
    // The game's fixed calendar starts March 1: day 300 is December 25,
    // day 307 January 1, and day 1 the first day of spring.
    static String holiday(int day){
        return switch(CalendarLife.dayOfYear(day)){case 300->"Christmas";case 307->"New Year";case 1->"Spring festival";default->"";};
    }
    private static void celebrate(TownLife.Town t,WorldState s,TownLife.Citizen c,TownLife.Citizen adult,boolean birthday){
        if(birthday){
            t.industryStocks.put("birthday:"+c.id,s.day);
            ArchiveLife.record(t,"birthday:"+c.id+":"+s.day,s.day,s.minute,"Population",c.name+" celebrated a birthday with "+adult.name+".");
        }else{
            String k="family-holiday:"+c.homeUnit;
            if(t.industryStocks.getOrDefault(k,0)==s.day)return;
            t.industryStocks.put(k,s.day);
            ArchiveLife.record(t,"holiday:"+c.homeUnit+":"+s.day,s.day,s.minute,"Population",c.name+"'s household celebrated "+holiday(s.day)+".");
        }
        // A small gift is paid from the adult's existing cash, not minted.
        if(adult.money>=25){adult.money-=5;c.money+=5;}
    }
    record FamilyScene(boolean careHome,int children,int residents,String holiday,boolean birthday){}
    static FamilyScene scene(TownLife.Town t,WorldState s,TownLife.Citizen self){
        int children=0,residents=0;boolean care=false,birthday=false;
        if(self!=null&&self.alive){
            for(var c:t.people.values()){
                if(!c.alive||!c.homeUnit.equals(self.homeUnit))continue;
                residents++;
                if(staff(t,c))care=true;
                if(minor(c)){
                    children++;
                    int born=DemographyLife.get(t,c,"born");
                    if(born>0&&s.day>born&&(s.day-born)%365==0)birthday=true;
                }
            }
        }
        return new FamilyScene(care,children,residents,holiday(s.day),birthday);
    }
    /** Pay on-duty residential staff from municipal funds, at most once per day. */
    static void payCarers(TownLife.Town t,WorldState s){
        if(s.minute!=1080)return;
        var paid=new HashSet<Integer>();
        for(var child:t.people.values()){
            if(!minor(child))continue;
            var adult=assigned(t,child);
            if(adult==null||!staff(t,adult)||!adult.homeUnit.equals(child.homeUnit)||!HomeRoutineLife.atHome(adult)||!paid.add(adult.generationIndex))continue;
            String k="child-care-pay:"+adult.id;
            if(t.industryStocks.getOrDefault(k,0)>=s.day)continue;
            int amount=30,city=MunicipalLife.balance(t,MunicipalLife.CITY);
            if(city-MunicipalLife.RESERVE<amount)continue;
            t.employerFunds.put(MunicipalLife.CITY,city-amount);
            adult.money=Math.addExact(adult.money,amount);
            t.industryStocks.put(k,s.day);
        }
    }
    static void tick(TownLife.Town t,WorldState s){
        if(s.minute%30!=0)return;
        ensure(t,s);
        payCarers(t,s);
        for(var c:t.people.values()){
            if(!minor(c)||!HomeRoutineLife.atHome(c))continue;
            var adult=presentAdult(t,c);
            if(adult==null)continue;
            if(c.food<2&&adult.food>=2){adult.food--;c.food++;}
            if(c.water<2&&adult.water>=2){adult.water--;c.water++;}
            if(s.minute==960&&canPlay(t,c)&&!RebirthLife.linkedChild(t,c))play(t,s,c);
            if(s.minute>=1080&&s.minute<=1200&&RebirthLife.awakePresent(c)&&RebirthLife.awakePresent(adult)){
                if(birthday(t,s,c))celebrate(t,s,c,adult,true);
                if(!holiday(s.day).isEmpty())celebrate(t,s,c,adult,false);
            }
        }
    }
    private static void play(TownLife.Town t,WorldState s,TownLife.Citizen c){
        String k="child-play:"+c.id;
        if(t.industryStocks.getOrDefault(k,0)==s.day)return;
        t.industryStocks.put(k,s.day);EducationLife.learn(t,c,"technical",1);
        c.fatigue=Math.min(100,c.fatigue+1);
    }
    static String activity(TownLife.Town t,WorldState s,boolean birthday){
        var c=RebirthLife.child(t);
        if(birthday){
            var adult=c==null?null:presentAdult(t,c);
            if(!birthday(t,s,c)||adult==null)throw new IllegalArgumentException("Birthday celebration unavailable / Festa non disponibile.");
            celebrate(t,s,c,adult,true);
            return "Happy birthday / Buon compleanno!";
        }
        if(!canPlay(t,c))throw new IllegalArgumentException("Toys are unavailable / Giocattoli non disponibili.");
        play(t,s,c);
        return "Played with toys / Hai giocato con i giocattoli.";
    }
}
