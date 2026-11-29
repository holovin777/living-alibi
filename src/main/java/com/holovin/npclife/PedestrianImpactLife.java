package com.holovin.npclife;

/** Persistent fictional traffic injury, separate from rendering and police guilt. */
final class PedestrianImpactLife {
    private PedestrianImpactLife(){}
    static int now(WorldState s){return (s.day-1)*1440+s.minute;}
    static String key(TownLife.Citizen c){return "pedestrian-impact:"+c.id;}
    static boolean fallen(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return t.industryStocks.getOrDefault(key(c),0)>now(s);
    }
    static int injury(double speed){
        return Math.max(1,Math.min(32,(int)Math.round(speed*.32)));
    }
    static boolean strike(TownLife.Town t,WorldState s,TownLife.Citizen c,double speed){
        if(c==null||!c.alive||fallen(t,s,c)||speed<5)return false;
        int loss=Math.min(c.health,injury(speed));
        c.health-=loss;
        t.industryStocks.put(key(c),now(s)+Math.max(2,Math.min(12,injury(speed)/3)));
        c.travelRemaining=0;c.destination=c.place;c.activity=c.health==0?"DECEASED":"OUTSIDE_HOME";
        if(c.health==0)c.alive=false;
        return true;
    }
    static String playerKey(TownLife.Town t,String field){
        var c=RebirthLife.child(t);
        return "pedestrian-player:"+(c==null?"visitor-"+t.player.incarnation:c.id)+":"+field;
    }
    static int serial(TownLife.Town t){return t.industryStocks.getOrDefault(playerKey(t,"serial"),0);}
    static boolean hitPlayer(TownLife.Town t,WorldState s,double speed){
        if(speed<5||JusticeLife.confined(t)||!t.player.alive||t.industryStocks.getOrDefault(playerKey(t,"until"),0)>now(s))return false;
        var c=RebirthLife.child(t);
        if(RebirthLife.active(t)){
            if(!RebirthLife.linkedAdult(t,c)||!c.alive)return false;
            c.health=Math.max(0,c.health-injury(speed));
            if(c.health==0){c.alive=false;c.activity="DECEASED";}
            else RebirthLife.synchronize(t);
        }else {
            t.player.health=Math.max(0,t.player.health-injury(speed));
            if(t.player.health==0)t.player.alive=false;
        }
        t.industryStocks.put(playerKey(t,"until"),now(s)+2);
        t.industryStocks.merge(playerKey(t,"serial"),1,Integer::sum);
        return true;
    }
}
