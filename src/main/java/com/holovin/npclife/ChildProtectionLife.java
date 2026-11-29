package com.holovin.npclife;

/** Local player's child protection: existing parents first, then a staffed residential placement. */
final class ChildProtectionLife {
    private ChildProtectionLife(){}
    private static String key(TownLife.Citizen c){return "child-protection:"+c.id+":carer";}
    static boolean isCarer(TownLife.Town t,TownLife.Citizen child,TownLife.Citizen adult){
        return child!=null&&adult!=null&&adult.generationIndex>0&&t.industryStocks.getOrDefault(key(child),0)==adult.generationIndex;
    }
    private static TownLife.Citizen parent(TownLife.Town t,TownLife.Citizen c,String field){
        var p=DemographyLife.byIndex(t,DemographyLife.get(t,c,field));
        return p!=null&&p.alive?p:null;
    }
    static boolean onDuty(TownLife.Town t,TownLife.Citizen adult){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedChild(t,c)||adult==null||!adult.alive)return false;
        if(isCarer(t,c,adult))return true;
        if(c.age>=6)return false;
        var a=parent(t,c,"parent-a");var b=parent(t,c,"parent-b");
        var chosen=a!=null&&a.homeUnit.equals(c.homeUnit)?a:b;
        return chosen==adult&&adult.homeUnit.equals(c.homeUnit);
    }
    static boolean ensure(TownLife.Town t,WorldState s){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedChild(t,c))return false;
        var a=parent(t,c,"parent-a");var b=parent(t,c,"parent-b");
        if(a!=null||b!=null)return false;
        var previous=DemographyLife.byIndex(t,t.industryStocks.getOrDefault(key(c),0));
        if(previous!=null&&previous.alive&&previous.homeUnit.equals(c.homeUnit))return false;
        if(DemographyLife.living(t)>=PopulationGenerator.MAX_GENERATED||t.people.values().stream().mapToInt(p->p.generationIndex).max().orElse(0)>=PopulationGenerator.MAX_HISTORICAL_ID)return false;
        var adult=PopulationGenerator.add(t,1).getFirst();
        adult.age=35;adult.occupation="Caregiver";adult.employed=false;adult.food=12;adult.water=12;adult.money=150;adult.health=100;
        String unit=TownLife.privateUnit(adult.id);
        RentalLife.moveHome(t,adult,TownLife.Place.NORTH_RESIDENCES,unit);
        adult.place=adult.home;adult.destination=adult.home;adult.travelRemaining=0;adult.activity="AT_HOME";
        RentalLife.moveHome(t,c,adult.home,unit);
        RebirthLife.childEnterHome(t);
        c.food=Math.max(c.food,3);c.water=Math.max(c.water,3);
        t.industryStocks.put(key(c),adult.generationIndex);
        ArchiveLife.record(t,"child-care:"+c.id+":"+adult.id,s.day,s.minute,"Population",c.name+" entered residential care with "+adult.name+".");
        return true;
    }
    static boolean canPlay(TownLife.Town t,TownLife.Citizen c){
        return RebirthLife.linkedChild(t,c)&&c.age>=6&&RebirthLife.awakePresent(c)&&HomeRoutineLife.atHome(c);
    }
    static boolean birthday(TownLife.Town t,WorldState s,TownLife.Citizen c){
        int born=c==null?0:DemographyLife.get(t,c,"born");
        return RebirthLife.linkedChild(t,c)&&born>0&&s.day>born&&(s.day-born)%365==0
            &&HomeRoutineLife.atHome(c)&&RebirthLife.awakePresent(c)&&t.industryStocks.getOrDefault("birthday:"+c.id,0)!=s.day;
    }
    static String activity(TownLife.Town t,WorldState s,boolean birthday){
        var c=RebirthLife.child(t);
        if(birthday){
            if(!birthday(t,s,c))throw new IllegalArgumentException("Birthday celebration unavailable.");
            t.industryStocks.put("birthday:"+c.id,s.day);
            ArchiveLife.record(t,"birthday:"+c.id+":"+s.day,s.day,s.minute,"Population",c.name+" celebrated a birthday.");
            return "Happy birthday / Buon compleanno!";
        }
        if(!canPlay(t,c))throw new IllegalArgumentException("Toys are unavailable.");
        c.fatigue=Math.min(100,c.fatigue+1);
        return "Played with toys / Hai giocato con i giocattoli.";
    }
}
