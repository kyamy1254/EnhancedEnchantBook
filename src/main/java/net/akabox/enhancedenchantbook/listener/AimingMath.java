package net.akabox.enhancedenchantbook.listener;

import org.bukkit.util.Vector;

public final class AimingMath {
    private AimingMath() {}
    public static double bowCharge(int ticks) { double t=Math.max(0,ticks)/20d;return Math.min(1,(t*t+2*t)/3); }
    public static int lockStage(int elapsed,int stageTicks) { return Math.min(3,1+Math.max(0,elapsed)/Math.max(1,stageTicks)); }
    public static float lockProgress(int elapsed,int stageTicks) {
        return (float)Math.max(0,Math.min(1,Math.max(0,elapsed)/(2d*Math.max(1,stageTicks))));
    }
    public static double lockCone(boolean complete,double acquisition,double retention) {
        return complete ? Math.max(acquisition,retention) : acquisition;
    }
    public static boolean withinCone(Vector direction,Vector displacement,double degrees) {
        return displacement.lengthSquared()>1e-8 && direction.lengthSquared()>1e-8
                && direction.clone().normalize().dot(displacement.clone().normalize())>=Math.cos(Math.toRadians(degrees))-1e-10;
    }
    public static boolean outsideNearClip(Vector displacement,double minimum) {
        return displacement.lengthSquared()>=minimum*minimum;
    }
    public static Vector[] impactRing(Vector faceNormal) {
        return impactRing(faceNormal,.28);
    }
    public static Vector[] impactRing(Vector faceNormal,double radius) {
        Vector normal=faceNormal.clone();
        if(normal.lengthSquared()<1e-8) normal=new Vector(0,1,0);
        normal.normalize();
        Vector axis=normal.clone().crossProduct(Math.abs(normal.getY())<.9 ? new Vector(0,1,0) : new Vector(1,0,0)).normalize();
        Vector other=normal.clone().crossProduct(axis).normalize();
        Vector[] result=new Vector[12];
        for(int i=0;i<result.length;i++) {
            double angle=2*Math.PI*i/result.length;
            result[i]=axis.clone().multiply(radius*Math.cos(angle)).add(other.clone().multiply(radius*Math.sin(angle)));
        }
        return result;
    }
    /** Fraction of a physics segment inside the spherical preview range. Inputs are unchanged. */
    public static double rangeFraction(Vector from,Vector step,double range) {
        double a=step.lengthSquared(),remaining=range*range-from.lengthSquared();
        if(a<1e-16 || remaining< -1e-8) return 0;
        if(from.clone().add(step).lengthSquared()<=range*range) return 1;
        double dot=from.dot(step);
        return Math.max(0,Math.min(1,(-dot+Math.sqrt(Math.max(0,dot*dot+a*remaining)))/a));
    }
    public static Vector nextVelocity(Vector velocity,boolean water) { return velocity.clone().multiply(water?.6:.99).subtract(new Vector(0,.05,0)); }
    public static Vector turn(Vector velocity,Vector toTarget,double maximumDegrees) {
        double speed=velocity.length();if(speed<1e-8 || toTarget.lengthSquared()<1e-8) return velocity.clone();
        Vector from=velocity.clone().normalize(),to=toTarget.clone().normalize();
        double angle=Math.acos(Math.max(-1,Math.min(1,from.dot(to))));
        double maximum=Math.toRadians(Math.max(0,maximumDegrees));
        if(angle<=maximum) return to.multiply(speed);
        Vector axis=from.clone().crossProduct(to);
        if(axis.lengthSquared()<1e-10) axis=from.clone().crossProduct(Math.abs(from.getY())<.9 ? new Vector(0,1,0):new Vector(1,0,0));
        return from.rotateAroundAxis(axis.normalize(),maximum).multiply(speed);
    }
    public static byte glowFlags(byte actual,boolean selected) { return selected?(byte)(actual|0x40):actual; }
}
