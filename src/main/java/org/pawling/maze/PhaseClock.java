package org.pawling.maze;

/** Tick-based clock: 20 server ticks per nominal second. Empty arena pauses. */
public final class PhaseClock {
    public static final int DAY=300, NIGHT=240;
    public enum Event { NONE, WARNING, DUSK, DAWN }
    private boolean night;
    private int remaining=DAY;
    public boolean night(){return night;}
    public int remaining(){return remaining;}
    public Event second(boolean active){
        if(!active)return Event.NONE;
        --remaining;
        if(!night&&remaining==30)return Event.WARNING;
        if(remaining>0)return Event.NONE;
        night=!night;
        remaining=night?NIGHT:DAY;
        return night?Event.DUSK:Event.DAWN;
    }
}
