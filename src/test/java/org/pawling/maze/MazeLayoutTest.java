package org.pawling.maze;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MazeLayoutTest {
    private int[][] distances(MazeLayout maze,boolean closed,int sx,int sz){
        int[][] d=new int[300][300];for(int[] a:d)Arrays.fill(a,-1);
        ArrayDeque<MazeLayout.Pos> q=new ArrayDeque<>();q.add(new MazeLayout.Pos(sx,sz));d[sx][sz]=0;
        while(!q.isEmpty()){
            MazeLayout.Pos p=q.remove();
            for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int x=p.x()+dir[0],z=p.z()+dir[1];
                if(x<0||z<0||x>=300||z>=300||d[x][z]>=0||!maze.passable(x,z,closed))continue;
                d[x][z]=d[p.x()][p.z()]+1;q.add(new MazeLayout.Pos(x,z));
            }
        }
        return d;
    }
    @Test void allCorridorsConnectedAndKeyReachable(){
        for(int seed=0;seed<100;seed++){
            MazeLayout maze=new MazeLayout(seed);
            int[][] d=distances(maze,true,147,0);
            for(int x=0;x<300;x++)for(int z=0;z<300;z++){
                if(maze.open(x,z)&&!MazeLayout.camp(x,z)&&!MazeLayout.gate(x,z))assertTrue(d[x][z]>=0,"seed "+seed+" at "+x+","+z);
                if(MazeLayout.camp(x,z))assertEquals(-1,d[x][z]);
            }
            assertTrue(d[maze.key().x()][maze.key().z()]>=0&&d[maze.key().x()][maze.key().z()]<200);
            assertTrue(maze.chests().contains(maze.key()));
            int[][] open=distances(maze,false,147,0);
            assertTrue(open[147][121]>0&&open[147][121]<300);
            assertFalse(maze.open(0,1));assertFalse(maze.open(299,1));
            for(int[] gate:new int[][]{{119,147},{180,147},{147,119},{147,180}}){
                assertTrue(maze.passable(gate[0],gate[1],false));assertFalse(maze.passable(gate[0],gate[1],true));
            }
            for(MazeLayout.Pos p:maze.chests())assertTrue(maze.open(p.x(),p.z()));
        }
    }
    @Test void allFourExitsAndMarkedKeyRouteWalkable(){
        for(int seed=0;seed<100;seed++){
            MazeLayout maze=new MazeLayout(seed);
            MazeLayout.Pos start=new MazeLayout.Pos(maze.key().x()+1,maze.key().z());
            Set<MazeLayout.Pos> visited=new HashSet<>();
            ArrayDeque<MazeLayout.Pos> q=new ArrayDeque<>();q.add(start);visited.add(start);
            while(!q.isEmpty()){
                MazeLayout.Pos p=q.remove();
                for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                    MazeLayout.Pos n=new MazeLayout.Pos(p.x()+dir[0],p.z()+dir[1]);
                    if(maze.height(n.x(),n.z())>=2&&maze.passable(n.x(),n.z(),true)&&!maze.chest(n.x(),n.z())&&visited.add(n))q.add(n);
                }
            }
            for(MazeLayout.Gate gate:MazeLayout.Gate.values())assertTrue(visited.contains(MazeLayout.approach(gate)),"seed "+seed+" "+gate);
            visited.clear();q.add(start);visited.add(start);
            while(!q.isEmpty()){
                MazeLayout.Pos p=q.remove();
                for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                    MazeLayout.Pos n=new MazeLayout.Pos(p.x()+dir[0],p.z()+dir[1]);
                    if(maze.trail(n.x(),n.z())&&maze.height(n.x(),n.z())>=2&&!maze.chest(n.x(),n.z())&&visited.add(n))q.add(n);
                }
            }
            assertTrue(visited.contains(MazeLayout.approach(MazeLayout.Gate.NORTH)));
        }
    }
    @Test void gateWindowExpiresAndCannotBeExtended(){
        GateWindow w=new GateWindow();MazeLayout.Gate n=MazeLayout.Gate.NORTH;
        assertFalse(w.open(n,true,240));assertTrue(w.open(n,false,200));
        assertFalse(w.isOpen(MazeLayout.Gate.SOUTH,false));
        for(int i=0;i<59;i++)assertFalse(w.tick(false));
        assertEquals(1,w.remaining());assertFalse(w.open(n,false,100));
        assertTrue(w.tick(false));assertFalse(w.isOpen(n,false));
        assertTrue(w.open(n,false,20));assertEquals(20,w.remaining());
        assertTrue(w.tick(true));assertFalse(w.isOpen(n,false));
        assertTrue(w.open(n,false,1));assertTrue(w.tick(false));assertNull(w.active());
    }
    @Test void deterministicAndVariableHeights(){
        MazeLayout a=new MazeLayout(42),b=new MazeLayout(42);Set<Integer> heights=new HashSet<>();
        for(int x=0;x<300;x++)for(int z=0;z<300;z++){assertEquals(a.height(x,z),b.height(x,z));heights.add(a.height(x,z));}
        assertTrue(heights.containsAll(List.of(2,3,4)));assertEquals(a.chests(),b.chests());assertEquals(a.key(),b.key());
    }
    @Test void phasesAndPause(){
        PhaseClock clock=new PhaseClock();
        for(int i=0;i<50;i++)assertEquals(PhaseClock.Event.NONE,clock.second(false));
        assertEquals(300,clock.remaining());
        for(int i=0;i<269;i++)assertEquals(PhaseClock.Event.NONE,clock.second(true));
        assertEquals(PhaseClock.Event.WARNING,clock.second(true));
        for(int i=0;i<29;i++)assertEquals(PhaseClock.Event.NONE,clock.second(true));
        assertEquals(PhaseClock.Event.DUSK,clock.second(true));assertTrue(clock.night());
        for(int i=0;i<239;i++)assertEquals(PhaseClock.Event.NONE,clock.second(true));
        assertEquals(PhaseClock.Event.DAWN,clock.second(true));assertFalse(clock.night());
    }
}
