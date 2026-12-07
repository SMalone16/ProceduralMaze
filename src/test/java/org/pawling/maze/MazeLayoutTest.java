package org.pawling.maze;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MazeLayoutTest {
    @Test void allCorridorsConnectedEvenWithGatesClosed(){
        for(int seed=0;seed<100;seed++){
            MazeLayout maze=new MazeLayout(seed);
            boolean[][] visited=new boolean[50][50];
            ArrayDeque<int[]> queue=new ArrayDeque<>();
            queue.add(new int[]{1,1});visited[1][1]=true;
            while(!queue.isEmpty()){
                int[] p=queue.remove();
                for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                    int x=p[0]+d[0],z=p[1]+d[1];
                    if(maze.passable(x,z,true)&&!MazeLayout.camp(x,z)&&!visited[x][z]){
                        visited[x][z]=true;queue.add(new int[]{x,z});
                    }
                }
            }
            for(int x=0;x<50;x++)for(int z=0;z<50;z++)
                if(maze.passable(x,z,true)&&!MazeLayout.camp(x,z))assertTrue(visited[x][z],seed+" at "+x+","+z);
            assertFalse(maze.open(0,1));assertFalse(maze.open(49,1));
            for(int[] gate:new int[][]{{18,22},{30,22},{22,18},{22,30}}){
                assertTrue(maze.passable(gate[0],gate[1],false));
                assertFalse(maze.passable(gate[0],gate[1],true));
            }
        }
    }
    @Test void deterministic(){
        MazeLayout a=new MazeLayout(42),b=new MazeLayout(42);
        for(int x=0;x<50;x++)for(int z=0;z<50;z++)assertEquals(a.open(x,z),b.open(x,z));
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
