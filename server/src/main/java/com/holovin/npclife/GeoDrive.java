package com.holovin.npclife;

import java.util.*;

/** Server-authoritative free driving with a legacy road-graph mode for route tests. */
final class GeoDrive {
    record Pose(boolean active,boolean stolen,double x,double z,double heading,int fuel,int condition,double speedKmh,int speedLimitKmh,String vehicleKind,String message){}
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
    long lastCheckpoint;
    void updateSteering(int turn,double elapsed){
        double target=Math.max(-1,Math.min(1,turn));
        double change=Math.max(0,Math.min(.35,elapsed))*(turn==0?6.0:4.5);
        steering+=Math.copySign(Math.min(Math.abs(target-steering),change),target-steering);
    }
    boolean buildingImpact;
    double halfLength(){return bus?3.75:truck?3.6:lightKind.isEmpty()?2.0:1.05;}
    double halfWidth(){return bus||truck?1.2:lightKind.isEmpty()?0.92:0.40;}
    void enableFree(GeoProjection.Point at,double yaw){freePosition=at;freeHeading=yaw;steering=0;lastCheckpoint=System.nanoTime();}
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
    static final double MAX_SPEED=10.0; // legacy default, m/s
    static final double HIGHWAY_SPEED=20.0; // prototype safety/performance cap
    long lastStep,checkUntil;
    GeoDrive(boolean stolen,String from){this(stolen,false,from);}
    GeoDrive(boolean stolen,boolean bus,String from){this(stolen,bus,false,from);}
    GeoDrive(boolean stolen,boolean bus,boolean truck,String from){this(stolen,bus,truck,"",from);}
    GeoDrive(boolean stolen,boolean bus,boolean truck,String lightKind,String from){this.lightKind=lightKind;this.stolen=stolen;this.bus=bus;this.truck=truck;this.from=from;this.to=from;lastStep=System.nanoTime();}
    GeoDrive copy(){
        var c=new GeoDrive(stolen,bus,truck,lightKind,from);c.to=to;c.progress=progress;c.meters=meters;c.speed=speed;c.lastStep=lastStep;c.checkUntil=checkUntil;c.pendingTurn=pendingTurn;c.freePosition=freePosition;c.freeHeading=freeHeading;c.steering=steering;c.lastCheckpoint=lastCheckpoint;return c;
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
