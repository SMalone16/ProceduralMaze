package org.pawling.maze;

import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class ProceduralMaze extends JavaPlugin implements Listener {
    private static final String WORLD="procedural_maze";
    private static final int Y=70;
    private final PhaseClock clock=new PhaseClock();
    private final Set<UUID> survivors=new HashSet<>();
    private final Map<UUID,Integer> points=new HashMap<>();
    private final Map<UUID,Long> foodCooldown=new HashMap<>();
    private World arena;
    private MazeLayout layout;
    private boolean ready, building;
    private Wolf hunter;
    private BukkitTask buildTask;
    private int seconds;

    @Override public void onEnable(){
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this,this);
        if(getConfig().getBoolean("owned")){
            if(!new File(getServer().getWorldContainer(),WORLD).isDirectory()){
                getLogger().severe("Maze world missing; restore it with its config or remove the plugin. Refusing automatic replacement.");
            }else prepare();
        }
        getServer().getScheduler().runTaskTimer(this,this::second,20L,20L);
    }
    @Override public void onDisable(){
        if(buildTask!=null)buildTask.cancel();
        removeHunter();
        if(arena!=null)for(Player p:new ArrayList<>(arena.getPlayers()))p.teleport(mainSpawn());
    }
    private boolean in(World w){return w!=null&&w.getName().equals(WORLD)&&getConfig().getBoolean("owned");}
    private boolean in(Entity e){return in(e.getWorld());}
    private boolean camp(Location l){return MazeLayout.camp(l.getBlockX(),l.getBlockZ());}
    private boolean playing(Player p){return p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE;}
    private Location safe(){return new Location(arena,24.5,Y+1,24.5);}
    private Location mainSpawn(){
        return getServer().getWorlds().stream().filter(w->!w.getName().equals(WORLD)&&w.getEnvironment()==World.Environment.NORMAL)
                .findFirst().orElseThrow().getSpawnLocation();
    }
    private void prepare(){
        if(ready||building||arena!=null)return;
        File folder=new File(getServer().getWorldContainer(),WORLD);
        boolean owned=getConfig().getBoolean("owned");
        if(!owned&&(folder.exists()||Bukkit.getWorld(WORLD)!=null)){
            getLogger().severe("World name already in use; refusing to modify it.");return;
        }
        if(owned&&!folder.isDirectory())return;
        if(!owned){
            getConfig().set("seed",new Random().nextLong());
            getConfig().set("owned",true);saveConfig();
        }
        arena=Bukkit.createWorld(new WorldCreator(WORLD).type(WorldType.FLAT).generateStructures(false));
        if(arena==null){getLogger().severe("Maze world creation failed.");return;}
        layout=new MazeLayout(getConfig().getLong("seed"));
        arena.setGameRule(GameRule.DO_DAYLIGHT_CYCLE,false);
        arena.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        arena.setGameRule(GameRule.DO_WEATHER_CYCLE,false);
        arena.setGameRule(GameRule.DO_FIRE_TICK,false);
        arena.setGameRule(GameRule.MOB_GRIEFING,false);
        arena.setGameRule(GameRule.KEEP_INVENTORY,true);
        arena.setStorm(false);arena.setThundering(false);arena.setPVP(false);arena.setDifficulty(Difficulty.NORMAL);
        arena.setTime(1000);arena.setSpawnLocation(24,Y+1,24);
        for(Wolf wolf:arena.getEntitiesByClass(Wolf.class))
            if(wolf.getScoreboardTags().contains("procedural_maze_hunter"))wolf.remove();
        if(getConfig().getBoolean("built")){
            ready=true;gates(false);
        }else build();
    }
    private void build(){
        building=true;
        // At most 50 columns (250 block writes) per tick; no async Bukkit access.
        buildTask=getServer().getScheduler().runTaskTimer(this,new Runnable(){
            int cursor;
            @Override public void run(){
                for(int n=0;n<50&&cursor<MazeLayout.SIZE*MazeLayout.SIZE;n++,cursor++){
                    int x=cursor/MazeLayout.SIZE,z=cursor%MazeLayout.SIZE;
                    boolean open=layout.open(x,z);
                    Material floor=MazeLayout.camp(x,z)&&(x%4==0&&z%4==0)?Material.GLOWSTONE:Material.STONE_BRICKS;
                    set(x,Y,z,floor);
                    for(int y=Y+1;y<=Y+3;y++){
                        Material m=open?Material.AIR:y==Y+3&&((x+z)%3==0)?Material.OAK_LEAVES:Material.MOSSY_COBBLESTONE;
                        set(x,y,z,m);
                    }
                    set(x,Y+4,z,Material.GLASS);
                }
                if(cursor>=MazeLayout.SIZE*MazeLayout.SIZE){
                    set(24,Y+1,26,Material.HAY_BLOCK);
                    arena.save();getConfig().set("built",true);saveConfig();
                    building=false;ready=true;buildTask.cancel();buildTask=null;
                    getLogger().info("The Valley is ready.");
                }
            }
        },1L,1L);
    }
    private void set(int x,int y,int z,Material m){
        Block b=arena.getBlockAt(x,y,z);
        if(m==Material.OAK_LEAVES){
            Leaves data=(Leaves)m.createBlockData();data.setPersistent(true);b.setBlockData(data,false);
        }else b.setType(m,false);
    }
    private void gates(boolean closed){
        // Move players standing in the threshold to camp before placing walls.
        if(closed)for(Player p:arena.getPlayers()){
            Location l=p.getLocation();
            for(int x=l.getBlockX()-1;x<=l.getBlockX()+1;x++)
                for(int z=l.getBlockZ()-1;z<=l.getBlockZ()+1;z++)
                    if(MazeLayout.gate(x,z)&&Math.abs(l.getX()-(x+0.5))<0.9&&Math.abs(l.getZ()-(z+0.5))<0.9){
                        // Move via respawn-safe teleport; permit only this internal case.
                        internalTeleport.add(p.getUniqueId());
                        try{p.teleport(safe());}finally{internalTeleport.remove(p.getUniqueId());}
                    }
        }
        for(int x=18;x<=30;x++)for(int z=18;z<=30;z++)if(MazeLayout.gate(x,z))
            for(int y=Y+1;y<=Y+3;y++)set(x,y,z,closed?Material.MOSSY_COBBLESTONE:Material.AIR);
        for(Player p:arena.getPlayers())p.playSound(p.getLocation(),Sound.BLOCK_PISTON_EXTEND,0.7f,closed?0.7f:1.4f);
    }
    private final Set<UUID> internalTeleport=new HashSet<>();
    private void announce(String message){
        for(Player p:arena.getPlayers())p.sendMessage(ChatColor.GOLD+"[Valley] "+ChatColor.WHITE+message);
    }
    private List<Player> exposed(){
        return arena.getPlayers().stream().filter(p->playing(p)&&!p.isDead()&&!camp(p.getLocation())).toList();
    }
    private void second(){
        if(!ready)return;
        List<Player> players=arena.getPlayers();
        PhaseClock.Event event=clock.second(!players.isEmpty());
        if(event==PhaseClock.Event.WARNING)announce("30 seconds until the gates close! Return to camp.");
        if(event==PhaseClock.Event.DUSK){
            gates(true);survivors.clear();
            for(Player p:exposed())survivors.add(p.getUniqueId());
            announce("Night has fallen. Survive until dawn!");
        }
        if(event==PhaseClock.Event.DAWN){
            removeHunter();gates(false);
            for(Player p:exposed())if(survivors.contains(p.getUniqueId())){
                int score=points.merge(p.getUniqueId(),1,Integer::sum);
                p.sendMessage(ChatColor.GREEN+"You survived the night! Session points: "+score);
            }
            survivors.clear();announce("Dawn! The gates are open.");
        }
        if(players.isEmpty()){removeHunter();return;}
        arena.setTime(clock.night()?13000L+(PhaseClock.NIGHT-clock.remaining())*40L:
                1000L+(PhaseClock.DAY-clock.remaining())*38L);
        if(clock.night()) {
            if(++seconds%2==0||event==PhaseClock.Event.DUSK)hunt();
        }else removeHunter();
    }
    private void removeHunter(){if(hunter!=null){hunter.remove();hunter=null;}}
    private void hunt(){
        List<Player> candidates=exposed();
        if(candidates.isEmpty()){removeHunter();return;}
        if(hunter==null||!hunter.isValid()||camp(hunter.getLocation())||!layout.passable(hunter.getLocation().getBlockX(),hunter.getLocation().getBlockZ(),true)){
            removeHunter();
            Player target=candidates.getFirst();
            Location spawn=null;
            double best=Double.MAX_VALUE;
            for(int x=1;x<48;x+=3)for(int z=1;z<48;z+=3){
                if(!layout.passable(x,z,true)||MazeLayout.camp(x,z))continue;
                Location l=new Location(arena,x+0.5,Y+1,z+0.5);
                double nearest=candidates.stream().mapToDouble(p->p.getLocation().distanceSquared(l)).min().orElse(0);
                if(nearest<64)continue;
                double d=Math.abs(l.distanceSquared(target.getLocation())-144);
                if(d<best){best=d;spawn=l;}
            }
            if(spawn==null)return;
            hunter=arena.spawn(spawn,Wolf.class,w->{
                w.setCustomName("The Beast");w.setCustomNameVisible(true);
                w.setInvulnerable(true);w.setPersistent(false);
                w.setRemoveWhenFarAway(false);w.addScoreboardTag("procedural_maze_hunter");
                if(w.getAttribute(Attribute.MOVEMENT_SPEED)!=null)
                    w.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.32);
                w.setAngry(true);
            });
        }
        Location origin=hunter.getLocation();
        Player target=candidates.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(origin))).orElseThrow();
        if(hunter.getTarget()!=target)hunter.setTarget(target);
    }

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!(sender instanceof Player p)){sender.sendMessage("Player command.");return true;}
        if(args.length!=1)return false;
        switch(args[0].toLowerCase(Locale.ROOT)){
            case "join" -> {
                if(in(p)){p.sendMessage("You are already in the Valley. /maze status");return true;}
                if(!playing(p)){p.sendMessage("Use Survival or Adventure mode first.");return true;}
                if(!ready){prepare();p.sendMessage(building?"Preparing the maze. Try /maze join again shortly.":"Maze unavailable; ask the teacher.");return true;}
                if(p.teleport(safe()))p.sendMessage(ChatColor.GREEN+"Welcome to the Valley! Right-click the hay bale for food. /maze status");
            }
            case "leave" -> {if(in(p)){survivors.remove(p.getUniqueId());p.teleport(mainSpawn());}else p.sendMessage("You are not in the Valley.");}
            case "status" -> p.sendMessage((ready?(clock.night()?"Night":"Day")+" — "+clock.remaining()/60+":"+String.format("%02d",clock.remaining()%60):"Maze not ready")+" | Session points: "+points.getOrDefault(p.getUniqueId(),0));
            default -> {return false;}
        }
        return true;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){
        Location to=e.getTo();
        if(to==null)return;
        if(in(to.getWorld())){
            if(internalTeleport.contains(e.getPlayer().getUniqueId()))return;
            if(!ready||!playing(e.getPlayer())||in(e.getPlayer())||!camp(to)||to.getBlockY()!=Y+1||
                !layout.open(to.getBlockX(),to.getBlockZ()))e.setCancelled(true);
        }else if(in(e.getPlayer()))survivors.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(e instanceof PlayerTeleportEvent||!in(e.getPlayer())||e.getTo()==null)return;
        Location t=e.getTo(),f=e.getFrom();
        if(t.getBlockX()==f.getBlockX()&&t.getBlockZ()==f.getBlockZ()&&t.getBlockY()==f.getBlockY())return;
        if(!ready||!layout.passable(t.getBlockX(),t.getBlockZ(),clock.night())||
                t.getY()<Y+0.99||t.getY()>Y+3.0||
                (clock.night()&&camp(f)!=camp(t)))e.setCancelled(true);
    }
    @EventHandler public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(in(p)){
            if(!ready||!playing(p)){p.teleport(mainSpawn());return;}
            internalTeleport.add(p.getUniqueId());
            try{p.teleport(safe());}finally{internalTeleport.remove(p.getUniqueId());}
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e){survivors.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void worldChange(PlayerChangedWorldEvent e){
        if(in(e.getFrom()))survivors.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler public void mode(PlayerGameModeChangeEvent e){
        if(in(e.getPlayer())&&e.getNewGameMode()!=GameMode.SURVIVAL&&e.getNewGameMode()!=GameMode.ADVENTURE)e.setCancelled(true);
    }
    @EventHandler public void death(PlayerDeathEvent e){
        if(!in(e.getEntity()))return;
        survivors.remove(e.getEntity().getUniqueId());
        e.setKeepInventory(true);e.getDrops().clear();e.setKeepLevel(true);e.setDroppedExp(0);
    }
    @EventHandler public void respawn(PlayerRespawnEvent e){
        if(in(e.getPlayer()))e.setRespawnLocation(ready?safe():mainSpawn());
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void damage(EntityDamageEvent e){
        if(!in(e.getEntity()))return;
        if(e.getEntity()==hunter){e.setCancelled(true);return;}
        if(!(e.getEntity() instanceof Player p))return;
        if(camp(p.getLocation())){e.setCancelled(true);return;}
        if(e instanceof EntityDamageByEntityEvent by&&by.getDamager()==hunter&&clock.night()){
            e.setDamage(10);return;
        }
        if(e.getCause()!=EntityDamageEvent.DamageCause.STARVATION)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void target(EntityTargetLivingEntityEvent e){
        if(e.getEntity()==hunter&&e.getTarget()!=null&&(!(e.getTarget() instanceof Player p)||
                !clock.night()||camp(p.getLocation())||!playing(p)))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void consume(PlayerItemConsumeEvent e){if(in(e.getPlayer())&&!camp(e.getPlayer().getLocation()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent e){
        Player p=e.getPlayer();if(!in(p))return;
        // Cancel all block and item interactions except normal eating in camp.
        if(e.getAction()==Action.RIGHT_CLICK_AIR&&camp(p.getLocation())&&e.getItem()!=null&&e.getItem().getType().isEdible())return;
        e.setCancelled(true);
        Block b=e.getClickedBlock();
        if(ready&&e.getHand()==EquipmentSlot.HAND&&e.getAction()==Action.RIGHT_CLICK_BLOCK&&
           camp(p.getLocation())&&b!=null&&b.getX()==24&&b.getY()==Y+1&&b.getZ()==26){
            long now=System.currentTimeMillis(),until=foodCooldown.getOrDefault(p.getUniqueId(),0L);
            if(now<until){p.sendMessage("Supply station cooldown: "+((until-now+999)/1000)+"s");return;}
            p.setFoodLevel(20);p.setSaturation(5);foodCooldown.put(p.getUniqueId(),now+15000);
            p.sendMessage(ChatColor.GREEN+"Supply job completed. Hunger restored.");
        }
    }
    @EventHandler public void breakBlock(BlockBreakEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void place(BlockPlaceEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void bucketFill(PlayerBucketFillEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void bucketEmpty(PlayerBucketEmptyEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void drop(PlayerDropItemEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void pickup(EntityPickupItemEvent e){if(in(e.getEntity()))e.setCancelled(true);}
    @EventHandler public void entityInteract(PlayerInteractEntityEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void armorStand(PlayerArmorStandManipulateEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void explosion(EntityExplodeEvent e){if(in(e.getLocation().getWorld()))e.setCancelled(true);}
    @EventHandler public void blockExplosion(BlockExplodeEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void piston(BlockPistonExtendEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void retract(BlockPistonRetractEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void burn(BlockBurnEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void ignite(BlockIgniteEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void changeBlock(EntityChangeBlockEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler public void spawn(CreatureSpawnEvent e){if(in(e.getLocation().getWorld())&&e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.CUSTOM)e.setCancelled(true);}
}
