package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.*;

/** Prepaid residential parking reservations. Expiry never confiscates a stored
 * player vehicle. Positive holders are NPC indices, negative are player lives. */
final class ResidentialParkingLife {
    private ResidentialParkingLife(){}
    static final int CAPACITY=6, RENT=14, DAYS=7;
    static final List<TownLife.Place> DISTRICTS=List.of(NORTH_RESIDENCES,SOUTH_RESIDENCES);
    static String key(TownLife.Place p,int slot,String field){return "residential-parking:"+p.name()+":"+slot+":"+field;}
    static int get(TownLife.Town t,TownLife.Place p,int slot,String field){return t.industryStocks.getOrDefault(key(p,slot,field),0);}
    static void set(TownLife.Town t,TownLife.Place p,int slot,String field,int value){t.industryStocks.put(key(p,slot,field),value);}
    static int slot(TownLife.Town t,TownLife.Place p,int holder){
        if(holder==0||!DISTRICTS.contains(p))return -1;
        for(int i=0;i<CAPACITY;i++)if(get(t,p,i,"holder")==holder)return i;
        return -1;
    }
    static int free(TownLife.Town t,TownLife.Place p){
        if(!DISTRICTS.contains(p))return -1;
        for(int i=0;i<CAPACITY;i++)if(get(t,p,i,"holder")==0)return i;
        return -1;
    }
    static int player(TownLife.Town t){return -t.player.incarnation;}
    static boolean active(TownLife.Town t,TownLife.Place p,int holder,int day){
        int i=slot(t,p,holder);return i>=0&&get(t,p,i,"until")>day;
    }
    static boolean canRent(TownLife.Town t,TownLife.Place p,int holder,int day){
        if(!DISTRICTS.contains(p)||holder==0)return false;
        int i=slot(t,p,holder);
        return i<0?free(t,p)>=0:get(t,p,i,"until")<=day+1;
    }
    static void reserve(TownLife.Town t,TownLife.Place p,int holder,int day){
        if(!canRent(t,p,holder,day))throw new IllegalArgumentException("Parking reservation unavailable.");
        int i=slot(t,p,holder);if(i<0)i=free(t,p);
        set(t,p,i,"holder",holder);set(t,p,i,"until",Math.max(day,get(t,p,i,"until"))+DAYS);
    }
    static void release(TownLife.Town t,TownLife.Place p,int i){set(t,p,i,"holder",0);set(t,p,i,"until",0);set(t,p,i,"stored",0);}
    static boolean stored(TownLife.Town t){
        var p=t.player.carPlace;if(p==null)return false;
        int i=slot(t,p,player(t));return i>=0&&get(t,p,i,"stored")==1; // 1: legacy abstract; 2: physically parked
    }
    static boolean npcStored(TownLife.Town t,TownLife.Citizen c){
        return NpcHomeParkingLife.atHomeParking(t,c)&&slot(t,c.home,c.generationIndex)>=0;
    }
    static boolean rentPlayer(TownLife.Town t,TownLife.Place p,WorldState s){
        if(!PlayerAutoPartsLife.adult(t)||PlayerAutoPartsLife.cash(t)<RENT||!canRent(t,p,player(t),s.day))return false;
        HomeGarageLife.pay(t,"city-maintenance",RENT);reserve(t,p,player(t),s.day);return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||s.minute!=370||t.industryStocks.getOrDefault("residential-parking:day",0)>=s.day)return;
        t.industryStocks.put("residential-parking:day",s.day);
        for(var p:DISTRICTS)for(int i=0;i<CAPACITY;i++){
            int h=get(t,p,i,"holder");if(h==0)continue;
            if(h<0){
                if(h!=player(t)||(!(t.player.carPlace==p&&get(t,p,i,"stored")>0)&&get(t,p,i,"until")<=s.day))release(t,p,i);
                continue;
            }
            var c=DemographyLife.byIndex(t,h);
            if(c==null||!NpcHomeParkingLife.resident(t,c)||c.home!=p||NpcHomeParkingLife.garage(t,c)!=null
                ||NpcHomeParkingLife.slot(t,c)>=0||get(t,p,i,"until")<=s.day&&c.money<RENT+50){release(t,p,i);continue;}
            if(get(t,p,i,"until")<=s.day){c.money-=RENT;t.employerFunds.merge("city-maintenance",RENT,Math::addExact);reserve(t,p,h,s.day);}
        }
        for(var c:t.people.values().stream().filter(c->NpcHomeParkingLife.resident(t,c)).sorted(Comparator.comparingInt(c->c.generationIndex)).toList()){
            if(NpcHomeParkingLife.slot(t,c)>=0||NpcHomeParkingLife.garage(t,c)!=null||c.money<RENT+50||slot(t,c.home,c.generationIndex)>=0||free(t,c.home)<0)continue;
            c.money-=RENT;t.employerFunds.merge("city-maintenance",RENT,Math::addExact);reserve(t,c.home,c.generationIndex,s.day);
        }
    }
}
