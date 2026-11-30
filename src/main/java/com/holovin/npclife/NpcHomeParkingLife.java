package com.holovin.npclife;

import java.util.*;

/** Finite residential reservations survive departures and restarts.
 * A reservation is a logical bay index; geographic projection may have fewer
 * safe mapped bays and must not invent an unsafe position. */
final class NpcHomeParkingLife {
    private NpcHomeParkingLife(){}
    static final int CAPACITY=8;
    static boolean resident(TownLife.Town t,TownLife.Citizen c){
        return NpcTransportLife.owns(t,c)&&!RebirthLife.linkedAdult(t,c)
            &&(c.home==TownLife.Place.NORTH_RESIDENCES||c.home==TownLife.Place.SOUTH_RESIDENCES);
    }
    static int slot(TownLife.Town t,TownLife.Citizen c){
        if(!resident(t,c)||NpcTransportLife.get(t,c,"home-parking-district")!=c.home.ordinal()+1)return -1;
        int n=NpcTransportLife.get(t,c,"home-parking-slot");
        return n>=1&&n<=CAPACITY?n-1:-1;
    }
    static boolean atHomeParking(TownLife.Town t,TownLife.Citizen c){
        return resident(t,c)&&NpcTransportLife.parked(t,c)==c.home
            &&NpcTransportLife.mode(t,c)!=NpcTransportLife.CAR&&!VehicleTheftLife.missing(t,c)
            &&NpcTransportLife.parkingPose(t,c)==null;
    }
    static String garageKey(HomeMarketLife.Listing l){return "home-garage:"+l.id()+":installed";}
    static HomeMarketLife.Listing garage(TownLife.Town t,TownLife.Citizen c){
        if(!resident(t,c))return null;
        return HomeMarketLife.portfolio(t,c).stream().filter(l->HomeMarketLife.unit(l).equals(c.homeUnit)
            &&t.industryStocks.getOrDefault(garageKey(l),0)>0).findFirst().orElse(null);
    }
    static boolean equip(TownLife.Town t,TownLife.Citizen c){
        if(!resident(t,c)||c.place!=c.home||c.travelRemaining!=0||c.money<HomeGarageLife.GARAGE_PRICE+HomeMarketLife.RESERVE)return false;
        var l=HomeMarketLife.portfolio(t,c).stream().filter(x->HomeMarketLife.unit(x).equals(c.homeUnit)).findFirst().orElse(null);
        if(l==null||t.industryStocks.getOrDefault(garageKey(l),0)>0)return false;
        c.money-=HomeGarageLife.GARAGE_PRICE;t.employerFunds.merge("city-maintenance",HomeGarageLife.GARAGE_PRICE,Math::addExact);
        t.industryStocks.put(garageKey(l),1);return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||!NpcTransportLife.enabled(t)||s.minute!=360
            ||t.industryStocks.getOrDefault("npc-home-parking:day",0)>=s.day)return;
        t.industryStocks.put("npc-home-parking:day",s.day);
        var used=new EnumMap<TownLife.Place,BitSet>(TownLife.Place.class);
        var owners=t.people.values().stream().filter(c->resident(t,c)).sorted(Comparator.comparingInt(c->c.generationIndex)).toList();
        for(var c:owners){
            equip(t,c);
            int n=slot(t,c);
            var reserved=used.computeIfAbsent(c.home,k->new BitSet(CAPACITY));
            if(n>=0&&!reserved.get(n))reserved.set(n);
            else {NpcTransportLife.set(t,c,"home-parking-slot",0);NpcTransportLife.set(t,c,"home-parking-district",0);}
        }
        for(var c:owners){
            if(slot(t,c)>=0||garage(t,c)!=null||ResidentialParkingLife.slot(t,c.home,c.generationIndex)>=0)continue;
            var reserved=used.get(c.home);
            int n=reserved.nextClearBit(0);if(n>=CAPACITY)continue;
            reserved.set(n);NpcTransportLife.set(t,c,"home-parking-slot",n+1);
            NpcTransportLife.set(t,c,"home-parking-district",c.home.ordinal()+1);
        }
    }
}
