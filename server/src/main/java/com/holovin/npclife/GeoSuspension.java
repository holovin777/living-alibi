package com.holovin.npclife;

/** Four independent damped springs for the arcade chassis on a flat world. */
final class GeoSuspension {
    record View(double heave,double roll,double pitch,double fl,double fr,double rl,double rr){}
    static final View REST=new View(0,0,0,0,0,0,0);
    private final double[] displacement=new double[4],velocity=new double[4];
    void step(double dt,double acceleration,double lateral,double speed,double meters,int tires,boolean heavy){
        double spring=heavy?80:125,damping=heavy?13:17;
        for(int i=0;i<4;i++){
            double side=i%2==0?-1:1,axle=i<2?1:-1;
            double rough=Math.sin(meters*3.4+i*1.7)*Math.min(.008,Math.abs(speed)*.00045);
            double flat=(tires&(1<<i))==0?0:-.035+Math.sin(meters*8)*Math.min(.025,Math.abs(speed)*.002);
            double target=Math.max(-.11,Math.min(.11,axle*acceleration*.004+side*lateral*.006+rough+flat));
            velocity[i]+=(spring*(target-displacement[i])-damping*velocity[i])*dt;
            displacement[i]=Math.max(-.14,Math.min(.14,displacement[i]+velocity[i]*dt));
        }
    }
    void impact(double speed,boolean reverse){
        double kick=Math.min(.9,Math.max(0,speed)*.025);
        for(int i=0;i<4;i++)if((i<2)!=reverse)velocity[i]-=kick;
    }
    View view(){
        double left=(displacement[0]+displacement[2])*.5,right=(displacement[1]+displacement[3])*.5;
        double front=(displacement[0]+displacement[1])*.5,rear=(displacement[2]+displacement[3])*.5;
        return new View((left+right)*.5,(right-left)/1.55,(front-rear)/2.65,displacement[0],displacement[1],displacement[2],displacement[3]);
    }
    GeoSuspension copy(){
        var next=new GeoSuspension();
        System.arraycopy(displacement,0,next.displacement,0,4);
        System.arraycopy(velocity,0,next.velocity,0,4);
        return next;
    }
}
