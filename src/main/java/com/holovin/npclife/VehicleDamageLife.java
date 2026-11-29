package com.holovin.npclife;

/** Saved component wear, independent of the aggregate roadworthiness score. */
final class VehicleDamageLife {
    private VehicleDamageLife(){}
    record View(int front,int rear,int left,int right,int tires,int glass){}
    static final View NONE=new View(0,0,0,0,0,0);
    static String own(TownLife.Town t){return "vehicle-parts:owned:"+t.player.incarnation+":";}
    static String stolen(TownLife.Town t){
        int owner=VehicleTheftLife.get(t,"owner");
        if(owner>0)return resident(owner);
        String kind=VehicleTheftLife.bus(t)?"bus":VehicleTheftLife.truck(t)?"truck":VehicleTheftLife.lightKind(t);
        return "vehicle-parts:reserve:"+(kind.isEmpty()?"car":kind)+":";
    }
    static String resident(int owner){return "vehicle-parts:resident:"+owner+":";}
    static int get(TownLife.Town t,String key,String part){return t.industryStocks.getOrDefault(key+part,0);}
    static View view(TownLife.Town t,String key){
        return new View(get(t,key,"front"),get(t,key,"rear"),get(t,key,"left"),get(t,key,"right"),get(t,key,"tires"),get(t,key,"glass"));
    }
    private static void add(TownLife.Town t,String key,String part,int amount){
        t.industryStocks.put(key+part,Math.min(100,get(t,key,part)+amount));
    }
    static void collision(TownLife.Town t,String key,int damage,boolean reverse,double steering){
        if(damage<=0)return;
        add(t,key,reverse?"rear":"front",damage*2);
        if(Math.abs(steering)>.55)add(t,key,steering<0?"left":"right",damage);
        if(damage>=12)add(t,key,"glass",damage*2);
        if(damage>=18){
            int mask=get(t,key,"tires");
            int wheel=reverse?(steering>0?3:2):(steering>0?1:0);
            t.industryStocks.put(key+"tires",mask|(1<<wheel));
        }
    }
    static void repair(TownLife.Town t,String key){
        for(String part:new String[]{"front","rear","left","right","tires","glass"})t.industryStocks.remove(key+part);
    }
    static double tireGrip(int mask){return Math.max(.4,1.0-.15*Integer.bitCount(mask&15));}
}
