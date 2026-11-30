package com.holovin.npclife;

import java.util.*;

/** Server-authoritative free driving with a legacy road-graph mode for route tests. */
final class GeoDrive {
    record Pose(boolean active,boolean stolen,double x,double z,double heading,int fuel,int condition,double speedKmh,int speedLimitKmh,String vehicleKind,String message,double steering,double roll,double pitch,VehicleDamageLife.View parts,GeoSuspension.View suspension){
        Pose(boolean active,boolean stolen,double x,double z,double heading,int fuel,int condition,double speedKmh,int speedLimitKmh,String vehicleKind,String message){
            this(active,stolen,x,z,heading,fuel,condition,speedKmh,speedLimitKmh,vehicleKind,message,0,0,0,VehicleDamageLife.NONE,GeoSuspension.REST);
        }
    }
    final boolean stolen;
    final boolean bus;
    final boolean truck;
    final String lightKind;
    String from,to;
    double progress,meters,speed;
    boolean waitingForSignal;
    int pendingTurn;
    GeoProjection.Point freePosition;
    double freeHeading;
    double steering;
    double lateralSpeed,yawRate;
    double visualRoll,visualPitch;
    GeoSuspension suspension=new GeoSuspension();
    double impactSpeed;
    int condition=100;
    int tireMask;
    VehicleDamageLife.View mechanical=VehicleDamageLife.NONE;
    static double powerFactor(int condition){return .35+.65*Math.max(0,Math.min(100,condition))/100.0;}
    static double gripFactor(int condition){return condition>=25?1.0:.45+.55*Math.max(0,condition)/25.0;}
    static double speedFactor(int condition){return condition>=50?1.0:.35+.65*Math.max(0,condition)/50.0;}
    record Motion(double requested,double traveled){}
    long lastCheckpoint;
    void updateSteering(int turn,double elapsed){
        double target=Math.max(-1,Math.min(1,turn));
        double change=Math.max(0,Math.min(.35,elapsed))*(turn==0?6.0:4.5);
        steering+=Math.copySign(Math.min(Math.abs(target-steering),change),target-steering);
    }
    boolean buildingImpact,vehicleImpact;
    record Obstacle(GeoProjection.Point at,double yaw,double halfLength,double halfWidth){}
    static boolean overlaps(GeoProjection.Point a,double yaw,double l,double w,Obstacle b){
        double dx=b.at.x()-a.x(),dz=b.at.z()-a.z();
        for(double axis:new double[]{yaw,yaw+Math.PI/2,b.yaw,b.yaw+Math.PI/2}){
            double distance=Math.abs(dx*Math.cos(axis)-dz*Math.sin(axis));
            double reach=w*Math.abs(Math.cos(axis-yaw))+l*Math.abs(Math.sin(axis-yaw))
                +b.halfWidth*Math.abs(Math.cos(axis-b.yaw))+b.halfLength*Math.abs(Math.sin(axis-b.yaw));
            if(distance>=reach)return false;
        }
        return true;
    }
    double halfLength(){return bus?3.75:truck?3.6:lightKind.isEmpty()?2.0:1.05;}
    double halfWidth(){return bus||truck?1.2:lightKind.isEmpty()?0.92:0.40;}
    void enableFree(GeoProjection.Point at,double yaw){freePosition=at;freeHeading=yaw;steering=0;lateralSpeed=0;yawRate=0;suspension=new GeoSuspension();lastCheckpoint=System.nanoTime();}
    int targetLimit(GeoProjection map){return freePosition!=null? (int)vehicleLimit(72):map.speedLimit(from,to);}
    /** Continuous heading and swept footprint collision, independent of road nodes. */
    double moveFree(GeoFreeSpace space,int turn,double budget,boolean reversing){
        buildingImpact=false;waitingForSignal=false;
        if(budget<=0)return 0;
        int steps=Math.max(1,(int)Math.ceil(budget/0.20));
        double step=budget/steps,moved=0,sign=reversing?-1:1;
        double wheelbase=bus||truck?4.2:lightKind.isEmpty()?2.65:1.35;
        double maxAngle=Math.toRadians(34)/(1.0+Math.pow(Math.abs(speed)/12.0,2));
        double curvature=Math.tan(maxAngle*steering)/wheelbase;
        for(int i=0;i<steps;i++){
            double yaw=freeHeading-sign*step*curvature;
            double mid=(freeHeading+yaw)/2;
            var at=new GeoProjection.Point(freePosition.x()-Math.sin(mid)*step*sign,freePosition.z()-Math.cos(mid)*step*sign);
            if(!space.vehicleClear(at,yaw,halfLength(),halfWidth())){buildingImpact=true;speed=0;break;}
            freePosition=at;freeHeading=Math.atan2(Math.sin(yaw),Math.cos(yaw));moved+=step;
        }
        meters+=moved;return moved;
    }
    /** Arcade vehicle dynamics integrated at a fixed small timestep. Long
     * stalls discard input rather than teleporting. Positive steering is right. */
    static boolean staleControl(long received,long now){return now-received>250_000_000L;}
    static double controlDuration(double elapsed){return Math.max(0,Math.min(elapsed>.30?.20:.30,elapsed));}
    Motion arcadeStep(GeoFreeSpace space,String command,int turn,double elapsed,double limit){
        return arcadeStep(space,command,turn,elapsed,limit,List.of());
    }
    Motion arcadeStep(GeoFreeSpace space,String command,int turn,double elapsed,double limit,List<Obstacle> obstacles){
        return arcadeStep(space,command,turn,elapsed,limit,obstacles,List.of());
    }
    Motion arcadeStep(GeoFreeSpace space,String command,int turn,double elapsed,double limit,List<Obstacle> obstacles,List<Obstacle> staticObstacles){
        buildingImpact=false;vehicleImpact=false;waitingForSignal=false;impactSpeed=0;
        // Ordinary server stalls must not repeatedly reset momentum. A truly
        // abandoned input still stops the vehicle; never integrate the full delay.
        if(elapsed>=5.0){speed=0;lateralSpeed=0;yawRate=0;return new Motion(0,0);}
        double duration=controlDuration(elapsed);
        int steps=Math.max(1,(int)Math.ceil(duration*120));
        double dt=duration/steps,requested=0,traveled=0;
        boolean handbrake=command.equals("handbrake");
        double wheelbase=bus?4.8:truck?4.2:lightKind.isEmpty()?2.65:1.35;
        double engine=truck?2.2:bus?2.5:lightKind.equals("motorcycle")?7:lightKind.equals("scooter")?3.5:5.0;
        engine*=powerFactor(condition)*mechanical.power();
        limit*=speedFactor(condition)*mechanical.speed();
        double gripHealth=gripFactor(condition)*VehicleDamageLife.tireGrip(tireMask)*mechanical.grip();
        limit*=VehicleDamageLife.tireGrip(tireMask);
        double brake=(bus||truck?5.5:9.0)*gripHealth*mechanical.braking();
        for(int i=0;i<steps;i++){
            updateSteering(turn,dt);
            double oldSpeed=speed;
            double throttle=command.equals("step")?1:0;
            double reverseLimit=bus||truck?2.5:lightKind.isEmpty()?4.5:1.5;
            double target=command.equals("reverse")&&speed<=0?-Math.min(reverseLimit,limit):throttle>0&&speed>=0?limit:0;
            double rate=handbrake?(bus||truck?3.8:6.0)*gripHealth*mechanical.braking():command.equals("brake")||command.equals("reverse")&&speed>0||throttle>0&&speed<0?brake:command.equals("reverse")?2.7:throttle>0?engine*(1-.45*Math.min(1,Math.abs(speed)/Math.max(1,limit))):.42+.025*Math.abs(speed);
            speed+=Math.copySign(Math.min(Math.abs(target-speed),rate*dt),target-speed);
            double maxSteer=bus?31:truck?34:lightKind.isEmpty()?37:42;
            double angle=Math.toRadians(maxSteer)/(1+Math.pow(Math.abs(speed)/(bus||truck?11:15),2))*steering;
            double targetYaw=-speed*Math.tan(angle)/wheelbase;
            double grip=(handbrake?2.1:9.0)*gripHealth;
            double targetSlip=Math.abs(speed)>3?-targetYaw*Math.abs(speed)*(handbrake?.48:(1-gripHealth)*.35):0;
            yawRate+=(targetYaw*(handbrake?1.45:1)-yawRate)*Math.min(1,dt*(handbrake?5:12));
            lateralSpeed+=(targetSlip-lateralSpeed)*Math.min(1,grip*dt);
            if(Math.abs(speed)<.08&&Math.abs(lateralSpeed)<.08){yawRate=0;lateralSpeed=0;}
            double yaw=freeHeading+yawRate*dt,mid=(freeHeading+yaw)*.5;
            double longitudinal=(oldSpeed+speed)*.5*dt,side=lateralSpeed*dt;
            double distance=Math.hypot(longitudinal,side);
            requested+=distance;
            var at=new GeoProjection.Point(freePosition.x()-Math.sin(mid)*longitudinal+Math.cos(mid)*side,freePosition.z()-Math.cos(mid)*longitudinal-Math.sin(mid)*side);
            if(distance>1e-8){
                buildingImpact=!space.vehicleClear(at,yaw,halfLength(),halfWidth());
                if(!buildingImpact)for(var obstacle:staticObstacles){
                    if(overlaps(at,yaw,halfLength(),halfWidth(),obstacle)
                        &&(!overlaps(freePosition,freeHeading,halfLength(),halfWidth(),obstacle)
                        ||at.distance(obstacle.at)<=freePosition.distance(obstacle.at))){
                        buildingImpact=true;break;
                    }
                }
                for(var obstacle:obstacles){
                    if(at.distance(obstacle.at)>halfLength()+obstacle.halfLength+2)continue;
                    if(overlaps(at,yaw,halfLength(),halfWidth(),obstacle)
                        &&(!overlaps(freePosition,freeHeading,halfLength(),halfWidth(),obstacle)
                        ||at.distance(obstacle.at)<=freePosition.distance(obstacle.at))) {vehicleImpact=true;break;}
                }
                if(buildingImpact||vehicleImpact){
                    impactSpeed=Math.hypot(oldSpeed,lateralSpeed)*3.6;
                    suspension.impact(impactSpeed,oldSpeed<0);
                    speed=0;lateralSpeed=0;yawRate=0;break;
                }
            }
            freePosition=at;freeHeading=Math.atan2(Math.sin(yaw),Math.cos(yaw));traveled+=distance;
            suspension.step(dt,(speed-oldSpeed)/Math.max(dt,.001),-yawRate*speed,speed,meters+traveled,tireMask,bus||truck);
            var attitude=suspension.view();
            visualRoll=attitude.roll();visualPitch=attitude.pitch();
        }
        meters+=traveled;
        return new Motion(requested,traveled);
    }
    // Abstract fuel units are intentionally generous on a compact city map.
    static double metersPerFuel(String lightKind){return lightKind.isEmpty()?1200:2000;}
    static int fuelUsed(double before,double after,String lightKind){
        double interval=metersPerFuel(lightKind);
        return Math.max(0,(int)(after/interval)-(int)(before/interval));
    }
    static int fuelRemainder(double meters,String lightKind){
        return (int)Math.min(metersPerFuel(lightKind)*1000-1,Math.round((meters%metersPerFuel(lightKind))*1000));
    }
    static final double MAX_SPEED=10.0; // legacy default, m/s
    static final double HIGHWAY_SPEED=20.0; // prototype safety/performance cap
    long lastStep,checkUntil;
    GeoDrive(boolean stolen,String from){this(stolen,false,from);}
    GeoDrive(boolean stolen,boolean bus,String from){this(stolen,bus,false,from);}
    GeoDrive(boolean stolen,boolean bus,boolean truck,String from){this(stolen,bus,truck,"",from);}
    GeoDrive(boolean stolen,boolean bus,boolean truck,String lightKind,String from){this.lightKind=lightKind;this.stolen=stolen;this.bus=bus;this.truck=truck;this.from=from;this.to=from;lastStep=System.nanoTime();}
    GeoDrive copy(){
        var c=new GeoDrive(stolen,bus,truck,lightKind,from);c.to=to;c.progress=progress;c.meters=meters;c.speed=speed;c.lastStep=lastStep;c.checkUntil=checkUntil;c.pendingTurn=pendingTurn;c.freePosition=freePosition;c.freeHeading=freeHeading;c.steering=steering;c.lateralSpeed=lateralSpeed;c.yawRate=yawRate;c.visualRoll=visualRoll;c.visualPitch=visualPitch;c.impactSpeed=impactSpeed;c.condition=condition;c.tireMask=tireMask;c.mechanical=mechanical;c.suspension=suspension.copy();c.lastCheckpoint=lastCheckpoint;return c;
    }
    GeoProjection.Point position(GeoProjection map){return freePosition!=null?freePosition:map.motorNodes.get(from).lerp(map.motorNodes.get(to),progress);}
    double heading(GeoProjection map){
        if(freePosition!=null)return freeHeading;
        var a=map.motorNodes.get(from);var b=map.motorNodes.get(to);
        return Math.atan2(-(b.x()-a.x()),-(b.z()-a.z()));
    }
    String next(GeoProjection map,int turn){
        var options=new ArrayList<>(map.motorEdges.getOrDefault(to,List.of()));
        if(options.size()>1)options.remove(from);
        if(options.isEmpty())return null;
        if(from.equals(to))return options.get(0);
        var a=map.motorNodes.get(from);var b=map.motorNodes.get(to);
        double heading=Math.atan2(b.z()-a.z(),b.x()-a.x());
        Comparator<String> cmp=Comparator.comparingDouble(n->{
            var c=map.motorNodes.get(n);
            double angle=Math.atan2(c.z()-b.z(),c.x()-b.x())-heading;
            angle=Math.atan2(Math.sin(angle),Math.cos(angle));
            return Math.abs(angle-turn*Math.PI/2);
        });
        return options.stream().min(cmp.thenComparing(n->n)).orElse(null);
    }
    // Queue an indicator until an actual junction offers the requested direction.
    void queueTurn(int turn){if(turn!=0)pendingTurn=turn;}
    private boolean matchesTurn(GeoProjection map,String candidate,int turn){
        if(turn==0||from.equals(to))return false;
        var a=map.motorNodes.get(from);var b=map.motorNodes.get(to);var c=map.motorNodes.get(candidate);
        double angle=Math.atan2(c.z()-b.z(),c.x()-b.x())-Math.atan2(b.z()-a.z(),b.x()-a.x());
        angle=Math.atan2(Math.sin(angle),Math.cos(angle));
        return angle*turn>Math.PI/6;
    }
    /** Bound elapsed time so pauses or network stalls cannot teleport the car. */
    double controlBudget(String command,double elapsed){return controlBudget(command,elapsed,MAX_SPEED);}
    double vehicleLimit(double roadLimit){return Math.min(roadLimit,lightKind.equals("scooter")?45:truck?60:bus?54:72);}
    double controlBudget(String command,double elapsed,double limit){
        limit=Math.max(0,Math.min(vehicleLimit(72)/3.6,limit));
        speed=Math.max(-3.0,Math.min(speed,limit));
        double dt=Math.max(0,Math.min(freePosition!=null?0.35:0.8,elapsed));
        if(elapsed>1.5){speed=0;return 0;}
        double initial=speed;
        if(command.equals("reverse")||command.equals("handbrake")||initial<0){
            double target=command.equals("reverse")&&initial<=0?-Math.min(3.0,limit):0;
            double rate=command.equals("handbrake")?10:command.equals("reverse")&&initial<=0?1.8:command.equals("coast")?1.8:8;
            double change=target-initial;
            double used=Math.min(dt,Math.abs(change)/rate);
            speed=initial+Math.copySign(rate*used,change);
            if(used<dt)speed=target;
            return Math.abs((initial+speed)*0.5*used+speed*(dt-used));
        }
        double acceleration=switch(command){case "step" -> lightKind.equals("motorcycle")?4.5:lightKind.equals("scooter")?2.5:truck?1.2:bus?1.6:3.0;case "brake" -> !lightKind.isEmpty()?-6.0:truck?-4.0:bus?-5.0:-8.0;default -> freePosition!=null?-0.65:-1.8;};
        speed=Math.max(0,Math.min(limit,speed+acceleration*dt));
        if(acceleration<0&&initial+acceleration*dt<0)dt=initial/-acceleration;
        return (initial+speed)*0.5*dt;
    }
    /** Reverse only on the current edge: no jumping through intersections. */
    double reverse(GeoProjection map,double budget){
        waitingForSignal=false;
        double length=map.motorNodes.get(from).distance(map.motorNodes.get(to));
        if(length<0.01)return 0;
        double moved=Math.min(Math.max(0,budget),length*progress);
        progress=Math.max(0,progress-moved/length);meters+=moved;return moved;
    }
    double advance(GeoProjection map,int turn,double budget){return advance(map,turn,budget,System.currentTimeMillis()/1000);}
    double advance(GeoProjection map,int turn,double budget,long seconds){
        waitingForSignal=false;
        queueTurn(turn);
        double traveled=0;
        for(int i=0;i<24&&budget>0.001;i++){
            if(from.equals(to)||progress>=1){
                String n=next(map,0);if(n==null)break;
                var options=new ArrayList<>(map.motorEdges.getOrDefault(to,List.of()));
                options.remove(from);
                if(pendingTurn!=0&&options.size()>1){
                    String requested=next(map,pendingTurn);
                    if(requested!=null&&matchesTurn(map,requested,pendingTurn)){n=requested;pendingTurn=0;}
                }
                from=to;to=n;progress=0;
            }
            double length=map.motorNodes.get(from).distance(map.motorNodes.get(to));
            if(length<0.01){progress=1;continue;}
            double available=length*(1-progress);
            double stop=Math.min(3,length*0.8);
            if(available>=stop-0.001&&!map.signalGreen(from,to,seconds)){
                double allowed=Math.max(0,available-stop);
                if(budget>=allowed){
                    progress=Math.min(1,progress+allowed/length);
                    traveled+=allowed;waitingForSignal=true;speed=0;break;
                }
            }
            double step=Math.min(budget,available);
            progress=Math.min(1,progress+step/length);
            traveled+=step;budget-=step;
        }
        meters+=traveled;return traveled;
    }
}
