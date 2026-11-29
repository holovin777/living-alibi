package com.holovin.npclife;

/** Exact geographic pose of a legally owned compact car, scoped to a life. */
final class VehicleParkingLife {
    private VehicleParkingLife(){}
    record Pose(double x,double z,double heading){}
    static String key(TownLife.Town t,String field){return "vehicle-parking:"+t.player.incarnation+":"+field;}
    static void save(TownLife.Town t,double x,double z,double heading){
        if(t.player.carPlace==null||!Double.isFinite(x)||!Double.isFinite(z)||!Double.isFinite(heading))return;
        t.industryStocks.put(key(t,"district"),t.player.carPlace.ordinal()+1);
        t.industryStocks.put(key(t,"x"),(int)Math.round(x*1000)+1_000_000_000);
        t.industryStocks.put(key(t,"z"),(int)Math.round(z*1000)+1_000_000_000);
        t.industryStocks.put(key(t,"heading"),(int)Math.round(Math.atan2(Math.sin(heading),Math.cos(heading))*10000)+40000);
    }
    static Pose view(TownLife.Town t){
        if(t.player.carPlace==null||t.industryStocks.getOrDefault(key(t,"district"),0)!=t.player.carPlace.ordinal()+1)return null;
        return new Pose((t.industryStocks.getOrDefault(key(t,"x"),1_000_000_000)-1_000_000_000)/1000.0,
            (t.industryStocks.getOrDefault(key(t,"z"),1_000_000_000)-1_000_000_000)/1000.0,
            (t.industryStocks.getOrDefault(key(t,"heading"),40000)-40000)/10000.0);
    }
    static void clear(TownLife.Town t){for(String field:new String[]{"district","x","z","heading"})t.industryStocks.remove(key(t,field));}
}
