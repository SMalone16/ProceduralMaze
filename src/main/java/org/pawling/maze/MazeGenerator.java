package org.pawling.maze;

import org.bukkit.Material;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.Random;

/** Pure chunk generation; no world access, entities or synchronous bulk edits. */
public final class MazeGenerator extends ChunkGenerator {
    public static final int Y=70;
    private volatile MazeLayout layout;
    public void layout(MazeLayout next){layout=next;}
    public MazeGenerator(MazeLayout layout){this.layout=layout;}
    @Override public void generateNoise(WorldInfo world,Random random,int cx,int cz,ChunkData data){
        MazeLayout snapshot=layout;
        for(int lx=0;lx<16;lx++)for(int lz=0;lz<16;lz++){
            int x=cx*16+lx,z=cz*16+lz;
            if(MazeLayout.exterior(x,z)){
                for(int y=Y-7;y<=Y+8;y++){
                    Material material=exteriorBlock(x,y,z);
                    if(material!=Material.AIR)data.setBlock(lx,y,lz,material);
                }
            }else if(x>=0&&z>=0&&x<MazeLayout.SIZE&&z<MazeLayout.SIZE){
                for(int y=Y;y<=Y+6;y++){
                    Material material=mazeBlock(snapshot,x,y,z);
                    if(material!=Material.AIR)data.setBlock(lx,y,lz,material);
                }
            }
        }
    }
    public Material mazeBlock(MazeLayout map,int x,int y,int z){
        if(MazeLayout.camp(x,z))return y==Y?villageFloor(x,z):villageBlock(x,z,y-Y);
        int h=map.height(x,z);
        if(y==Y)return MazeLayout.gate(x,z)?Material.GOLD_BLOCK:Material.STONE_BRICKS;
        if(y>Y+5)return Material.AIR;
        if(MazeLayout.gate(x,z))return y==Y+5?Material.GLOWSTONE:Material.IRON_BLOCK;
        Material stone=(x*31+z*17)%11==0?Material.MOSSY_STONE_BRICKS:Material.STONE_BRICKS;
        if(h==0)return stone;
        if(z!=0&&y>Y+h)return map.chest(x,z)?Material.GLASS:stone;
        return Material.AIR;
    }
    private Material exteriorBlock(int x,int y,int z){
        boolean rim=x==80||x==219||z==-100;
        if(y==Y-7)return Material.BEDROCK;
        if(rim&&y<=Y+5)return Material.BEDROCK;
        if(z>=-2&&y>=Y+1&&y<=Y+4&&!(x>=146&&x<=148))return Material.STONE_BRICKS;
        if(y<Y){
            if(y==Y-1)return Material.DIRT;
            long n=Math.floorMod((x*73856093L ^ z*19349663L ^ y*83492791L),1000);
            if(n<3)return Material.DIAMOND_ORE;
            if(n<5)return Material.EMERALD_ORE;
            if(n<7)return Material.ANCIENT_DEBRIS;
            if(n<17)return Material.GOLD_ORE;
            if(n<32)return Material.LAPIS_ORE;
            if(n<52)return Material.REDSTONE_ORE;
            if(n<95)return Material.IRON_ORE;
            if(n<145)return Material.COAL_ORE;
            if(n<190)return Material.COPPER_ORE;
            return Material.STONE;
        }
        if(MazeLayout.apron(x,z))return y==Y?Material.STONE_BRICKS:Material.AIR;
        if(x>=100&&x<=119&&z>=-35&&z<=-24){
            if(y==Y)return x%4==0?Material.WATER:Material.FARMLAND;
            if(y==Y+1&&x%4!=0)return Material.WHEAT;
        }
        if(x>=175&&x<=184&&z>=-36&&z<=-28&&y==Y)return Material.WATER;
        if(y==Y){
            if((x>=141&&x<=153&&z>=-25)||(z>=-20&&z<=-18))return Material.COBBLESTONE;
            return Material.GRASS_BLOCK;
        }
        if(y==Y+1&&z==-20&&(x==138||x==156))return Material.CRAFTING_TABLE;
        if(y==Y+1&&z==-21&&(x==138||x==156))return Material.FURNACE;
        if(y==Y+1&&z==-22&&(x==138||x==156))return Material.TORCH;
        // Surface starter stone and coal, and a renewable grove with room to replant.
        if(x>=185&&x<=204&&z>=-65&&z<=-50&&y<=Y+3&&Math.floorMod(x*31+z*17+y,4)!=0)
            return Math.floorMod(x*13+z*7+y,9)==0?Material.COAL_ORE:Material.STONE;
        if(z<=-43&&z>=-93){
            int tx=88+Math.floorDiv(x-88+4,9)*9,tz=-88+Math.floorDiv(z+88+4,9)*9;
            if(tx>=88&&tx<=211&&tz<=-43&&tz>=-93&&!(tx>=181&&tx<=208&&tz>=-69&&tz<=-46)){
                int dx=Math.abs(x-tx),dz=Math.abs(z-tz),h=y-Y;
                if(dx==0&&dz==0&&h<=4)return Material.OAK_LOG;
                if(dx<=2&&dz<=2&&h>=3&&h<=5&&(dx+dz<4||h==4))return Material.OAK_LEAVES;
            }
        }
        return Material.AIR;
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
