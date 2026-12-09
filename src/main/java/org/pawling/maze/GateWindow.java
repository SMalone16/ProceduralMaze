package org.pawling.maze;

/** A single shared physical exit window. Repeated clicks never extend it. */
public final class GateWindow {
    private MazeLayout.Gate active;
    private int remaining;
    public MazeLayout.Gate active(){return active;}
    public int remaining(){return remaining;}
    public boolean isOpen(MazeLayout.Gate gate,boolean night){return gate!=null&&gate==active&&remaining>0&&!night;}
    public boolean open(MazeLayout.Gate gate,boolean night,int daylight){
        if(gate==null||night||daylight<=0||active!=null)return false;
        active=gate;remaining=Math.min(60,daylight);return true;
    }
    public boolean tick(boolean night){
        if(active==null)return false;
        if(night||--remaining<=0)return close();
        return false;
    }
    public boolean close(){
        if(active==null)return false;
        active=null;remaining=0;return true;
    }
}
