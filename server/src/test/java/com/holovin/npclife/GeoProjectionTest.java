package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class GeoProjectionTest {
    @TempDir Path folder;
    @Test void restaurantDeliveryUsesDirectedRoadAndStopsBeforeUnloading()throws Exception{
        var graph=folder.resolve("delivery.tsv");
        var rows=new StringBuilder();
        for(int i=0;i<30;i++){
            rows.append("N\t").append(i).append("\t").append(i*100).append("\t0\n");
            if(i>0)rows.append("E\t").append(i-1).append("\t").append(i).append("\n");
        }
        Files.writeString(graph,rows);
        var original=new GeoProjection(graph);
        var a=original.point(TownLife.Place.FARM);
        var b=original.point(TownLife.Place.RESTAURANT);
        assertTrue(a.distance(b)>0);
        rows.append("M\ta\t").append(a.x()).append("\t").append(a.z()).append("\n");
        rows.append("M\tb\t").append(b.x()).append("\t").append(b.z()).append("\nD\ta\tb\nD\tb\ta\n");
        Files.writeString(graph,rows);
        var map=new GeoProjection(graph);
        var s=new WorldState();s.day=2;s.minute=690;
        var t=TownLife.create(s);
        var source=RestaurantSupplyLife.FARM_SOURCE;
        t.industryStocks.put(RestaurantSupplyLife.key(source,"due"),RestaurantSupplyLife.now(s)+RestaurantSupplyLife.TRANSIT);
        var truck=map.restaurantDeliveryVehicle(t,s,source);
        assertNotNull(truck);assertEquals("TRUCK",truck.kind());assertEquals(0,truck.distance(),.001);
        assertEquals("LOADING",RestaurantSupplyLife.trip(t,s,source).phase());
        s.minute+=15;
        var moving=map.restaurantDeliveryVehicle(t,s,source);
        assertEquals(truck.id(),moving.id());assertEquals(truck.trip(),moving.trip());
        assertEquals(a.distance(b)/2,moving.distance(),.001);
        s.minute+=10;
        var stopped=map.restaurantDeliveryVehicle(t,s,source);
        assertEquals(a.distance(b),stopped.distance(),.001);
        assertEquals("UNLOADING",RestaurantSupplyLife.trip(t,s,source).phase());
        s.minute+=5;
        assertNull(map.restaurantDeliveryVehicle(t,s,source));
        rows.setLength(rows.lastIndexOf("M\ta\t"));
        Files.writeString(graph,rows);
        s.minute-=15;
        assertNull(new GeoProjection(graph).restaurantDeliveryVehicle(t,s,source));
    }
    @Test void facadeCoordinatesAreUsedForServiceEntry()throws Exception{
        var graph=folder.resolve("facade.tsv");
        var rows=new StringBuilder("N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\n");
        for(int i=0;i<24;i++)rows.append("DOOR\tb").append(i).append("\t1\t0\t").append(i*3).append("\t1\t0\t-1\t").append(i*3).append("\t-0.6\n");
        Files.writeString(graph,rows);
        var map=new GeoProjection(graph);
        var p=TownLife.Place.PIZZERIA;var at=map.district(p);
        assertNotNull(at.facade());
        assertTrue(map.nearServiceEntrance(p,new GeoProjection.Point(at.x(),at.z())));
        assertFalse(map.nearServiceEntrance(p,new GeoProjection.Point(at.x()+5,at.z())));
        assertNotEquals(map.district(TownLife.Place.RESTAURANT).facade().buildingId(),at.facade().buildingId());
    }
    @Test void coreDistrictsDoNotFollowRuralMapBounds()throws Exception{
        var graph=folder.resolve("wide.tsv");
        var rows=new StringBuilder("N\tcenter\t0\t0\nN\tnorth\t-220\t-250\nN\tsouth\t-220\t250\nN\tfar\t-3700\t-2460\nE\tcenter\tnorth\nE\tcenter\tsouth\nE\tnorth\tfar\n");
        for(int i=0;i<12;i++){
            rows.append("B\tn").append(i).append("\tnorth\n");
            rows.append("B\ts").append(i).append("\tsouth\n");
            rows.append("B\tc").append(i).append("\tcenter\n");
        }
        Files.writeString(graph,rows);
        var map=new GeoProjection(graph);
        assertEquals(new GeoProjection.Point(0,0),map.point(TownLife.Place.CENTRO));
        assertTrue(map.point(TownLife.Place.NORTH_RESIDENCES).distance(new GeoProjection.Point(0,0))<600);
        assertTrue(map.point(TownLife.Place.SOUTH_RESIDENCES).distance(new GeoProjection.Point(0,0))<600);
    }
    @Test void intercomsUseLocalPublicApproachPoints()throws Exception{
        var graph=folder.resolve("entrances.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nN\t3\t100\t100\nE\t1\t2\nE\t2\t3\n");
        var map=new GeoProjection(graph);
        var a=map.entrance(1);var b=map.entrance(2);
        var first=new GeoProjection.Point(a.x(),a.z());
        var second=new GeoProjection.Point(b.x(),b.z());
        assertEquals(AddressLife.label(1),a.label());
        assertEquals(AddressLife.label(2),b.label());
        assertEquals(12,first.distance(second),0.001);
        assertTrue(map.nearEntrance(1,first));
        assertFalse(map.nearEntrance(2,first));
        assertTrue(map.nearEntrance(2,second));
        assertFalse(map.nearEntrance(1,second));
        assertFalse(map.nearEntrance(99,first));
        assertTrue(map.nearbyEntrances(first).contains(a));
        assertTrue(map.nearbyEntrances(new GeoProjection.Point(9999,9999)).isEmpty());
        var s=new WorldState();var t=TownLife.create(s);
        assertTrue(map.phone(t,s).contactEntrances().isEmpty());
    }
    @Test void cityDirectoryUsesSimulationCoordinatesAndCafeHours()throws Exception{
        var graph=folder.resolve("services.tsv");
        var rows=new StringBuilder();
        for(int i=0;i<30;i++){
            rows.append("N\t").append(i).append("\t").append(i*100).append("\t0\n");
            if(i>0)rows.append("E\t").append(i-1).append("\t").append(i).append("\n");
        }
        Files.writeString(graph,rows);
        var map=new GeoProjection(graph);
        var s=new WorldState();s.minute=600;var t=TownLife.create(s);
        var cafe=map.phone(t,s).services().stream().filter(v->v.location().id().equals("CAFE")).findFirst().orElseThrow();
        assertEquals(map.district(TownLife.Place.CAFE),cafe.location());
        assertTrue(cafe.enterable());assertTrue(cafe.accessible());
        assertEquals(GeoProjection.CITY_SERVICES.size(),map.phone(t,s).services().size());
        assertEquals(TownLife.Place.CAFE,map.nearestEntrance(map.point(TownLife.Place.CAFE),null));
        s.minute=1320;
        assertFalse(map.phone(t,s).services().stream().filter(v->v.location().id().equals("CAFE")).findFirst().orElseThrow().accessible());
    }
    @Test void availableOutdoorConversationKeepsAuthoritativePosition()throws Exception{
        var graph=folder.resolve("conversation.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\n");
        var map=new GeoProjection(graph);var s=new WorldState();var t=TownLife.create(s);
        var npc=t.get("elena");npc.place=TownLife.Place.CENTRO;npc.destination=npc.place;
        npc.travelRemaining=0;npc.activity="FREE_TIME";t.player.place=npc.place;
        var player=map.point(npc.place);
        var actor=map.view(t,s,player).residents().stream().filter(a->a.id().equals(npc.id)).findFirst().orElseThrow();
        assertTrue(actor.talkable());
        var anchor=new GeoProjection.Actor(npc.id,player.x()+2,player.z(),"FREE_TIME",true);
        var held=map.view(t,s,player,null,null,anchor).residents().stream().filter(a->a.id().equals(npc.id)).findFirst().orElseThrow();
        assertEquals(anchor.x(),held.x(),.001);assertEquals(anchor.z(),held.z(),.001);
        npc.activity="SLEEPING";
        assertTrue(map.view(t,s,player,null,null,anchor).residents().stream().noneMatch(a->a.id().equals(npc.id)));
    }
    @Test void terraceRoundRejectsBlockedOrDistantWalks()throws Exception{
        var graph=folder.resolve("terrace-round.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nFOOTPRINT\twall\t4\t-2\t6\t-2\t6\t2\t4\t2\n");
        var map=new GeoProjection(graph);
        var start=new GeoProjection.Point(0,0);
        assertFalse(map.terraceRouteClear(start,new GeoProjection.Point(10,0)));
        assertFalse(map.terraceRouteClear(start,new GeoProjection.Point(60,0)));
        assertTrue(map.terraceRouteClear(start,new GeoProjection.Point(0,10)));
    }
    @Test void terraceSeatsRemainDistinctInsideFurnitureFootprint()throws Exception{
        var graph=folder.resolve("terrace.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nCAFE_TABLE\ttable\t5\t5\nFOOTPRINT\ttable\t4.1\t4.1\t5.9\t4.1\t5.9\t5.9\t4.1\t5.9\n");
        var map=new GeoProjection(graph);
        var actors=new java.util.ArrayList<GeoProjection.Actor>();
        actors.add(new GeoProjection.Actor("a",4.36,5,"FREE_TIME",true,"TERRACE_SIT",-Math.PI/2,"","","ADULT"));
        actors.add(new GeoProjection.Actor("b",5.64,5,"FREE_TIME",true,"TERRACE_SIT",Math.PI/2,"","","ADULT"));
        actors.add(new GeoProjection.Actor("walking",5,5,"FREE_TIME",true));
        map.separatePedestrians(actors);
        assertEquals(4.36,actors.stream().filter(a->a.id().equals("a")).findFirst().orElseThrow().x(),.001);
        assertEquals(5.64,actors.stream().filter(a->a.id().equals("b")).findFirst().orElseThrow().x(),.001);
        var walker=actors.stream().filter(a->a.id().equals("walking")).findFirst().orElseThrow();
        assertTrue(Math.abs(walker.x()-5)>.9||Math.abs(walker.z()-5)>.9);
    }
    @Test void crowdedProjectionIsBoundedAndRetainsConversation(){
        var list=new java.util.ArrayList<GeoProjection.Actor>();
        for(int i=0;i<1000;i++)list.add(new GeoProjection.Actor("npc-"+i,i*.1,0,"FREE_TIME",true));
        var focus=list.get(999);
        GeoProjection.selectNearbyActors(list,new GeoProjection.Point(0,0),focus,java.util.Set.of("npc-100"));
        assertEquals(96,list.size());
        assertTrue(list.contains(focus));
        assertTrue(list.stream().anyMatch(a->a.id().equals("npc-0")));
        assertTrue(list.stream().anyMatch(a->a.id().equals("npc-100")));
    }
    @Test void sharesExistingWorld()throws Exception{
        var graph=folder.resolve("graph.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nN\t3\t100\t100\nE\t1\t2\nE\t2\t3\n");
        var map=new GeoProjection(graph);
        var db=folder.resolve("world.db");
        try(var game=new GameSession(db,12)){
            var old=game.snapshot();var geo=game.geoNearby(map,0,0);
            assertEquals(old.player().money(),geo.money());
            assertEquals(old.player().placeId(),geo.playerDistrict().id());
            assertEquals(14,geo.population());
            assertTrue(geo.actions().stream().anyMatch(a->a.id().equals("rest")));
            assertThrows(IllegalArgumentException.class,()->game.geoAction(map,"car:buy",9999,9999));
            assertThrows(IllegalArgumentException.class,()->game.geoAction(map,"unknown",0,0));
            game.geoTick(1);
            assertEquals(old.minute()+1,game.geoNearby(map,0,0).minute());
        }
        try(var game=new GameSession(db,12)){
            assertEquals(game.snapshot().minute(),game.geoNearby(map,0,0).minute());
        }
    }
}
