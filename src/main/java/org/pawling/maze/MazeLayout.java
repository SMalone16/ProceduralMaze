package org.pawling.maze;

import java.util.*;

/** Seeded 300-square maze: 60x60 five-block cells, connected exterior,
 * braided passages and a deliberately bounded route to the key and village. */
public final class MazeLayout {
    public static final int SIZE=300, N=60, CENTER=147;
    public static final int CAMP_MIN=121,CAMP_MAX=178;
    public record Pos(int x,int z){}
    private final byte[][] height=new byte[SIZE][SIZE];
    private final boolean[][] seen=new boolean[N][N];
    private final Set<Pos> chests=new HashSet<>();
    private final Set<Pos> torches=new HashSet<>();
    private final List<Pos> nodes=new ArrayList<>();
    private final Random random;
    private final Pos key;
    private final Set<Pos> trail;
    private static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    public MazeLayout(long seed){
        random=new Random(seed);
        ArrayDeque<Pos> stack=new ArrayDeque<>();
        visit(29,0);stack.push(new Pos(29,0));
        while(!stack.isEmpty()){
            Pos p=stack.peek();List<Pos> next=new ArrayList<>();
            for(int[] d:DIR){
                int x=p.x+d[0],z=p.z+d[1];
                if(validCell(x,z)&&!seen[x][z])next.add(new Pos(x,z));
            }
            if(next.isEmpty()){stack.pop();continue;}
            Pos q=next.get(random.nextInt(next.size()));
            visit(q.x,q.z);connect(p.x,p.z,q.x,q.z);stack.push(q);
        }
        // Extra loops prevent a 300-block maze from becoming a huge dead-end trek.
        for(int x=0;x<N;x++)for(int z=0;z<N;z++)if(validCell(x,z)){
            if(validCell(x+1,z)&&random.nextDouble()<0.32)connect(x,z,x+1,z);
            if(validCell(x,z+1)&&random.nextDouble()<0.32)connect(x,z,x,z+1);
        }
        // A winding but bounded north-to-center route. The key is on this route.
        int x=29;Pos k=null;int keyDepth=7+random.nextInt(10);
        for(int z=0;z<23;z++){
            if(z%3==2){
                int nx=Math.max(26,Math.min(32,x+(random.nextBoolean()?1:-1)));
                if(nx!=x){connect(x,z,nx,z);x=nx;}
            }
            if(z==keyDepth)k=new Pos(5*x+1,5*z+1);
            connect(x,z,x,z+1);
        }
        while(x!=29){int nx=x+(x<29?1:-1);connect(x,23,nx,23);x=nx;}
        key=Objects.requireNonNull(k);chests.add(key);
        chests.add(new Pos(146,1));
        for(int cx=0;cx<N;cx++)for(int cz=0;cz<N;cz++)if(validCell(cx,cz)){
            if(random.nextDouble()<0.045)chests.add(new Pos(5*cx+1,5*cz+1));
            if(random.nextDouble()<0.40)torches.add(new Pos(5*cx+3,5*cz+3));
        }
        torches.add(new Pos(148,3));
        for(int i=CAMP_MIN;i<=CAMP_MAX;i++)for(int j=CAMP_MIN;j<=CAMP_MAX;j++)height[i][j]=4;
        for(int a=119;a<=180;a++)for(int b=119;b<=180;b++)if(gate(a,b))height[a][b]=4;
        for(int a=146;a<=148;a++)height[a][0]=4;
        trail=computeTrail();
    }
    private static boolean validCell(int x,int z){return x>=0&&z>=0&&x<N&&z<N&&!(x>=24&&x<=35&&z>=24&&z<=35);}
    private void visit(int x,int z){
        seen[x][z]=true;int h=2+random.nextInt(3);
        for(int i=1;i<=3;i++)for(int j=1;j<=3;j++)height[5*x+i][5*z+j]=(byte)h;
        nodes.add(new Pos(5*x+2,5*z+2));
    }
    private void connect(int x,int z,int nx,int nz){
        int width=1+random.nextInt(3),h=2+random.nextInt(3);
        int lo=width==3?1:2,hi=width==1?2:3;
        if(x!=nx){int a=5*Math.min(x,nx)+4;
            for(int i=a;i<=a+1;i++)for(int j=lo;j<=hi;j++)height[i][5*z+j]=(byte)Math.max(height[i][5*z+j],h);
        }else{int a=5*Math.min(z,nz)+4;
            for(int j=a;j<=a+1;j++)for(int i=lo;i<=hi;i++)height[5*x+i][j]=(byte)Math.max(height[5*x+i][j],h);
        }
    }
    public static boolean camp(int x,int z){return x>=CAMP_MIN&&x<=CAMP_MAX&&z>=CAMP_MIN&&z<=CAMP_MAX;}
    public static boolean gate(int x,int z){
        return ((x==119||x==120||x==179||x==180)&&z>=146&&z<=148)||
               ((z==119||z==120||z==179||z==180)&&x>=146&&x<=148);
    }
    public enum Gate { NORTH, SOUTH, EAST, WEST }
    public static Gate gateAt(int x,int z){
        if(!gate(x,z))return null;
        if(z==119||z==120)return Gate.NORTH;
        if(z==179||z==180)return Gate.SOUTH;
        return x<=120?Gate.WEST:Gate.EAST;
    }
    public static Pos approach(Gate g){return switch(g){
        case NORTH -> new Pos(147,118); case SOUTH -> new Pos(147,181);
        case WEST -> new Pos(118,147); case EAST -> new Pos(181,147);
    };}
    public static boolean marker(int x,int z){
        for(Gate g:Gate.values()){
            Pos p=approach(g);
            if(Math.abs(x-p.x)<=1&&Math.abs(z-p.z)<=1)return true;
        }
        return false;
    }
    private Set<Pos> computeTrail(){
        // A continuous route from beside the key chest to the north gate,
        // treating chest blocks as solid, and never traversing the locked gates.
        Pos start=new Pos(key.x+1,key.z),goal=approach(Gate.NORTH);
        Map<Pos,Pos> parent=new HashMap<>();
        ArrayDeque<Pos> queue=new ArrayDeque<>();
        queue.add(start);parent.put(start,start);
        while(!queue.isEmpty()){
            Pos p=queue.remove();
            if(p.equals(goal))break;
            for(int[] d:DIR){
                Pos q=new Pos(p.x+d[0],p.z+d[1]);
                if(q.x<0||q.z<0||!passable(q.x,q.z,true)||chests.contains(q)||parent.containsKey(q))continue;
                parent.put(q,p);queue.add(q);
            }
        }
        if(!parent.containsKey(goal))throw new IllegalStateException("No walkable key-to-Glade path");
        Set<Pos> result=new HashSet<>();
        for(Pos p=goal;!p.equals(start);p=parent.get(p))result.add(p);
        result.add(start);return Set.copyOf(result);
    }
    public boolean trail(int x,int z){return trail.contains(new Pos(x,z));}
    public static boolean apron(int x,int z){return x>=132&&x<=162&&z>=-12&&z<0;}
    public static boolean exterior(int x,int z){return x>=80&&x<=219&&z>=-100&&z<0;}
    public int height(int x,int z){return x>=0&&z>=0&&x<SIZE&&z<SIZE?height[x][z]:0;}
    public boolean open(int x,int z){return height(x,z)>0;}
    public boolean passable(int x,int z,boolean closed){return exterior(x,z)||open(x,z)&&(!closed||!gate(x,z));}
    public boolean chest(int x,int z){return chests.contains(new Pos(x,z));}
    public boolean torch(int x,int z){return torches.contains(new Pos(x,z));}
    public Pos key(){return key;}
    public Set<Pos> chests(){return Collections.unmodifiableSet(chests);}
    public List<Pos> nodes(){return Collections.unmodifiableList(nodes);}
}
