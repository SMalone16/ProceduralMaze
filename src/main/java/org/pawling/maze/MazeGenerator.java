package org.pawling.maze;

import org.bukkit.Material;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.Random;

/** Pure chunk generation; no world access, entities or synchronous bulk edits. */
public final class MazeGenerator extends ChunkGenerator {
    public static final int Y=70;
    private final MazeLayout layout;
    public MazeGenerator(MazeLayout layout){this.layout=layout;}
    @Override public void generateNoise(WorldInfo world,Random random,int cx,int cz,ChunkData data){
        for(int lx=0;lx<16;lx++)for(int lz=0;lz<16;lz++){
            int x=cx*16+lx,z=cz*16+lz;
            if(MazeLayout.apron(x,z)){
                data.setBlock(lx,Y,lz,Material.STONE_BRICKS);
                if(x==132||x==162||z==-12)for(int y=Y+1;y<=Y+5;y++)data.setBlock(lx,y,lz,Material.STONE_BRICKS);
                continue;
            }
            if(x<0||z<0||x>=MazeLayout.SIZE||z>=MazeLayout.SIZE)continue;
            if(MazeLayout.camp(x,z)){
                data.setBlock(lx,Y,lz,villageFloor(x,z));
                for(int y=Y+1;y<=Y+6;y++){
                    Material m=villageBlock(x,z,y-Y);
                    if(m!=Material.AIR)data.setBlock(lx,y,lz,m);
                }
                continue;
            }
            int h=layout.height(x,z);
            data.setBlock(lx,Y,lz,layout.trail(x,z)||MazeLayout.gate(x,z)||MazeLayout.marker(x,z)&&h>0||layout.key().equals(new MazeLayout.Pos(x,z))?Material.GOLD_BLOCK:Material.STONE_BRICKS);
            Material stone=(x*31+z*17)%11==0?Material.MOSSY_STONE_BRICKS:Material.STONE_BRICKS;
            if(h==0||MazeLayout.gate(x,z)){
                for(int y=Y+1;y<=Y+5;y++)data.setBlock(lx,y,lz,MazeLayout.gate(x,z)?(y==Y+5?Material.GLOWSTONE:Material.IRON_BLOCK):stone);
            }else if(z!=0){
                for(int y=Y+h+1;y<=Y+5;y++)data.setBlock(lx,y,lz,layout.chest(x,z)?Material.GLASS:stone);
            }
        }
    }
    private Material villageFloor(int x,int z){
        if(x>=130&&x<=141&&z>=155&&z<=169)return (x%3==0)?Material.WATER:Material.FARMLAND;
        if(Math.abs(x-149)<=2||Math.abs(z-149)<=2)return Material.COBBLESTONE;
        return Material.GRASS_BLOCK;
    }
    private Material villageBlock(int x,int z,int y){
        // Four simple accessible timber cottages, paths, farm and a central well.
        for(int ax:new int[]{126,161})for(int az:new int[]{126,161}){
            if(ax==126&&az==161)continue;
            if(x<ax||x>ax+10||z<az||z>az+10)continue;
            boolean edge=x==ax||x==ax+10||z==az||z==az+10;
            boolean door=z==az&&x>=ax+4&&x<=ax+6&&y<=3;
            if(y==5)return Material.OAK_PLANKS;
            if(edge&&y<=4&&!door)return (x==ax||x==ax+10)&&(z==az||z==az+10)?Material.OAK_LOG:Material.OAK_PLANKS;
        }
        if(x>=146&&x<=152&&z>=146&&z<=152){
            boolean edge=x==146||x==152||z==146||z==152;
            if(y==1&&edge)return Material.COBBLESTONE;
            if(y==1&&!edge)return Material.WATER;
            if(y<=4&&(x==146||x==152)&&(z==146||z==152))return Material.OAK_LOG;
            if(y==5)return Material.OAK_PLANKS;
        }
        if(y==1&&x>=130&&x<=141&&z>=155&&z<=169&&x%3!=0)return Material.WHEAT;
        return Material.AIR;
    }
    @Override public boolean shouldGenerateNoise(){return false;}
    @Override public boolean shouldGenerateSurface(){return false;}
    @Override public boolean shouldGenerateBedrock(){return false;}
    @Override public boolean shouldGenerateCaves(){return false;}
    @Override public boolean shouldGenerateDecorations(){return false;}
    @Override public boolean shouldGenerateMobs(){return false;}
    @Override public boolean shouldGenerateStructures(){return false;}
}
