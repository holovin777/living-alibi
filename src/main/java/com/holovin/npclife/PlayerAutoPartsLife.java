package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.WORKSHOP;

/** Player-owned component inventory and a timed, self-service installation.
 * No cash or component is consumed twice, including after a save/restart. */
final class PlayerAutoPartsLife {
    private PlayerAutoPartsLife(){}
    static String key(TownLife.Town t,String field){return "player:auto-parts:"+t.player.incarnation+":"+field;}
    static int get(TownLife.Town t,String field){return t.industryStocks.getOrDefault(key(t,field),0);}
    static void set(TownLife.Town t,String field,int value){t.industryStocks.put(key(t,field),value);}
    static int price(AutoPartsLife.Part p){return p.wholesale()+5;}
    static int minutes(AutoPartsLife.Part p){return p.minutes()+15;}
    static TownLife.Citizen linked(TownLife.Town t){var c=RebirthLife.child(t);return RebirthLife.linkedAdult(t,c)?c:null;}
    static int cash(TownLife.Town t){var c=linked(t);return c==null?t.player.money:c.money;}
    static boolean adult(TownLife.Town t){return t.player.alive&&(!RebirthLife.active(t)||linked(t)!=null)&&!JusticeLife.confined(t);}
    static boolean here(TownLife.Town t){
        var c=linked(t);
        return adult(t)&&(c==null?t.player.place==WORKSHOP&&t.player.travelRemaining==0:c.place==WORKSHOP&&c.travelRemaining==0);
    }
    static boolean open(TownLife.Town t,WorldState s){return here(t)&&s.minute>=480&&s.minute<1080&&!FireRecoveryLife.closed(t,WORKSHOP);}
    static int carried(TownLife.Town t,AutoPartsLife.Part p){return get(t,"inventory:"+p.id());}
    static boolean canBuy(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        return p!=AutoPartsLife.SERVICE&&StaffingLife.enabled(t)&&open(t,s)&&RestaurantFleetLife.mechanicPresent(t,s)
            &&AutoPartsLife.stock(t,"workshop",p)>0&&carried(t,p)<2&&cash(t)>=price(p);
    }
    static boolean buy(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        if(!canBuy(t,s,p))return false;
        int cost=price(p);var c=linked(t);
        if(c==null)t.player.money-=cost;else{c.money-=cost;RebirthLife.synchronize(t);}
        t.employerFunds.merge("technician",cost,Math::addExact);
        t.industryStocks.merge(AutoPartsLife.key("workshop",p),-1,Math::addExact);
        set(t,"inventory:"+p.id(),carried(t,p)+1);
        WorkshopBusinessLife.receipt(t,s,cost);
        return true;
    }
    static AutoPartsLife.Part pending(TownLife.Town t){
        int n=get(t,"pending");return n>0&&n<=AutoPartsLife.PARTS.size()?AutoPartsLife.PARTS.get(n-1):null;
    }
    static boolean ownCarHere(TownLife.Town t){return here(t)&&t.player.carPlace==WORKSHOP&&!TowServiceLife.pending(t,"car");}
    static boolean homeJob(TownLife.Town t){return get(t,"home-job")>0;}
    static boolean canStartHome(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        return p!=AutoPartsLife.SERVICE&&HomeGarageLife.ready(t,s,p)&&pending(t)==null&&carried(t,p)>0
            &&VehicleDamageLife.get(t,VehicleDamageLife.own(t),p.id())>0;
    }
    static boolean startHome(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        if(!canStartHome(t,s,p))return false;
        set(t,"pending",AutoPartsLife.PARTS.indexOf(p)+1);set(t,"due",RestaurantSupplyLife.now(s)+minutes(p));
        set(t,"home-job",1);set(t,"home-district",HomeGarageLife.district(t).ordinal()+1);
        t.industryStocks.put(key(t,"garage:"+HomeGarageLife.property(t)),1);
        return true;
    }
    static boolean canStart(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        return p!=AutoPartsLife.SERVICE&&open(t,s)&&ownCarHere(t)&&pending(t)==null&&carried(t,p)>0
            &&VehicleDamageLife.get(t,VehicleDamageLife.own(t),p.id())>0;
    }
    static boolean start(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        if(!canStart(t,s,p))return false;
        set(t,"pending",AutoPartsLife.PARTS.indexOf(p)+1);set(t,"due",RestaurantSupplyLife.now(s)+minutes(p));
        set(t,"home-job",0);return true;
    }
    static boolean canFinish(TownLife.Town t,WorldState s){
        var p=pending(t);
        return p!=null&&(homeJob(t)?HomeGarageLife.ready(t,s,p)&&get(t,"home-district")==HomeGarageLife.district(t).ordinal()+1
            &&get(t,"garage:"+HomeGarageLife.property(t))>0:open(t,s)&&ownCarHere(t))
            &&RestaurantSupplyLife.now(s)>=get(t,"due")&&carried(t,p)>0
            &&VehicleDamageLife.get(t,VehicleDamageLife.own(t),p.id())>0;
    }
    static boolean finish(TownLife.Town t,WorldState s){
        if(!canFinish(t,s))return false;
        var p=pending(t);set(t,"inventory:"+p.id(),carried(t,p)-1);
        t.industryStocks.remove(VehicleDamageLife.own(t)+p.id());
        t.player.carCondition=Math.min(100,t.player.carCondition+10);
        cancel(t);return true;
    }
    static void cancel(TownLife.Town t){set(t,"pending",0);set(t,"due",0);set(t,"home-job",0);set(t,"home-district",0);
        t.industryStocks.keySet().removeIf(k->k.startsWith(key(t,"garage:")));}
    static boolean canCancel(TownLife.Town t){return adult(t)&&here(t)&&pending(t)!=null;}
    static boolean canCancelHome(TownLife.Town t,WorldState s){return adult(t)&&HomeGarageLife.here(t,s)&&pending(t)!=null;}
}
