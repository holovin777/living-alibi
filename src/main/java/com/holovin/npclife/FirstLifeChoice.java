package com.holovin.npclife;

/** First-life preference and permanent account reservation, independent of online presence.
 * Account identifiers must come from a future authenticated server, never a client action.
 */
final class FirstLifeChoice {
    private FirstLifeChoice(){}
    private static final String PREFERENCE="identity:first-sex", POLICY="identity:choose-birth-sex";
    private static String preferenceKey(TownLife.Town t){return t.player.incarnation==1?PREFERENCE:"identity:birth-sex:"+t.player.incarnation;}
    static boolean require(TownLife.Town t){
        return t.industryStocks.put(POLICY,1)==null;
    }
    static boolean pending(TownLife.Town t){
        return RebirthLife.phase(t)==RebirthLife.CHOICE&&!RebirthLife.returnPending(t)
            &&(t.industryStocks.getOrDefault(POLICY,0)==1||t.industryStocks.getOrDefault(PREFERENCE,0)==3)
            &&preferredSex(t)==0;
    }
    static void choose(TownLife.Town t,int sex){
        if(!pending(t)||(sex!=ResidentSexLife.MALE&&sex!=ResidentSexLife.FEMALE))
            throw new IllegalArgumentException("New character selection is unavailable.");
        t.industryStocks.put(preferenceKey(t),sex);
    }
    static int birthSex(TownLife.Citizen c){return Math.floorMod(c.generationIndex,2)==1?1:2;}
    static int preferredSex(TownLife.Town t){
        int sex=t.industryStocks.getOrDefault(preferenceKey(t),0);
        return sex==ResidentSexLife.MALE||sex==ResidentSexLife.FEMALE?sex:0;
    }
    static boolean matches(TownLife.Town t,TownLife.Citizen c){
        int sex=preferredSex(t);
        return sex==0||sex==ResidentSexLife.sex(t,c);
    }
    private static String ownerKey(TownLife.Citizen c){return "identity:account-owner:"+c.id;}
    static boolean accountOwned(TownLife.Town t,TownLife.Citizen c){return t.industryStocks.getOrDefault(ownerKey(c),0)>0;}
    static void reserveForAccount(TownLife.Town t,TownLife.Citizen c,int accountId){
        if(c==null||!c.alive||c.generationIndex<=0||accountId<=0||DemographyLife.get(t,c,"played-incarnation")>0)
            throw new IllegalArgumentException("Resident is unavailable.");
        int previous=t.industryStocks.getOrDefault(ownerKey(c),0);
        if(previous!=0&&previous!=accountId)throw new IllegalArgumentException("Resident belongs to another account.");
        t.industryStocks.put(ownerKey(c),accountId);
    }
}
