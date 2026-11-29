package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;
class GeoDriveTest {
    @org.junit.jupiter.api.Test void lightParkingKeepsExactSignedCoordinates(){
        var t=TownLife.create(new WorldState());
        LightMotorLife.savePose(t,"scooter",TownLife.Place.PARK,-31.5,80.25,-1.2);
        assertEquals(-31.5,LightMotorLife.pose(t,"scooter").x(),.001);
        assertEquals(80.25,LightMotorLife.pose(t,"scooter").z(),.001);
        assertEquals(-1.2,LightMotorLife.pose(t,"scooter").heading(),.001);
        LightMotorLife.park(t,"scooter",TownLife.Place.WORKSHOP);
        assertNull(LightMotorLife.pose(t,"scooter"));
        VehicleTheftLife.parkReserveLight(t,"scooter",TownLife.Place.PARK,42,-15,.5);
        assertEquals(TownLife.Place.PARK,VehicleTheftLife.reserveLightDistrict(t,"scooter"));
        assertEquals(-15,VehicleTheftLife.reserveLightPose(t,"scooter").z(),.001);
    }
    @Test void fuelIsDistanceBasedAndParkingRemainderIsPreserved(){
        assertEquals(0,GeoDrive.fuelUsed(0,100,""));
        assertEquals(1,GeoDrive.fuelUsed(1199,1201,""));
        assertEquals(0,GeoDrive.fuelUsed(0,1200,"scooter"));
        assertEquals(1,GeoDrive.fuelUsed(1999,2001,"scooter"));
        assertEquals(500,GeoDrive.fuelRemainder(1200.5,""));
        var t=TownLife.create(new WorldState());
        var owner=PopulationGenerator.add(t,3).getLast();
        NpcTransportLife.parkExact(t,owner,TownLife.Place.PARK,-22,91,.4);
        assertEquals(-22,NpcTransportLife.parkingPose(t,owner).x(),.001);
        assertEquals(91,NpcTransportLife.parkingPose(t,owner).z(),.001);
    }
    @Test void lateInputDoesNotAccumulateSteeringTime(){
        assertTrue(GeoDrive.staleControl(0,800_000_000L));
        assertFalse(GeoDrive.staleControl(0,100_000_000L));
        assertEquals(.20,GeoDrive.controlDuration(.85),.00001);
        assertEquals(.10,GeoDrive.controlDuration(.10),.00001);
    }
    @TempDir Path dir;
    @Test void heavyVehiclesReverseMoreSlowlyAndTurnLessSharply(){
        var space=new GeoFreeSpace();
        var car=new GeoDrive(false,"unused");var bus=new GeoDrive(false,true,"unused");
        car.enableFree(new GeoProjection.Point(0,0),0);bus.enableFree(new GeoProjection.Point(0,0),0);
        for(int i=0;i<70;i++){car.arcadeStep(space,"reverse",0,.1,20);bus.arcadeStep(space,"reverse",0,.1,15);}
        assertEquals(-4.5,car.speed,.01);assertEquals(-2.5,bus.speed,.01);
        car.speed=bus.speed=5;
        car.enableFree(new GeoProjection.Point(0,0),0);bus.enableFree(new GeoProjection.Point(0,0),0);
        for(int i=0;i<10;i++){car.arcadeStep(space,"coast",1,.1,20);bus.arcadeStep(space,"coast",1,.1,15);}
        assertTrue(Math.abs(car.freeHeading)>Math.abs(bus.freeHeading));
    }
    @Test void geographicConversationAllowsTwoMeterInterpolationTolerance(){
        var actor=new GeoProjection.Actor("npc",3,4,"FREE_TIME",true);
        assertTrue(GameSession.geoConversationInRange(actor,0,0));
        assertTrue(GameSession.geoConversationInRange(actor,3,11));
        assertFalse(GameSession.geoConversationInRange(actor,3,13));
        assertFalse(GameSession.geoConversationInRange(actor,20,0));
        assertFalse(GameSession.geoConversationInRange(new GeoProjection.Actor("npc",3,4,"SLEEPING",false),0,0));
    }
    @Test void arcadeAcceleratesBrakesReversesAndHasGrip(){
        var space=new GeoFreeSpace();
        var car=new GeoDrive(false,"unused");car.enableFree(new GeoProjection.Point(0,0),0);
        for(int i=0;i<20;i++)car.arcadeStep(space,"step",0,.1,20);
        assertTrue(car.speed>7);assertTrue(car.freePosition.z()<-7);
        var coasting=car.copy();coasting.arcadeStep(space,"coast",0,.2,20);
        assertTrue(coasting.speed<car.speed);assertTrue(coasting.speed>car.speed-1);
        var corner=car.copy();var drift=car.copy();
        for(int i=0;i<5;i++){
            corner.arcadeStep(space,"step",1,.1,20);
            drift.arcadeStep(space,"handbrake",1,.1,20);
        }
        assertTrue(corner.freeHeading<0);assertTrue(Math.abs(drift.lateralSpeed)>.1);
        assertEquals(0,corner.lateralSpeed,.001);
        for(int i=0;i<20;i++)car.arcadeStep(space,"brake",0,.1,20);
        assertEquals(0,car.speed,.001);
        for(int i=0;i<5;i++)car.arcadeStep(space,"reverse",1,.1,20);
        assertTrue(car.speed<0);assertTrue(car.freeHeading>0);
        var before=car.freePosition;
        car.arcadeStep(space,"step",0,5,20);
        assertEquals(before,car.freePosition);assertEquals(0,car.speed,.001);
    }
    @Test void wornVehicleAcceleratesAndBrakesLessEffectively(){
        var space=new GeoFreeSpace();
        var healthy=new GeoDrive(false,"unused");
        healthy.enableFree(new GeoProjection.Point(0,0),0);
        var worn=healthy.copy();worn.condition=15;
        for(int i=0;i<10;i++){
            healthy.arcadeStep(space,"step",0,.1,20);
            worn.arcadeStep(space,"step",0,.1,20);
        }
        assertTrue(worn.speed<healthy.speed);
        assertEquals(15,worn.copy().condition);
        assertTrue(GeoDrive.speedFactor(15)<1);
        healthy.speed=8;worn.speed=8;
        healthy.arcadeStep(space,"brake",0,.2,20);
        worn.arcadeStep(space,"brake",0,.2,20);
        assertTrue(worn.speed>healthy.speed);
    }
    @Test void arcadeVehicleStopsAtOtherVehicleAndCanBackAway(){
        var space=new GeoFreeSpace();var d=new GeoDrive(false,"unused");
        d.enableFree(new GeoProjection.Point(0,0),0);
        var obstacle=new GeoDrive.Obstacle(new GeoProjection.Point(0,-8),0,2,.92);
        for(int i=0;i<30&&!d.vehicleImpact;i++)d.arcadeStep(space,"step",0,.1,20,java.util.List.of(obstacle));
        assertTrue(d.vehicleImpact);assertEquals(0,d.speed,.001);
        assertFalse(GeoDrive.overlaps(d.freePosition,d.freeHeading,d.halfLength(),d.halfWidth(),obstacle));
        double z=d.freePosition.z();
        d.arcadeStep(space,"reverse",0,.3,20,java.util.List.of(obstacle));
        assertTrue(d.freePosition.z()>z);assertFalse(d.vehicleImpact);
    }
    @Test void freeDrivingTurnsOffRoadAndCannotCrossBuilding(){
        var space=new GeoFreeSpace();
        space.read(new String[]{"FOOTPRINT","wall","-10","-12","10","-12","10","-9","-10","-9"});
        var d=new GeoDrive(false,"unused");
        d.enableFree(new GeoProjection.Point(0,0),0);
        assertTrue(d.moveFree(space,0,20,false)<8);
        assertTrue(d.buildingImpact);
        assertTrue(space.vehicleClear(d.freePosition,d.freeHeading,d.halfLength(),d.halfWidth()));
        assertTrue(d.moveFree(space,0,4,true)>3.9);
        d.enableFree(new GeoProjection.Point(0,0),0);
        d.updateSteering(1,.35);
        assertEquals(5,d.moveFree(space,1,5,false),0.001);
        assertTrue(d.freePosition.x()>1);assertTrue(d.freeHeading<0);
        assertEquals(d.freePosition,d.copy().freePosition);
    }
    @Test void freeSteeringCentersAndTurnsOppositeWhenReversing(){
        var space=new GeoFreeSpace();
        var d=new GeoDrive(false,"unused");
        d.enableFree(new GeoProjection.Point(0,0),0);
        d.updateSteering(1,.1);assertEquals(.45,d.steering,.001);
        d.updateSteering(1,.2);assertEquals(1,d.steering,.001);
        assertEquals(1,d.copy().steering,.001);
        d.moveFree(space,1,3,true);
        assertTrue(d.freeHeading>0);
        d.updateSteering(0,.2);assertEquals(0,d.steering,.001);
        double yaw=d.freeHeading;
        d.moveFree(space,0,3,false);
        assertEquals(yaw,d.freeHeading,.001);
        assertEquals(0,d.controlBudget("step",5),.001);
    }
    @Test void rectangularFootprintFitsNarrowStreetWithoutClipping(){
        var space=new GeoFreeSpace();
        space.read(new String[]{"FOOTPRINT","left","-4","-10","-1.15","-10","-1.15","10","-4","10"});
        space.read(new String[]{"FOOTPRINT","right","1.15","-10","4","-10","4","10","1.15","10"});
        assertTrue(space.vehicleClear(new GeoProjection.Point(0,0),0,2,.92));
        assertFalse(space.vehicleClear(new GeoProjection.Point(.35,0),0,2,.92));
        assertFalse(space.vehicleClear(new GeoProjection.Point(0,0),Math.PI/2,2,.92));
    }
    @Test void turnRequestSurvivesIntermediateRoadNodes()throws Exception{
        var graph=dir.resolve("turn.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t10\t0\nN\t3\t20\t0\nN\t4\t30\t0\nN\t5\t20\t-10\nE\t1\t2\nE\t2\t3\nE\t3\t4\nE\t3\t5\nM\t1\t0\t0\nM\t2\t10\t0\nM\t3\t20\t0\nM\t4\t30\t0\nM\t5\t20\t-10\nD\t1\t2\nD\t2\t3\nD\t3\t4\nD\t3\t5\n");
        var map=new GeoProjection(graph);var drive=new GeoDrive(false,"1");
        drive.advance(map,-1,5);assertEquals(-1,drive.pendingTurn);
        drive=drive.copy();drive.advance(map,0,18);
        assertEquals("5",drive.to);assertEquals(0,drive.pendingTurn);
    }
    @Test void custodyHasInteriorAndWaitAction()throws Exception{
        var graph=dir.resolve("custody.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\n");
        var map=new GeoProjection(graph);var clock=new WorldState();var town=TownLife.create(clock);
        JusticeLife.reportTheft(town,clock,true,new ArrayList<>(),new ArrayList<>());
        var view=map.view(town,clock,new GeoProjection.Point(0,0));
        assertTrue(view.confined());assertEquals("CUSTODY",view.interior().id());
        assertTrue(view.actions().stream().anyMatch(a->a.id().equals("custody-wait")));
        assertTrue(view.actions().stream().anyMatch(a->a.id().equals("custody-meal")));
    }
    @Test void accelerationCoastBrakeAndPauseAreBounded(){
        var drive=new GeoDrive(false,"1");
        assertEquals(0.6,drive.controlBudget("step",Math.sqrt(0.4)),.001);
        assertTrue(drive.speed>0);
        for(int i=0;i<20;i++)drive.controlBudget("step",0.65);
        assertEquals(GeoDrive.MAX_SPEED,drive.speed,.001);
        double before=drive.speed;
        drive.controlBudget("coast",0.65);
        assertTrue(drive.speed<before);
        drive.controlBudget("brake",0.8);
        drive.controlBudget("brake",0.8);
        assertEquals(0,drive.speed,.001);
        assertEquals(0,drive.controlBudget("coast",0.65),.001);
        assertTrue(drive.controlBudget("step",60)<1);
        assertEquals(drive.speed,drive.copy().speed,.001);
    }
    @Test void reverseIsBoundedToCurrentRoadAndCountsDistance()throws Exception{
        var graph=dir.resolve("reverse.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nM\t1\t0\t0\nM\t2\t100\t0\nD\t1\t2\n");
        var map=new GeoProjection(graph);var car=new GeoDrive(false,"1");
        car.advance(map,0,12);
        car.controlBudget("step",.5);
        car.controlBudget("reverse",.8);
        assertEquals(0,car.speed,.001);
        double budget=car.controlBudget("reverse",.8);
        assertTrue(car.speed<0);assertTrue(budget>0);
        assertEquals(budget,car.reverse(map,budget),.001);
        assertEquals(12-budget,car.position(map).x(),.001);
        assertEquals(12+budget,car.meters,.001);
        car.reverse(map,100);
        assertEquals(0,car.position(map).x(),.001);
        assertEquals(0,car.reverse(map,5),.001);
    }
    @Test void roadSpeedTargetsAreBounded()throws Exception{
        var graph=dir.resolve("speeds.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nM\t1\t0\t0\nM\t2\t100\t0\nD\t1\t2\t72\nD\t2\t1\t20\n");
        var map=new GeoProjection(graph);
        assertEquals(72,map.speedLimit("1","2"));
        assertEquals(20,map.speedLimit("2","1"));
        var drive=new GeoDrive(false,"1");
        for(int i=0;i<20;i++)drive.controlBudget("step",0.65,map.speedLimit("1","2")/3.6);
        assertEquals(20,drive.speed,.001);
        drive.controlBudget("step",0.65,map.speedLimit("2","1")/3.6);
        assertEquals(20/3.6,drive.speed,.001);
    }
    @Test void signalStopsCarBeforeJunction()throws Exception{
        var graph=dir.resolve("signal.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nM\t1\t0\t0\nM\t2\t100\t0\nD\t1\t2\nS\t2\t0\n");
        var map=new GeoProjection(graph);
        var drive=new GeoDrive(false,"1");
        assertEquals(97,drive.advance(map,0,100,0),.001);
        assertTrue(drive.waitingForSignal);
        assertEquals(0,drive.advance(map,0,5,0),.001);
        assertEquals(3,drive.advance(map,0,5,17),.001);
        assertFalse(drive.waitingForSignal);
    }
    @Test void ownedTwoWheelersHaveSeparateWalletParkingAndCondition(){
        var t=TownLife.create(new WorldState());
        t.player.place=TownLife.Place.WORKSHOP;t.player.destination=t.player.place;t.player.money=300;
        int dealer=t.employerFunds.getOrDefault("technician",0);
        LightMotorLife.action(t,"scooter","buy",600);
        LightMotorLife.action(t,"motorcycle","buy",600);
        assertEquals(85,t.player.money);
        assertEquals(dealer+215,t.employerFunds.get("technician").intValue());
        assertEquals(3,LightMotorLife.get(t,"scooter","fuel"));
        assertEquals(4,LightMotorLife.get(t,"motorcycle","fuel"));
        LightMotorLife.park(t,"motorcycle",TownLife.Place.PARK);
        assertThrows(IllegalArgumentException.class,()->LightMotorLife.action(t,"motorcycle","sell",600));
        LightMotorLife.action(t,"scooter","sell",600);
        assertEquals(115,t.player.money);
        assertNull(LightMotorLife.parked(t,"scooter"));
        assertEquals(TownLife.Place.PARK,LightMotorLife.parked(t,"motorcycle"));
        assertEquals(0,JusticeLife.thefts(t));
    }
    @Test void lightVehicleLimitsAndCustody(){
        var s=new WorldState();var t=TownLife.create(s);
        t.player.place=TownLife.Place.MARKET;t.player.destination=t.player.place;
        VehicleTheftLife.takeLight(t,s,"scooter",new ArrayList<>(),new ArrayList<>());
        assertEquals("scooter",VehicleTheftLife.lightKind(t));
        assertEquals(6,VehicleTheftLife.get(t,"fuel"));
        VehicleTheftLife.set(t,"fuel",2);
        VehicleTheftLife.recover(t);
        assertEquals(2,VehicleTheftLife.reserveFuel(t,"scooter"));
        assertEquals(9,VehicleTheftLife.reserveFuel(t,"motorcycle"));
        var scooter=new GeoDrive(true,false,false,"scooter","1");
        var motorcycle=new GeoDrive(true,false,false,"motorcycle","1");
        assertEquals(45,scooter.vehicleLimit(72),.001);
        assertEquals(72,motorcycle.vehicleLimit(72),.001);
        scooter.controlBudget("step",.5,20);motorcycle.controlBudget("step",.5,20);
        assertTrue(motorcycle.speed>scooter.speed);
        assertEquals("motorcycle",motorcycle.copy().lightKind);
    }
    @Test void reserveMaintenanceConsumesFundsAndSuppliesOnlyOncePerDay(){
        var s=new WorldState();var t=TownLife.create(s);
        s.day=2;s.minute=480;
        t.industryStocks.put("reserve:bus:fuel",2);
        t.industryStocks.put("reserve:bus:condition",40);
        t.industryStocks.put(FuelLife.STOCK,4);
        t.technicalMaterials.put("spare-parts",1);
        t.employerFunds.put("city-maintenance",30);
        int garage=t.employerFunds.getOrDefault("technician",0);
        int station=t.employerFunds.getOrDefault(FuelLife.ACCOUNT,0);
        ReserveFleetLife.tick(t,s);
        assertEquals(70,VehicleTheftLife.reserveCondition(t,"bus"));
        assertEquals(6,VehicleTheftLife.reserveFuel(t,"bus"));
        assertEquals(0,FuelLife.stock(t));
        assertEquals(0,t.technicalMaterials.get("spare-parts").intValue());
        assertEquals(7,t.employerFunds.get("city-maintenance").intValue());
        assertEquals(garage+15,t.employerFunds.get("technician").intValue());
        assertEquals(station+8,t.employerFunds.get(FuelLife.ACCOUNT).intValue());
        t.industryStocks.put(FuelLife.STOCK,3);
        ReserveFleetLife.tick(t,s);
        assertEquals(6,VehicleTheftLife.reserveFuel(t,"bus"));
        s.day++;
        t.employerFunds.put("city-maintenance",0);
        ReserveFleetLife.tick(t,s);
        assertEquals(6,VehicleTheftLife.reserveFuel(t,"bus"));
        assertEquals(3,FuelLife.stock(t));
    }
    @Test void truckHasIndependentPersistentReserveCondition(){
        var t=TownLife.create(new WorldState());
        t.player.place=TownLife.Place.WORKSHOP;t.player.destination=t.player.place;
        VehicleTheftLife.takeTruck(t,new WorldState(),new ArrayList<>(),new ArrayList<>());
        assertTrue(VehicleTheftLife.truck(t));
        assertFalse(VehicleTheftLife.bus(t));
        VehicleTheftLife.set(t,"fuel",9);VehicleTheftLife.set(t,"condition",70);
        VehicleTheftLife.recover(t);
        assertEquals(9,VehicleTheftLife.reserveFuel(t,"truck"));
        assertEquals(70,VehicleTheftLife.reserveCondition(t,"truck"));
        assertEquals(12,VehicleTheftLife.reserveFuel(t,"bus"));
        var drive=new GeoDrive(true,false,true,"1");
        drive.controlBudget("step",0.5,20);
        assertEquals(0.6,drive.speed,.001);
        assertEquals(60,drive.vehicleLimit(72),.001);
        assertTrue(drive.copy().truck);
    }
    @Test void reserveBusCustodyAndRecoveryAreSeparate()throws Exception{
        var s=new WorldState();var t=TownLife.create(s);
        t.player.place=TownLife.Place.STAZIONE;t.player.destination=t.player.place;
        t.player.carPlace=TownLife.Place.WORKSHOP;t.player.carFuel=4;t.player.carCondition=80;
        VehicleTheftLife.takeBus(t,s,new ArrayList<>(),new ArrayList<>());
        assertTrue(VehicleTheftLife.bus(t));
        assertEquals(1,JusticeLife.thefts(t));
        assertThrows(IllegalArgumentException.class,()->VehicleTheftLife.takeBus(t,s,new ArrayList<>(),new ArrayList<>()));
        var drive=new GeoDrive(true,true,"1");
        drive.controlBudget("step",0.65,20);
        assertEquals(1.04,drive.speed,.001);
        assertTrue(drive.copy().bus);
        for(int i=0;i<30;i++)drive.controlBudget("step",0.65,20);
        assertEquals(15,drive.speed,.001);
        VehicleTheftLife.recover(t);
        assertFalse(VehicleTheftLife.bus(t));
        assertFalse(VehicleTheftLife.active(t));
        assertEquals(4,t.player.carFuel);
        assertEquals(TownLife.Place.WORKSHOP,t.player.carPlace);
    }
    @Test void directedRoadAndTheftAreSeparateFromLegalCar()throws Exception{
        var graph=dir.resolve("graph.tsv");
        Files.writeString(graph,"N\t1\t0\t0\nN\t2\t100\t0\nE\t1\t2\nM\t1\t0\t0\nM\t2\t100\t0\nD\t1\t2\n");
        var map=new GeoProjection(graph);
        assertEquals(36,map.speedLimit("1","2"));
        var drive=new GeoDrive(false,"1");
        assertEquals(8,drive.advance(map,0,8),.01);
        assertEquals(8,drive.position(map).x(),.01);
        drive.advance(map,0,200);
        assertEquals(100,drive.position(map).x(),.01);
        assertEquals(0,drive.advance(map,0,10),.01);
        var s=new WorldState();var t=TownLife.create(s);
        t.player.carPlace=TownLife.Place.WORKSHOP;t.player.carFuel=4;t.player.carCondition=80;
        var owner=new TownLife.Citizen("resident-test","Test Resident","Mechanic",t.player.place);
        owner.generationIndex=3;t.people.put(owner.id,owner);
        VehicleTheftLife.take(t,s,owner,new ArrayList<>(),new ArrayList<>());
        assertTrue(VehicleTheftLife.missing(t,owner));
        assertEquals(3,VehicleTheftLife.get(t,"owner"));
        assertTrue(VehicleTheftLife.active(t));
        assertEquals(1,JusticeLife.thefts(t));
        assertEquals(4,t.player.carFuel);
        assertEquals(TownLife.Place.WORKSHOP,t.player.carPlace);
        s.minute+=61;
        JusticeLife.tick(t,s,new ArrayList<>(),new ArrayList<>());
        assertTrue(JusticeLife.confined(t));assertFalse(VehicleTheftLife.active(t));
        assertEquals(TownLife.Place.WORKSHOP,t.player.carPlace);
    }
}
