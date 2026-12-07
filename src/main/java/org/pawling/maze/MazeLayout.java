package org.pawling.maze;

import java.util.*;

/** Pure seeded grid generator. DFS excludes the central camp, so the entire
 *  outside maze remains connected even when the camp gates are closed. */
public final class MazeLayout {
    public static final int SIZE=50;
    private static final int N=16;
    private final boolean[][] open=new boolean[SIZE][SIZE];
    private final boolean[][] seen=new boolean[N][N];
    private final Random random;
    private static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    public MazeLayout(long seed) {
        random=new Random(seed);
        ArrayDeque<int[]> stack=new ArrayDeque<>();
        visit(0,0); stack.push(new int[]{0,0});
        while(!stack.isEmpty()){
            int[] p=stack.peek();
            List<int[]> next=new ArrayList<>();
            for(int[] d:DIR){
                int x=p[0]+d[0], z=p[1]+d[1];
                if(x>=0 && z>=0 && x<N && z<N && !seen[x][z] && !campCell(x,z))
                    next.add(new int[]{x,z});
            }
            if(next.isEmpty()){stack.pop(); continue;}
            int[] q=next.get(random.nextInt(next.size()));
            visit(q[0],q[1]);
            int ax=3*p[0]+1, az=3*p[1]+1;
            if(q[0]!=p[0]){
                int x=3*Math.max(p[0],q[0]); open[x][az]=open[x][az+1]=true;
            } else {
                int z=3*Math.max(p[1],q[1]); open[ax][z]=open[ax+1][z]=true;
            }
            stack.push(q);
        }
        for(int x=19;x<=29;x++) for(int z=19;z<=29;z++) open[x][z]=true;
        for(int x=0;x<SIZE;x++) for(int z=0;z<SIZE;z++) if(gate(x,z))open[x][z]=true;
    }
    private static boolean campCell(int x,int z){return x>=6&&x<=9&&z>=6&&z<=9;}
    private void visit(int x,int z){
        seen[x][z]=true;
        for(int i=1;i<=2;i++) for(int j=1;j<=2;j++)open[3*x+i][3*z+j]=true;
    }
    public static boolean camp(int x,int z){return x>=19&&x<=29&&z>=19&&z<=29;}
    public static boolean gate(int x,int z){
        return ((x==18||x==30)&&(z==22||z==23)) ||
               ((z==18||z==30)&&(x==22||x==23));
    }
    public boolean open(int x,int z){return x>=0&&z>=0&&x<SIZE&&z<SIZE&&open[x][z];}
    public boolean passable(int x,int z,boolean night){return open(x,z)&&(!night||!gate(x,z));}
}
