package com.holovin.npclife;

/** Account-scoped memories of actual autonomous visits; no invented player ratings. */
final class CafeReputationLife {
    private CafeReputationLife(){}
    private static final String PREFIX="cafe:reputation:"+CafeLife.ACCOUNT+":";
    static String personal(TownLife.Citizen c,String field){return PREFIX+"guest:"+c.id+":"+field;}
    static int rating(TownLife.Town t){return t.industryStocks.getOrDefault(PREFIX+"score",60);}
    static int affinity(TownLife.Town t,TownLife.Citizen c){return t.industryStocks.getOrDefault(personal(c,"score"),60);}
    static int visits(TownLife.Town t,TownLife.Citizen c){return t.industryStocks.getOrDefault(personal(c,"visits"),0);}
    private static int clamp(int n){return Math.max(0,Math.min(100,n));}
    static void feedback(TownLife.Town t,TownLife.Citizen c,int day,int score,boolean purchase){
        if(!StaffingLife.enabled(t)||!c.alive||RebirthLife.linkedAdult(t,c))return;
        // At most one failed and one successful service observation per guest/day.
        String marker=personal(c,purchase?"last-success":"last-failure");
        if(t.industryStocks.getOrDefault(marker,0)>=day)return;
        t.industryStocks.put(marker,day);
        int sample=clamp(score);
        t.industryStocks.put(personal(c,"score"),(affinity(t,c)*3+sample+2)/4);
        int prior=t.industryStocks.getOrDefault(PREFIX+"reviews",0);
        int weight=Math.min(19,prior);
        t.industryStocks.put(PREFIX+"score",(rating(t)*weight+sample+(weight+1)/2)/(weight+1));
        t.industryStocks.put(PREFIX+"reviews",Math.addExact(prior,1));
        if(purchase)t.industryStocks.merge(personal(c,"visits"),1,Math::addExact);
    }
    static void success(TownLife.Town t,TownLife.Citizen c,int day,String item,int price,boolean crowded){
        int margin=price-CafePricingLife.cost(item);
        feedback(t,c,day,clamp(88-(Math.max(0,margin-1)*(c.carefulness>=60?18:10))-(crowded?12:0)),true);
    }
    // Only discretionary cafe outings may be redirected. No work, family or
    // explicit meeting is overridden by this helper.
    static TownLife.Place leisure(TownLife.Town t,TownLife.Citizen c,WorldState s,TownLife.Place desired){
        if(desired!=TownLife.Place.CAFE||!StaffingLife.enabled(t)||RebirthLife.linkedAdult(t,c))return desired;
        if(BusinessSolvencyLife.suspended(t,CafeLife.ACCOUNT)||s.minute<CafeLife.OPEN||s.minute>=CafeLife.CLOSE)
            return TownLife.Place.CENTRO;
        if(t.industryStocks.getOrDefault(PREFIX+"reviews",0)==0)return desired;
        int preference=(affinity(t,c)*2+rating(t))/3;
        int chance=Math.max(15,Math.min(95,preference+15));
        int roll=Math.floorMod(c.personalSeed+s.day*313L,100);
        return roll<chance?desired:TownLife.Place.CENTRO;
    }
}
