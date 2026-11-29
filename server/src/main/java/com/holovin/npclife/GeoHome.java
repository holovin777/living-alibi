package com.holovin.npclife;

import java.util.*;

/** Shared domestic staging for guests and the linked player's household.
 * Coordinates match GeoInterior._home(); Java remains the source of activities.
 */
final class GeoHome {
    record Slot(double x,double z,double heading,String pose) {}
    static String fixture(String action){
        if(action==null)return "";
        if(action.startsWith("local-grocery-cook-"))return "meal";
        if(action.startsWith("local-grocery-store-")||action.startsWith("local-grocery-pack-"))return "fridge";
        return switch(action){
            case "rebirth-child-toys" -> "toys";
            case "rebirth-home-tap" -> "tap";
            case "rebirth-home-meal","rebirth-home-microwave" -> "meal";
            case "rebirth-home-drink","local-grocery-unload" -> "fridge";
            case "rebirth-home-rest" -> "rest";
            case "rebirth-home-tv" -> "tv";
            case "rebirth-home-shower" -> "shower";
            case "rebirth-home-toilet" -> "toilet";
            case "rebirth-home-wash" -> "wash";
            case "rebirth-home-clean" -> "clean";
            case "rebirth-home-laundry","rebirth-home-buy-washer","rebirth-home-furnish-laundry" -> "laundry";
            case "rebirth-home-exit" -> "exit";
            default -> "";
        };
    }
    static boolean nearFixture(String action,double x,double z){
        return switch(fixture(action)){
            case "toys" -> Math.hypot(x+4.5,z-.6)<1.26;
            case "tap" -> Math.hypot(x-2.2,z+4.9)<1.26;
            case "meal" -> Math.hypot(x-4.4,z+4.9)<1.26;
            case "fridge" -> Math.hypot(x-6,z+4.6)<1.26;
            case "rest" -> Math.hypot(x+3.35,z+5.2)<1.26;
            case "tv" -> Math.hypot(x+4.5,z-3.4)<1.26;
            case "shower" -> Math.hypot(x-5.5,z-4.65)<1.26;
            case "toilet" -> Math.hypot(x-5.6,z-3.5)<1.26;
            case "laundry" -> Math.hypot(x-1.45,z-4.5)<1.26;
            case "wash" -> Math.hypot(x-2.2,z-5.15)<1.26;
            case "clean" -> Math.hypot(x+1.8,z-.8)<1.26;
            case "exit" -> Math.hypot(x,z-5.6)<=3;
            default -> true;
        };
    }
    static void requireFixture(String action,GeoProjection.Interior interior,double x,double z){
        if(fixture(action).isEmpty())return;
        if(interior==null||!"HOME".equals(interior.id())||!nearFixture(action,x-interior.x(),z-interior.z()))
            throw new IllegalArgumentException("Approach the correct object / Avvicinati all'oggetto giusto.");
    }
    private static final Slot[] KITCHEN={
        new Slot(2.2,-5.15,0,"SERVE"),new Slot(4.4,-5.15,0,"SERVE")};
    private static final Slot[] TABLE={
        new Slot(-4.35,4.5,-Math.PI/2,"DESK"),
        new Slot(-1.65,4.5,Math.PI/2,"DESK"),
        new Slot(-3.0,3.45,Math.PI,"DESK"),
        new Slot(-3.0,5.55,0,"DESK")};
    private static final Slot[] PLAY={
        new Slot(-5.0,1.3,Math.PI,"STAND"),new Slot(-3.2,1.3,0,"STAND")};
    private static final Slot[] CLEAN={
        new Slot(-5.0,-2.4,0,"SERVE"),new Slot(-3.2,-2.4,0,"SERVE")};
    private static final Slot[] REST={
        new Slot(-4.0,6.0,Math.PI,"STAND"),new Slot(-2.0,6.0,Math.PI,"STAND")};
    private static final Slot[] BED={new Slot(-5.3,-4.55,0,"SLEEP"),new Slot(-4.4,-4.55,0,"SLEEP")};
    private static final Slot[] HALL={
        new Slot(-0.7,-4.0,0,"STAND"),new Slot(0.7,-4.0,0,"STAND"),
        new Slot(-0.7,-2.0,0,"STAND"),new Slot(0.7,-2.0,0,"STAND"),
        new Slot(-0.7,0.0,0,"STAND"),new Slot(0.7,0.0,0,"STAND"),
        new Slot(-0.7,2.0,0,"STAND"),new Slot(0.7,2.0,0,"STAND")};
    private static Slot[] preferred(String activity){
        return switch(activity){
            case "SLEEPING" -> BED;
            case "COOKING","DRINKING" -> KITCHEN;
            case "FAMILY_DINNER","HOMEWORK","READING" -> TABLE;
            case "PLAYING" -> PLAY;
            case "CLEANING" -> CLEAN;
            case "RESTING","WATCHING_TV" -> REST;
            default -> HALL;
        };
    }
    static Slot allocate(String activity,Set<Slot> used){
        for(var slot:preferred(activity))if(used.add(slot))return slot;
        for(var slot:HALL)if(used.add(slot))return slot;
        throw new IllegalArgumentException("Household visual capacity exceeded");
    }
    static List<GeoProjection.Actor> actors(TownLife.Town t,WorldState s,GeoProjection.Point center,
            List<TownLife.Citizen> members,java.util.function.Predicate<TownLife.Citizen> talkable){
        var used=new HashSet<Slot>();
        var result=new ArrayList<GeoProjection.Actor>();
        for(var c:members.stream().limit(8).toList()){
            String activity=HomeRoutineLife.activity(t,c,s.day,s.minute);
            var slot=allocate(activity,used);
            result.add(new GeoProjection.Actor(c.id,center.x()+slot.x(),center.z()+slot.z(),activity,
                talkable.test(c),slot.pose(),slot.heading(),"",GameSession.outfitVisual(c),GameSession.appearanceStage(c)));
        }
        return List.copyOf(result);
    }
}
