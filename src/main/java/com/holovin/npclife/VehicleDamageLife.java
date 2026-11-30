package com.holovin.npclife;

/** Saved component wear, independent of the aggregate roadworthiness score. */
final class VehicleDamageLife {
    private VehicleDamageLife(){}
    record View(int front,int rear,int left,int right,int tires,int glass,int engine,int gearbox,int brakes,int suspension,int battery,int electronics){
        View(int front,int rear,int left,int right,int tires,int glass){this(front,rear,left,right,tires,glass,0,0,0,0,0,0);}
        double power(){return factor(engine,.55)*factor(gearbox,.35);}
        double braking(){return factor(brakes,.65);}
        double grip(){return factor(suspension,.45);}
        double speed(){return factor(engine,.35)*factor(electronics,.25);}
        private static double factor(int wear,double loss){return 1-loss*Math.max(0,Math.min(100,wear))/100.0;}
    }
    static final String[] MECHANICAL={"engine","gearbox","brakes","suspension","battery","electronics"};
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
        return new View(get(t,key,"front"),get(t,key,"rear"),get(t,key,"left"),get(t,key,"right"),get(t,key,"tires"),get(t,key,"glass"),get(t,key,"engine"),get(t,key,"gearbox"),get(t,key,"brakes"),get(t,key,"suspension"),get(t,key,"battery"),get(t,key,"electronics"));
    }
    private static void add(TownLife.Town t,String key,String part,int amount){
        t.industryStocks.put(key+part,Math.min(100,get(t,key,part)+amount));
    }
    // Wear is measured in damage percentage points, zero is healthy.
    // Charge once per consumed fuel unit rather than once per frame.
    static void travel(TownLife.Town t,String key,int units){
        if(units<=0)return;
        add(t,key,"engine",units*2);add(t,key,"gearbox",units);
        add(t,key,"brakes",units*2);add(t,key,"suspension",units);
        add(t,key,"battery",units);add(t,key,"electronics",units);
    }
    static void serviceMechanical(TownLife.Town t,String key,int restore){
        if(restore<=0)return;
        for(String part:MECHANICAL){
            int remaining=Math.max(0,get(t,key,part)-restore);
            if(remaining==0)t.industryStocks.remove(key+part);
            else t.industryStocks.put(key+part,remaining);
        }
    }
    static void collision(TownLife.Town t,String key,int damage,boolean reverse,double steering){
        if(damage<=0)return;
        add(t,key,reverse?"rear":"front",damage*2);
        add(t,key,"suspension",damage);
        if(!reverse){add(t,key,"engine",damage);add(t,key,"electronics",damage/2);}
        else add(t,key,"gearbox",damage/2);
        if(Math.abs(steering)>.55)add(t,key,"brakes",damage/2);
        if(damage>=18)add(t,key,"battery",damage/2);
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
        serviceMechanical(t,key,100);
    }
    static double tireGrip(int mask){return Math.max(.4,1.0-.15*Integer.bitCount(mask&15));}
}
