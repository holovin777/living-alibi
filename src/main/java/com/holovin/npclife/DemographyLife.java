package com.holovin.npclife;

import java.util.List;
import java.util.HashSet;
import java.util.Set;

/** Deterministic generations; historical resident IDs are never reused. */
final class DemographyLife {
    private DemographyLife(){}
    static final String LAST="demography:last-day", BIRTHS="demography:births", DEATHS="demography:deaths",
            PENSIONS="demography:pensions", INHERITED="demography:inherited";
    static final int CHILD_DAILY_CASH=18, WEEKLY_PENSION=35;
    static final List<String> FIELDS=List.of("parent-a","parent-b","partner","union-day","born","last-birth","children","estate","played-incarnation","sex");
    static String key(TownLife.Citizen c,String field){return "demography:"+c.id+":"+field;}
    static int get(TownLife.Town t,String k){return t.industryStocks.getOrDefault(k,0);}
    static void set(TownLife.Town t,String k,int n){t.industryStocks.put(k,n);}
    static int get(TownLife.Town t,TownLife.Citizen c,String f){return get(t,key(c,f));}
    static void set(TownLife.Town t,TownLife.Citizen c,String f,int n){set(t,key(c,f),n);}
    static void ensure(TownLife.Town t){
        for(String k:List.of(LAST,BIRTHS,DEATHS,PENSIONS,INHERITED))t.industryStocks.putIfAbsent(k,0);
        for(var c:t.people.values())if(c.generationIndex>0)
            for(String f:FIELDS)t.industryStocks.putIfAbsent(key(c,f),0);
    }
    static TownLife.Citizen byIndex(TownLife.Town t,int n){
        if(n<=0)return null;
        var direct=t.people.get(PopulationGenerator.residentId(n));
        if(direct!=null&&direct.generationIndex==n)return direct;
        return t.people.values().stream().filter(c->c.generationIndex==n).findFirst().orElse(null);
    }
    static boolean child(TownLife.Citizen c){return c.generationIndex>0&&c.age<18;}
    static boolean workingAge(TownLife.Citizen c){return !child(c)&&!"Retired".equals(c.occupation);}
    static long living(TownLife.Town t){return t.people.values().stream().filter(c->c.generationIndex>0&&c.alive).count();}
    static boolean parentAge(TownLife.Citizen c){return c.alive&&c.generationIndex>0&&c.age>=21&&c.age<=42;}
    static Set<Integer> ancestors(TownLife.Town t,TownLife.Citizen c){
        Set<Integer> result=new HashSet<>();
        collect(t,c,result);
        return result;
    }
    private static void collect(TownLife.Town t,TownLife.Citizen c,Set<Integer> result){
        if(c==null||!result.add(c.generationIndex))return;
        collect(t,byIndex(t,get(t,c,"parent-a")),result);
        collect(t,byIndex(t,get(t,c,"parent-b")),result);
    }
    static boolean canPair(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b){
        if(a==null||b==null||a==b||!parentAge(a)||!parentAge(b)||get(t,a,"partner")!=0||get(t,b,"partner")!=0)return false;
        var relation=t.peerRelationships.get(SocialNetwork.key(a.id,b.id));
        if(relation==null||relation.trust<60||relation.affinity<65||relation.tension>25)return false;
        return java.util.Collections.disjoint(ancestors(t,a),ancestors(t,b));
    }
    static boolean pair(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day){
        if(!canPair(t,a,b))return false;
        set(t,a,"partner",b.generationIndex);set(t,b,"partner",a.generationIndex);
        set(t,a,"union-day",day);set(t,b,"union-day",day);
        return true;
    }
    static boolean canBirth(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day){
        return canBirth(t,a,b,day,false);
    }
    private static boolean canBirth(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day,boolean initial){
        if(a==null||b==null||a==b||!ResidentSexLife.biologicalPair(t,a,b)||!parentAge(a)||!parentAge(b)||get(t,a,"partner")!=b.generationIndex||get(t,b,"partner")!=a.generationIndex||
                (!initial&&day-get(t,a,"union-day")<(RebirthLife.randomBirth(t)?30:270))||get(t,a,"children")>=2||get(t,b,"children")>=2||
                (get(t,a,"last-birth")>0&&day-get(t,a,"last-birth")<1095)||
                (get(t,b,"last-birth")>0&&day-get(t,b,"last-birth")<1095)||
                a.money<(initial?20:100)||b.money<(initial?20:100)||living(t)>=PopulationGenerator.MAX_GENERATED)return false;
        return t.people.values().stream().mapToInt(c->c.generationIndex).max().orElse(0)<PopulationGenerator.MAX_HISTORICAL_ID;
    }
    static TownLife.Citizen birth(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day){
        return birth(t,a,b,day,false);
    }
    // A household formed before the simulation calendar began may have a baby
    // on day one. This is world generation, never a subsequent player action.
    static TownLife.Citizen initialBirth(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b){
        if(a==null||b==null||get(t,a,"union-day")!=0||get(t,b,"union-day")!=0
                ||get(t,a,"children")!=0||get(t,b,"children")!=0)return null;
        return birth(t,a,b,1,true);
    }
    static boolean birthNowParent(TownLife.Town t,TownLife.Citizen c){
        return c!=null&&parentAge(c)&&c.money>=10&&!FirstLifeChoice.accountOwned(t,c);
    }
    static boolean canBirthNow(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b){
        return a!=b&&birthNowParent(t,a)&&birthNowParent(t,b)&&ResidentSexLife.biologicalPair(t,a,b)
                &&get(t,a,"partner")==b.generationIndex&&get(t,b,"partner")==a.generationIndex
                &&java.util.Collections.disjoint(ancestors(t,a),ancestors(t,b))
                &&living(t)<PopulationGenerator.MAX_GENERATED
                &&t.people.values().stream().mapToInt(c->c.generationIndex).max().orElse(0)<PopulationGenerator.MAX_HISTORICAL_ID;
    }
    static TownLife.Citizen birthNow(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,WorldState clock){
        if(RebirthLife.phase(t)!=RebirthLife.CHOICE||!canBirthNow(t,a,b))return null;
        return createNewborn(t,a,b,clock.day,clock.minute,FirstLifeChoice.preferredSex(t));
    }
    private static TownLife.Citizen birth(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day,boolean initial){
        if(!canBirth(t,a,b,day,initial))return null;
        return createNewborn(t,a,b,day,360,0);
    }
    private static TownLife.Citizen createNewborn(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b,int day,int minute,int preferredSex){
        int next=t.people.values().stream().mapToInt(c->c.generationIndex).max().orElse(0)+1;
        if(next>PopulationGenerator.MAX_HISTORICAL_ID)return null;
        String id=PopulationGenerator.residentId(next);
        String[] names={"Anna","Lorenzo","Mia","Tommaso","Emma","Matteo","Giulia","Leo"};
        String surname=a.name.substring(a.name.lastIndexOf(' ')+1);
        int sex=preferredSex==ResidentSexLife.MALE||preferredSex==ResidentSexLife.FEMALE?preferredSex:next%2==0?ResidentSexLife.FEMALE:ResidentSexLife.MALE;
        int nameIndex=Math.floorMod(next,names.length);
        if((nameIndex%2==0)!=(sex==ResidentSexLife.FEMALE))nameIndex^=1;
        var c=new TownLife.Citizen(id,names[nameIndex]+" "+surname,"Child",a.home);
        c.age=0;c.money=20;c.food=2;c.water=2;c.employed=false;c.occupation="Child";c.activity="AT_HOME";
        c.generationIndex=next;c.personalSeed=a.personalSeed^Long.rotateLeft(b.personalSeed,17)^next;
        c.sociability=GenealogyLife.inheritedTrait(a.sociability,b.sociability,c.personalSeed);
        c.carefulness=GenealogyLife.inheritedTrait(a.carefulness,b.carefulness,Long.rotateLeft(c.personalSeed,21));
        c.curiosity=GenealogyLife.inheritedTrait(a.curiosity,b.curiosity,Long.rotateLeft(c.personalSeed,43));
        c.goal="FIND_BALANCE";
        c.home=a.home;c.homeUnit=a.homeUnit;c.workplace=TownLife.Place.SCHOOL;
        a.money-=10;b.money-=10;t.people.put(id,c);
        ensure(t);
        EducationLife.ensureResident(t,c);
        set(t,c,"parent-a",a.generationIndex);set(t,c,"parent-b",b.generationIndex);set(t,c,"born",day);
        set(t,c,"sex",sex);
        ConvictionLife.upbringing(t,c,a,b);
        ClinicalLife.inherit(t,c,a,b);
        for(var p:List.of(a,b)){set(t,p,"children",get(t,p,"children")+1);set(t,p,"last-birth",day);}
        set(t,BIRTHS,Math.addExact(get(t,BIRTHS),1));
        ArchiveLife.record(t,"birth:"+c.id,day,minute,"Population",c.name+" was born.");
        return c;
    }
    static TownLife.Citizen guardian(TownLife.Town t,TownLife.Citizen c){
        var a=byIndex(t,get(t,c,"parent-a"));var b=byIndex(t,get(t,c,"parent-b"));
        if(a!=null&&a.alive)return a;
        return b!=null&&b.alive?b:ChildProtectionLife.assigned(t,c);
    }
    static void support(TownLife.Town t,TownLife.Citizen c){
        if(c.money>=CHILD_DAILY_CASH)return;
        for(String f:List.of("parent-a","parent-b")){
            var p=byIndex(t,get(t,c,f));
            if(p!=null&&p.alive){
                int n=Math.min(CHILD_DAILY_CASH-c.money,Math.max(0,p.money-20));
                p.money-=n;c.money+=n;
            }
        }
        if(c.money<CHILD_DAILY_CASH){
            int city=t.employerFunds.getOrDefault(MunicipalLife.CITY,0);
            int n=Math.min(CHILD_DAILY_CASH-c.money,Math.max(0,city-MunicipalLife.RESERVE));
            t.employerFunds.put(MunicipalLife.CITY,city-n);c.money+=n;
        }
    }
    static void estate(TownLife.Town t,TownLife.Citizen c){
        if(c.alive||get(t,c,"estate")>0)return;
        var heirs=t.people.values().stream().filter(x->x.alive&&(get(t,x,"parent-a")==c.generationIndex||get(t,x,"parent-b")==c.generationIndex)).toList();
        ITBusinessLife.liquidate(t,c);
        HomeMarketLife.estate(t,c);
        FamilyBudgetLife.releaseEstate(t,c);
        int amount=c.money;
        if(!heirs.isEmpty()){
            int share=amount/heirs.size(),remainder=amount%heirs.size();
            for(int i=0;i<heirs.size();i++){
                var heir=heirs.get(i);heir.money=Math.addExact(heir.money,share+(i<remainder?1:0));
            }
            set(t,INHERITED,Math.addExact(get(t,INHERITED),amount));
        }else t.employerFunds.merge(MunicipalLife.CITY,amount,Math::addExact);
        c.money=0;c.employed=false;set(t,c,"estate",1);
        var partner=byIndex(t,get(t,c,"partner"));
        if(partner!=null&&get(t,partner,"partner")==c.generationIndex){
            FamilyBudgetLife.releaseEstate(t,partner);
            set(t,partner,"partner",0);
        }
        set(t,DEATHS,Math.addExact(get(t,DEATHS),1));
    }
    static boolean automaticBirthAllowed(TownLife.Town t,TownLife.Citizen a,TownLife.Citizen b){
        if(a==null||b==null)return false;
        if(!RebirthLife.linkedAdult(t,a)&&!RebirthLife.linkedAdult(t,b))return true;
        return RebirthLife.randomBirth(t)&&RebirthLife.together(a,b)&&RebirthLife.willing(t,a,b);
    }
    // Illustrative game balance, not a clinical mortality prediction.
    static double dailyAgeRisk(TownLife.Citizen c){
        if(c.age<60)return 0.0;
        double frailty=1.0+2.0*(100-Math.max(0,Math.min(100,c.health)))/100.0;
        return Math.min(0.25,0.000055*Math.pow(2.0,(c.age-65)/8.0)*frailty);
    }
    static boolean ageRelatedDeath(TownLife.Citizen c,int day){
        double risk=dailyAgeRisk(c);
        if(risk==0.0)return false;
        // Stable per-resident, per-day draw: reloading a save cannot reroll it.
        long z=c.personalSeed^((long)c.generationIndex*0x9E3779B97F4A7C15L)^((long)day*0xD1B54A32D192ED03L);
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;
        z=(z^(z>>>27))*0x94D049BB133111EBL;
        z^=z>>>31;
        return (z>>>11)*0x1.0p-53<risk;
    }
    static void tick(TownLife.Town t,WorldState clock,List<TownLife.Event> events,List<TownLife.Observation> observations){
        int day=clock.day;
        if(clock.minute!=360||get(t,LAST)>=day)return;
        set(t,LAST,day);ensure(t);
        var residents=t.people.values().stream().filter(c->c.generationIndex>0).toList();
        for(var c:residents){
            if(c.alive){
                int born=get(t,c,"born");
                if((born>0&&day>born&&(day-born)%365==0)||(born==0&&day>1&&(day-1)%365==0)){
                    c.age++;
                    if(c.age==18){
                        EducationLife.graduate(t,c);
                        ArchiveLife.record(t,"adulthood:"+c.id,day,360,"Population",c.name+" reached adulthood.");
                        c.occupation="Job seeker";c.employed=false;c.unemploymentDays=0;
                        // Adulthood changes education and employment, not the family address.
                        // Independent housing is a separate voluntary decision.
                    }
                    if(c.age>=67&&!"Retired".equals(c.occupation)){
                        c.occupation="Retired";c.employed=false;
                    }
                }
                // Check mortality daily, not only on birthdays. No assigned death age.
                if(ageRelatedDeath(c,day)){
                    c.alive=false;c.activity="DECEASED";
                }
                if(c.alive&&child(c)){
                    var guardian=guardian(t,c);
                    if(guardian!=null&&(c.home!=guardian.home||!c.homeUnit.equals(guardian.homeUnit)))
                        RentalLife.moveHome(t,c,guardian.home,guardian.homeUnit);
                    support(t,c);
                }
                // Pension claims are settled together below so the first
                // resident in insertion order cannot consume the whole fund.
            }
            if(!c.alive&&get(t,c,"estate")==0)
                ArchiveLife.record(t,"death:"+c.id,day,360,"Population",c.name+" was recorded as deceased.");
            estate(t,c);
        }
        RelationshipBoundaryLife.tick(t,clock,residents);
        PensionLife.tick(t,clock);
        if((day-1)%30!=0)return;
        var newborns=new java.util.ArrayList<TownLife.Citizen>();
        if(residents.size()>4096){
            // Only established relationships can qualify for pairing; avoid scanning every possible pair.
            for(var relation:t.peerRelationships.values()){
                if(relation.trust<60||relation.affinity<65||relation.tension>25)continue;
                var a=t.people.get(relation.firstId);var b=t.people.get(relation.secondId);
                if(a!=null&&b!=null&&RelationshipBoundaryLife.canAutoPair(t,a,b))pair(t,a,b,day);
            }
        }
        for(int i=0;i<residents.size();i++){
            var a=residents.get(i);
            if(!parentAge(a))continue;
            for(int j=i+1;residents.size()<=4096&&j<residents.size()&&get(t,a,"partner")==0;j++){
                var candidate=residents.get(j);
                if(RelationshipBoundaryLife.canAutoPair(t,a,candidate))pair(t,a,candidate,day);
            }
            var b=byIndex(t,get(t,a,"partner"));
            if(b!=null&&a.generationIndex<b.generationIndex&&automaticBirthAllowed(t,a,b)){
                var newborn=birth(t,a,b,day);
                if(newborn!=null){
                    newborns.add(newborn);
                    TownLife.publish(t,clock,a.id,a.place,a.name+" welcomed a new family member.",events,observations);
                }
            }
        }
        RebirthLife.acceptNaturalBirths(t,clock,newborns);
    }
    record Report(int alive,int children,int workingAge,int retired,int births,int deaths,int pensions,int inherited,int capacity){}
    static Report report(TownLife.Town t){
        return new Report((int)living(t),(int)t.people.values().stream().filter(c->c.alive&&child(c)).count(),
            (int)t.people.values().stream().filter(c->c.alive&&c.generationIndex>0&&workingAge(c)).count(),
            (int)t.people.values().stream().filter(c->c.alive&&"Retired".equals(c.occupation)).count(),
            get(t,BIRTHS),get(t,DEATHS),get(t,PENSIONS),get(t,INHERITED),PopulationGenerator.MAX_GENERATED);
    }
}
