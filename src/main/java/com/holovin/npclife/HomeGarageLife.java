package com.holovin.npclife;

import static com.holovin.npclife.TownLife.Place.*;

/** Garage entitlement belongs to a purchased property; portable tools belong
 * to the current player life. A rented room is never a garage. */
final class HomeGarageLife {
    private HomeGarageLife(){}
    static final int GARAGE_PRICE=80, TOOLS_PRICE=18, JACK_PRICE=12;
    static String property(TownLife.Town t){
        var c=PlayerAutoPartsLife.linked(t);
        if(c==null)return !RebirthLife.active(t)&&t.player.ownsHouse?"visitor:"+t.player.incarnation:"";
        var l=HomeMarketLife.owned(t,c);
        return l!=null&&HomeMarketLife.unit(l).equals(c.homeUnit)?l.id():"";
    }
    static TownLife.Place district(TownLife.Town t){
        var c=PlayerAutoPartsLife.linked(t);
        return c==null?HousingLife.HOUSE_DISTRICT:c.home;
    }
    static boolean here(TownLife.Town t,WorldState s){
        if(!PlayerAutoPartsLife.adult(t)||property(t).isEmpty()
            ||IntercomLife.insideVisit(t,s.day,s.minute)||FireRecoveryLife.closed(t,district(t)))return false;
        var c=PlayerAutoPartsLife.linked(t);
        return c==null?t.player.place==district(t)&&t.player.travelRemaining==0:
            RebirthLife.awakePresent(c)&&c.place==c.home&&c.currentSpace().equals(c.homeUnit);
    }
    static String key(TownLife.Town t){return "home-garage:"+property(t)+":installed";}
    static boolean installed(TownLife.Town t){return !property(t).isEmpty()&&t.industryStocks.getOrDefault(key(t),0)>0;}
    static boolean canBuild(TownLife.Town t,WorldState s){
        return here(t,s)&&!installed(t)&&PlayerAutoPartsLife.cash(t)>=GARAGE_PRICE
            &&s.minute>=480&&s.minute<1080;
    }
    static void pay(TownLife.Town t,String account,int amount){
        var c=PlayerAutoPartsLife.linked(t);
        if(c==null)t.player.money-=amount;else{c.money-=amount;RebirthLife.synchronize(t);}
        t.employerFunds.merge(account,amount,Math::addExact);
    }
    static boolean build(TownLife.Town t,WorldState s){
        if(!canBuild(t,s))return false;
        pay(t,"city-maintenance",GARAGE_PRICE);
        t.industryStocks.put(key(t),1);return true;
    }
    static boolean tool(TownLife.Town t,String id){return PlayerAutoPartsLife.get(t,"tool:"+id)>0;}
    static int price(String id){return id.equals("tools")?TOOLS_PRICE:id.equals("jack")?JACK_PRICE:0;}
    static boolean canBuyTool(TownLife.Town t,WorldState s,String id){
        return price(id)>0&&!tool(t,id)&&PlayerAutoPartsLife.open(t,s)&&RestaurantFleetLife.mechanicPresent(t,s)
            &&t.technicalMaterials.getOrDefault("spare-parts",0)>0&&PlayerAutoPartsLife.cash(t)>=price(id);
    }
    static boolean buyTool(TownLife.Town t,WorldState s,String id){
        if(!canBuyTool(t,s,id))return false;
        pay(t,"technician",price(id));t.technicalMaterials.merge("spare-parts",-1,Math::addExact);
        PlayerAutoPartsLife.set(t,"tool:"+id,1);WorkshopBusinessLife.receipt(t,s,price(id));
        WorkshopBusinessLife.partUsed(t,s);return true;
    }
    static boolean needsJack(AutoPartsLife.Part p){return java.util.Set.of("engine","gearbox","brakes","suspension").contains(p.id());}
    static boolean ready(TownLife.Town t,WorldState s,AutoPartsLife.Part p){
        return here(t,s)&&installed(t)&&tool(t,"tools")&&(!needsJack(p)||tool(t,"jack"))
            &&t.player.carPlace==district(t)&&!TowServiceLife.pending(t,"car");
    }
}
