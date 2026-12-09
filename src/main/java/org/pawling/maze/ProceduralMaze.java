package org.pawling.maze;

import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Damageable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ProceduralMaze extends JavaPlugin implements Listener {
    private static final String WORLD="procedural_maze_v2", TAG="procedural_maze_beast_v2";
    private static final int Y=MazeGenerator.Y;
    private final PhaseClock clock=new PhaseClock();
    private final Random random=new Random();
    private final Set<UUID> transfer=new HashSet<>();
    private final Map<UUID,BossBar> bars=new HashMap<>();
    private final List<Wolf> beasts=new ArrayList<>();
    private final Set<UUID> survivors=new HashSet<>();
    private final Set<MazeLayout.Pos> villageChests=Set.of(new MazeLayout.Pos(129,129),new MazeLayout.Pos(132,130),
        new MazeLayout.Pos(164,130),new MazeLayout.Pos(168,130),new MazeLayout.Pos(164,165),
        new MazeLayout.Pos(168,165),new MazeLayout.Pos(143,143),new MazeLayout.Pos(156,155));
    private World arena,main;
    private MazeLayout layout;
    private NamespacedKey chunkKey,itemKey,modeKey;
    private boolean ready;
    private final GateWindow window=new GateWindow();
    private int nightBudget,spawned,seconds;
    private long seed;

    @Override public void onEnable(){
        saveDefaultConfig();
        main=Bukkit.getWorlds().stream().filter(w->w.getEnvironment()==World.Environment.NORMAL&&!w.getName().startsWith("procedural_maze")).findFirst().orElseThrow();
        chunkKey=new NamespacedKey(this,"maze_v2_initialized");
        itemKey=new NamespacedKey(this,"valley_key");
        modeKey=new NamespacedKey(this,"previous_mode");
        File dir=new File(getServer().getWorldContainer(),WORLD);
        boolean owned=getConfig().getBoolean("v2.owned");
        if(!owned&&(dir.exists()||Bukkit.getWorld(WORLD)!=null)){
            getLogger().severe("Refusing to modify an existing unowned maze world.");getServer().getPluginManager().disablePlugin(this);return;
        }
        if(owned&&!dir.isDirectory()){
            getLogger().severe("Maze world missing; restore world/config together.");getServer().getPluginManager().disablePlugin(this);return;
        }
        if(!owned){getConfig().set("v2.seed",random.nextLong());getConfig().set("v2.owned",true);saveConfig();}
        seed=getConfig().getLong("v2.seed");layout=new MazeLayout(seed); // legacy permanent unlock flag is intentionally ignored
        arena=Bukkit.createWorld(new WorldCreator(WORLD).generator(new MazeGenerator(layout)).generateStructures(false));
        if(arena==null){getLogger().severe("Maze world creation failed.");getServer().getPluginManager().disablePlugin(this);return;}
        arena.setGameRule(GameRule.DO_DAYLIGHT_CYCLE,false);
        arena.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        arena.setGameRule(GameRule.DO_WEATHER_CYCLE,false);
        arena.setGameRule(GameRule.DO_FIRE_TICK,false);
        arena.setGameRule(GameRule.MOB_GRIEFING,false);
        arena.setGameRule(GameRule.KEEP_INVENTORY,true);
        arena.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN,true);
        arena.setPVP(false);arena.setDifficulty(Difficulty.NORMAL);arena.setStorm(false);arena.setThundering(false);
        arena.setTime(0);arena.setSpawnLocation(147,Y+1,-7);
        getServer().getPluginManager().registerEvents(this,this);
        for(Chunk c:arena.getLoadedChunks())init(c);
        ready=true;
        for(Player p:Bukkit.getOnlinePlayers())enter(p);
        Bukkit.getScheduler().runTaskTimer(this,this::second,20L,20L);
        getLogger().info("Procedural Maze v2 ready; original worlds are unchanged.");
    }
    @Override public void onDisable(){
        ready=false;removeBeasts();
        for(BossBar b:bars.values())b.removeAll();bars.clear();
        if(arena!=null&&main!=null)for(Player p:new ArrayList<>(arena.getPlayers())){
            stripKey(p);restoreMode(p);moveTo(p,main.getSpawnLocation());
        }
    }
    private boolean in(World w){return arena!=null&&arena.equals(w);}
    private boolean in(Entity e){return in(e.getWorld());}
    private boolean camp(Location l){return MazeLayout.camp(l.getBlockX(),l.getBlockZ());}
    private boolean gateOpen(int x,int z){return window.isOpen(MazeLayout.gateAt(x,z),clock.night());}
    private boolean anyOpen(){return window.active()!=null&&!clock.night();}
    private Location start(){return new Location(arena,147.5,Y+1,-7.5,0,0);}
    private void moveTo(Player p,Location to){
        transfer.add(p.getUniqueId());try{p.teleport(to);}finally{transfer.remove(p.getUniqueId());}
    }
    private void adventure(Player p){
        if(!p.getPersistentDataContainer().has(modeKey,PersistentDataType.STRING))
            p.getPersistentDataContainer().set(modeKey,PersistentDataType.STRING,p.getGameMode().name());
        transfer.add(p.getUniqueId());try{p.setGameMode(GameMode.ADVENTURE);p.setFlying(false);p.setAllowFlight(false);}finally{transfer.remove(p.getUniqueId());}
    }
    private void restoreMode(Player p){
        String old=p.getPersistentDataContainer().get(modeKey,PersistentDataType.STRING);
        if(old==null)return;
        transfer.add(p.getUniqueId());try{p.setGameMode(GameMode.valueOf(old));}finally{transfer.remove(p.getUniqueId());}
        p.getPersistentDataContainer().remove(modeKey);
    }
    private void enter(Player p){
        if(!ready||!p.isOnline()||p.isDead())return;
        adventure(p);
        if(!in(p)||!legal(p.getLocation()))moveTo(p,start());
        renameKeys(p.getInventory());
        p.sendTitle(ChatColor.GOLD+"THE GLADE",ChatColor.YELLOW+"Find the key before nightfall!",10,85,15);
        p.sendMessage(ChatColor.GOLD+"[Glade] "+ChatColor.WHITE+"Find the ONE key in a chest. Follow the gold floor trail to the glowing iron exit; right-click it while holding the key. It opens for 60 seconds or until nightfall. Others can follow while open.");
        p.sendMessage(ChatColor.GRAY+(clock.night()?"It is night. Survive until dawn to enter the Glade.":"Daylight remaining: "+timeLeft()+"."));
        objective(p);
    }
    private String timeLeft(){return String.format(Locale.ROOT,"%d:%02d",clock.remaining()/60,clock.remaining()%60);}
    private void objective(Player p){
        boolean safe=camp(p.getLocation());
        String task=clock.night()?(safe?"Safe in the Glade":"Survive until dawn"):
            (safe?"Safe in the Glade":anyOpen()?"Exit open: "+window.remaining()+"s":holdsKey(p)?"Follow gold trail to iron exit":"Find the ONE key in a chest");
        p.sendActionBar(Component.text(task+"  |  "+(clock.night()?"Dawn in ":"Nightfall in ")+timeLeft(),
            safe?NamedTextColor.GREEN:clock.night()||clock.remaining()<=30?NamedTextColor.RED:NamedTextColor.GOLD));
    }
    private boolean legal(Location l){
        int x=l.getBlockX(),z=l.getBlockZ();
        if(!layout.passable(x,z,false)||MazeLayout.gate(x,z)&&!gateOpen(x,z)||l.getY()<Y+0.99)return false;
        if(camp(l))return l.getY()<=Y+6;
        if(MazeLayout.apron(x,z))return l.getY()<=Y+3;
        return l.getY()<=Y+layout.height(x,z)-0.75;
    }
    private void announce(String message){for(Player p:arena.getPlayers())p.sendMessage(ChatColor.GOLD+"[Glade] "+ChatColor.WHITE+message);}
    private void title(String title,String subtitle){for(Player p:arena.getPlayers())p.sendTitle(title,subtitle,5,55,10);}
    private void set(int x,int y,int z,Material m){arena.getBlockAt(x,y,z).setType(m,false);}
    private void init(Chunk c){
        if(!in(c.getWorld()))return;
        boolean first=!c.getPersistentDataContainer().has(chunkKey,PersistentDataType.BYTE);
        int x0=c.getX()*16,z0=c.getZ()*16;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            if(MazeLayout.gate(x,z)){
                set(x,Y,z,Material.GOLD_BLOCK);set(x,Y+5,z,Material.GLOWSTONE);
                for(int y=Y+1;y<=Y+4;y++)set(x,y,z,gateOpen(x,z)?Material.AIR:Material.IRON_BLOCK);
            }else if(layout.trail(x,z)||MazeLayout.marker(x,z)&&layout.open(x,z)){
                set(x,Y,z,Material.GOLD_BLOCK);
                // Light the route by replacing the existing stone ceiling, not narrowing the passage.
                if(!layout.chest(x,z)&&layout.height(x,z)>0&&(x+z)%4==0)
                    set(x,Y+layout.height(x,z)+1,z,Material.GLOWSTONE);
            }
            MazeLayout.Pos pos=new MazeLayout.Pos(x,z);
            if(!first){
                if((layout.chest(x,z)||villageChests.contains(pos))&&arena.getBlockAt(x,Y+1,z).getState() instanceof Chest chest){
                    if(pos.equals(layout.key())&&!Objects.equals(chest.getCustomName(),ChatColor.GOLD+"The Glade Key")){
                        chest.setCustomName(ChatColor.GOLD+"The Glade Key");chest.update();
                    }
                    refreshLoot(chest.getBlockInventory());
                }
                continue;
            }
            if(layout.chest(x,z)||villageChests.contains(pos))placeChest(pos);
            else if(layout.torch(x,z)||MazeLayout.camp(x,z)&&((x==144||x==154)&&z%8==0||(z==144||z==154)&&x%8==0)
                    ||MazeLayout.apron(x,z)&&(x==136||x==158)&&z==-6){
                if(arena.getBlockAt(x,Y+1,z).getType()==Material.AIR)set(x,Y+1,z,Material.TORCH);
            }
        }
        if(first)c.getPersistentDataContainer().set(chunkKey,PersistentDataType.BYTE,(byte)1);
        for(Entity e:c.getEntities())if(e instanceof Wolf w&&w.getScoreboardTags().contains(TAG)&&!beasts.contains(w))w.remove();
    }
    @EventHandler public void chunk(ChunkLoadEvent e){if(in(e.getWorld()))init(e.getChunk());}
    private ItemStack keyItem(){
        ItemStack key=new ItemStack(Material.TRIPWIRE_HOOK);ItemMeta meta=key.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD+"Glade Key");
        meta.setLore(List.of(ChatColor.GRAY+"Follow gold blocks; right-click an iron Glade exit."));
        meta.getPersistentDataContainer().set(itemKey,PersistentDataType.BYTE,(byte)1);
        key.setItemMeta(meta);return key;
    }
    private boolean isKey(ItemStack item){return item!=null&&item.hasItemMeta()&&item.getItemMeta().getPersistentDataContainer().has(itemKey,PersistentDataType.BYTE);}
    // Keep the old PDC key identifier so existing saved keys still work.
    private void renameKeys(Inventory inv){
        for(int slot=0;slot<inv.getSize();slot++){
            ItemStack item=inv.getItem(slot);
            if(isKey(item)&&!Objects.equals(item.getItemMeta().getDisplayName(),ChatColor.GOLD+"Glade Key")){
                ItemMeta meta=item.getItemMeta();meta.setDisplayName(ChatColor.GOLD+"Glade Key");
                meta.setLore(List.of(ChatColor.GRAY+"Follow gold blocks; right-click an iron Glade exit."));
                item.setItemMeta(meta);inv.setItem(slot,item);
            }
        }
    }
    // A maze loot shield has half the normal maximum durability, not merely
    // pre-existing damage. This also upgrades shields in old supply chests.
    private ItemStack halfShield(ItemStack item){
        if(item==null||item.getType()!=Material.SHIELD||!(item.getItemMeta() instanceof Damageable meta))return item;
        int normal=Material.SHIELD.getMaxDurability();
        int limit=normal/2;
        if(meta.hasMaxDamage()&&meta.getMaxDamage()==limit)return item;
        int previousMax=meta.hasMaxDamage()?meta.getMaxDamage():normal;
        int damage=(int)Math.round((double)meta.getDamage()*limit/Math.max(1,previousMax));
        meta.setMaxDamage(limit);meta.setDamage(Math.min(limit-1,Math.max(0,damage)));
        item.setItemMeta(meta);return item;
    }
    private void refreshLoot(Inventory inv){
        renameKeys(inv);
        for(int slot=0;slot<inv.getSize();slot++){
            ItemStack item=inv.getItem(slot);
            if(item!=null&&item.getType()==Material.SHIELD&&item.getItemMeta() instanceof Damageable meta&&
                (!meta.hasMaxDamage()||meta.getMaxDamage()!=Material.SHIELD.getMaxDurability()/2)){
                inv.setItem(slot,halfShield(item));
            }
        }
    }
    private void placeChest(MazeLayout.Pos pos){
        set(pos.x(),Y+1,pos.z(),Material.CHEST);
        if(arena.getBlockAt(pos.x(),Y+1,pos.z()).getState() instanceof Chest chest){
            if(pos.equals(layout.key())){
                chest.setCustomName(ChatColor.GOLD+"The Glade Key");chest.update();
                if(arena.getPlayers().stream().noneMatch(this::holdsKey))chest.getBlockInventory().setItem(13,keyItem());
            }else{
                chest.setCustomName(MazeLayout.camp(pos.x(),pos.z())?"Village supplies":"Lost supplies");chest.update();
                fill(chest,pos);
            }
        }
    }
    private void fill(Chest chest,MazeLayout.Pos pos){
        Inventory inv=chest.getBlockInventory();
        boolean village=MazeLayout.camp(pos.x(),pos.z());
        Material[] foods={Material.BREAD,Material.COOKED_BEEF,Material.COOKED_CHICKEN,Material.APPLE,Material.CARROT,Material.BAKED_POTATO};
        Material[] gear={Material.WOODEN_SWORD,Material.STONE_SWORD,Material.IRON_SWORD,Material.STONE_AXE,
            Material.IRON_AXE,Material.BOW,Material.SHIELD,Material.LEATHER_CHESTPLATE,Material.IRON_HELMET,
            Material.STONE_PICKAXE,Material.IRON_PICKAXE};
        inv.setItem(2,new ItemStack(foods[random.nextInt(foods.length)],village?8:2+random.nextInt(4)));
        inv.setItem(11,new ItemStack(foods[random.nextInt(foods.length)],village?6:1+random.nextInt(3)));
        if(village||random.nextDouble()<0.8){
            Material g=gear[random.nextInt(gear.length)];inv.setItem(15,halfShield(new ItemStack(g)));
            if(g==Material.BOW)inv.setItem(16,new ItemStack(Material.ARROW,12));
        }
        if(village||pos.equals(new MazeLayout.Pos(146,1))||random.nextDouble()<0.38)inv.setItem(22,new ItemStack(Material.CLOCK));
        if(village){inv.setItem(6,new ItemStack(Material.IRON_SWORD));inv.setItem(7,new ItemStack(Material.ARROW,16));inv.setItem(8,new ItemStack(Material.GOLDEN_APPLE));}
    }
    private void refillLoaded(){
        for(Chunk c:arena.getLoadedChunks()){
            int x0=c.getX()*16,z0=c.getZ()*16;
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
                MazeLayout.Pos pos=new MazeLayout.Pos(x,z);
                if(pos.equals(layout.key())||(!layout.chest(x,z)&&!villageChests.contains(pos)))continue;
                if(arena.getBlockAt(x,Y+1,z).getState() instanceof Chest chest&&chest.getBlockInventory().isEmpty())fill(chest,pos);
            }
        }
    }
    private void stripKey(Player p){
        for(int i=0;i<p.getInventory().getSize();i++)if(isKey(p.getInventory().getItem(i)))p.getInventory().setItem(i,null);
        if(isKey(p.getItemOnCursor()))p.setItemOnCursor(null);
    }
    private boolean holdsKey(Player p){
        if(isKey(p.getItemOnCursor()))return true;
        for(ItemStack i:p.getInventory().getContents())if(isKey(i))return true;
        return false;
    }
    private void recoverKey(){
        if(arena.getPlayers().stream().anyMatch(this::holdsKey))return;
        MazeLayout.Pos k=layout.key();
        if(arena.isChunkLoaded(k.x()>>4,k.z()>>4)&&arena.getBlockAt(k.x(),Y+1,k.z()).getState() instanceof Chest chest
            &&chest.getBlockInventory().isEmpty())chest.getBlockInventory().setItem(13,keyItem());
    }
    private void updateGates(){
        for(Player p:arena.getPlayers()){
            Location l=p.getLocation();if(MazeLayout.gate(l.getBlockX(),l.getBlockZ())&&!gateOpen(l.getBlockX(),l.getBlockZ())){
                // A player standing in a closing threshold is moved to the side they are nearest.
                int x=l.getBlockX(),z=l.getBlockZ();
                int nx=x,nz=z;
                if(x==119||x==120)nx=x==120?121:118;
                if(x==179||x==180)nx=x==179?178:181;
                if(z==119||z==120)nz=z==120?121:118;
                if(z==179||z==180)nz=z==179?178:181;
                moveTo(p,new Location(arena,nx+0.5,Y+1,nz+0.5));
            }
        }
        for(int x=119;x<=180;x++)for(int z=119;z<=180;z++)
            if(MazeLayout.gate(x,z)&&arena.isChunkLoaded(x>>4,z>>4))
                for(int y=Y+1;y<=Y+4;y++)set(x,y,z,gateOpen(x,z)?Material.AIR:Material.IRON_BLOCK);
        for(Player p:arena.getPlayers())p.playSound(p.getLocation(),Sound.BLOCK_PISTON_EXTEND,0.8f,anyOpen()?1.2f:0.65f);
    }
    private List<Player> exposed(){return arena.getPlayers().stream().filter(p->!p.isDead()&&!camp(p.getLocation())).toList();}
    private void second(){
        if(!ready)return;
        List<Player> players=arena.getPlayers();if(players.isEmpty()){removeBeasts();if(window.close())updateGates();return;}
        PhaseClock.Event event=clock.second(true);seconds++;
        if(window.tick(clock.night())){updateGates();announce("The Glade exit has closed.");}
        if(event==PhaseClock.Event.WARNING){
            title(ChatColor.DARK_RED+""+ChatColor.BOLD+"30 SECONDS",ChatColor.GOLD+(anyOpen()?"Escape to the Glade!":"Find the key and escape!"));
            for(Player p:players)p.playSound(p.getLocation(),Sound.ENTITY_ENDER_DRAGON_GROWL,0.55f,0.65f);
            announce(anyOpen()?"30 seconds until night. Escape into the Glade!":"30 seconds until night. Find the one key and unlock the Glade!");
        }
        if(!clock.night()&&clock.remaining()<=10&&clock.remaining()>0)
            for(Player p:players)if(!camp(p.getLocation()))p.sendTitle(ChatColor.RED+""+ChatColor.BOLD+clock.remaining(),ChatColor.GRAY+"The Beast is coming...",0,20,0);
        if(event==PhaseClock.Event.DUSK){
            updateGates();survivors.clear();for(Player p:exposed())survivors.add(p.getUniqueId());
            nightBudget=Math.min(12,Math.max(4,(exposed().size()+1)/2+2));spawned=0;
            title(ChatColor.DARK_RED+""+ChatColor.BOLD+"NIGHTFALL",ChatColor.GRAY+"The beasts are hunting.");
            announce("Night has fallen. Fight or survive until dawn.");
        }
        if(event==PhaseClock.Event.DAWN){
            removeBeasts();updateGates();refillLoaded();
            title(ChatColor.GOLD+"DAWN",ChatColor.GREEN+("Find the key before nightfall!"));
            for(Player p:exposed())if(survivors.contains(p.getUniqueId()))p.sendMessage(ChatColor.GREEN+"You survived the night!");
            survivors.clear();
        }
        arena.setTime(clock.night()?13000L+(PhaseClock.NIGHT-clock.remaining())*40L:(PhaseClock.DAY-clock.remaining())*42L);
        if(clock.night()&&seconds%2==0)hunt();
        if(seconds%5==0)recoverKey();
        for(Player p:players)if(!p.isDead()&&camp(p.getLocation())&&seconds%5==0){
            p.setFoodLevel(Math.min(20,p.getFoodLevel()+1));p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(),p.getHealth()+1));
        }
        for(Player p:players)objective(p);
        updateBars(players);
    }
    private void removeBeasts(){for(Wolf w:beasts)w.remove();beasts.clear();}
    private boolean beast(Entity e){return e instanceof Wolf&&e.getScoreboardTags().contains(TAG);}
    private void hunt(){
        beasts.removeIf(w->{if(!w.isValid()||camp(w.getLocation())){w.remove();return true;}return false;});
        List<Player> targets=exposed();
        if(targets.isEmpty()){removeBeasts();return;}
        if(spawned<nightBudget){
            Player target=targets.get(spawned%targets.size());
            Location spawn=findSpawn(target,targets);
            if(spawn!=null){
                Wolf w=arena.spawn(spawn,Wolf.class,entity->{
                    entity.addScoreboardTag(TAG);entity.setCustomName(ChatColor.DARK_RED+"The Beast");
                    entity.setCustomNameVisible(true);entity.setPersistent(false);entity.setRemoveWhenFarAway(false);
                    entity.getAttribute(Attribute.MAX_HEALTH).setBaseValue(24);entity.setHealth(24);
                    entity.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.31);entity.setAngry(true);
                });
                beasts.add(w);spawned++;
            }
        }
        for(Wolf w:beasts){
            Location here=w.getLocation();
            Player target=targets.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(here))).orElseThrow();
            if(here.distanceSquared(target.getLocation())<64*64&&w.getTarget()!=target)w.setTarget(target);
            else if(here.distanceSquared(target.getLocation())>=64*64)w.setTarget(null);
        }
    }
    private Location findSpawn(Player target,List<Player> targets){
        Location t=target.getLocation();
        for(int attempt=0;attempt<100;attempt++){
            int x=t.getBlockX()+random.nextInt(49)-24,z=t.getBlockZ()+random.nextInt(49)-24;
            if(MazeLayout.camp(x,z)||!layout.passable(x,z,true)||layout.chest(x,z)||!arena.isChunkLoaded(x>>4,z>>4))continue;
            if(!arena.getBlockAt(x,Y+1,z).isPassable()||!arena.getBlockAt(x,Y+2,z).isPassable())continue;
            Location l=new Location(arena,x+0.5,Y+1,z+0.5);
            if(targets.stream().anyMatch(p->p.getLocation().distanceSquared(l)<64))continue;
            if(beasts.stream().anyMatch(w->w.getLocation().distanceSquared(l)<36))continue;
            return l;
        }
        return null;
    }
    private void updateBars(List<Player> players){
        for(Player p:players){
            Wolf nearest=beasts.stream().filter(Wolf::isValid).min(Comparator.comparingDouble(w->w.getLocation().distanceSquared(p.getLocation()))).orElse(null);
            BossBar bar=bars.get(p.getUniqueId());
            if(nearest==null){if(bar!=null)bar.setVisible(false);continue;}
            if(bar==null){bar=Bukkit.createBossBar("The Beast",BarColor.RED,BarStyle.SEGMENTED_10);bar.addPlayer(p);bars.put(p.getUniqueId(),bar);}
            bar.setTitle(ChatColor.DARK_RED+""+ChatColor.BOLD+"THE BEAST "+ChatColor.GRAY+"• "+Math.round(nearest.getLocation().distance(p.getLocation()))+"m");
            bar.setProgress(Math.max(0,Math.min(1,nearest.getHealth()/nearest.getAttribute(Attribute.MAX_HEALTH).getValue())));bar.setVisible(true);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void join(PlayerJoinEvent e){Bukkit.getScheduler().runTask(this,()->enter(e.getPlayer()));}
    @EventHandler public void quit(PlayerQuitEvent e){
        Player p=e.getPlayer();if(in(p)){stripKey(p);restoreMode(p);}survivors.remove(p.getUniqueId());
        BossBar b=bars.remove(p.getUniqueId());if(b!=null)b.removeAll();
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){
        if(!ready||transfer.contains(e.getPlayer().getUniqueId()))return;
        if(in(e.getPlayer())||e.getTo()!=null&&in(e.getTo().getWorld()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(!ready||e instanceof PlayerTeleportEvent||!in(e.getPlayer())||e.getTo()==null)return;
        Location f=e.getFrom(),t=e.getTo();
        if(f.getBlockX()==t.getBlockX()&&f.getBlockY()==t.getBlockY()&&f.getBlockZ()==t.getBlockZ())return;
        if(!legal(t)||camp(f)!=camp(t)&&!gateOpen(f.getBlockX(),f.getBlockZ())&&!gateOpen(t.getBlockX(),t.getBlockZ()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void mode(PlayerGameModeChangeEvent e){
        if(ready&&in(e.getPlayer())&&!transfer.contains(e.getPlayer().getUniqueId())&&e.getNewGameMode()!=GameMode.ADVENTURE)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void death(PlayerDeathEvent e){
        if(!in(e.getEntity()))return;survivors.remove(e.getEntity().getUniqueId());
        e.setKeepInventory(true);e.getDrops().clear();e.setKeepLevel(true);e.setDroppedExp(0);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void respawn(PlayerRespawnEvent e){
        if(ready){e.setRespawnLocation(start());Bukkit.getScheduler().runTask(this,()->adventure(e.getPlayer()));}
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void damage(EntityDamageEvent e){
        if(!in(e.getEntity()))return;
        if(e.getEntity() instanceof Player p){
            if(camp(p.getLocation())){e.setCancelled(true);return;}
            if(e instanceof EntityDamageByEntityEvent by){
                if(beast(by.getDamager())&&clock.night()){e.setDamage(6);return;}e.setCancelled(true);
            }
        }else if(beast(e.getEntity())&&e instanceof EntityDamageByEntityEvent by){
            Entity d=by.getDamager();
            if(d instanceof Player||d instanceof Projectile pr&&pr.getShooter() instanceof Player)return;
            e.setCancelled(true);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void target(EntityTargetLivingEntityEvent e){
        if(beast(e.getEntity())&&e.getTarget()!=null&&(!(e.getTarget() instanceof Player p)||camp(p.getLocation())||!clock.night()))e.setCancelled(true);
    }
    @EventHandler public void beastDeath(EntityDeathEvent e){if(beast(e.getEntity())){e.getDrops().clear();e.setDroppedExp(0);beasts.remove(e.getEntity());}}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent e){
        Player p=e.getPlayer();if(!in(p))return;
        Block b=e.getClickedBlock();ItemStack item=e.getItem();
        if(e.getAction()==Action.RIGHT_CLICK_BLOCK&&b!=null&&MazeLayout.gate(b.getX(),b.getZ())&&b.getY()>Y&&b.getY()<=Y+4){
            e.setCancelled(true);if(e.getHand()!=EquipmentSlot.HAND)return;
            if(!isKey(p.getInventory().getItemInMainHand())){p.sendMessage(ChatColor.GOLD+"Locked. Hold the Glade Key and right-click the iron exit.");return;}
            if(clock.night()){p.sendMessage(ChatColor.RED+"The exits cannot open at night.");return;}
            if(!window.open(MazeLayout.gateAt(b.getX(),b.getZ()),clock.night(),clock.remaining())){
                p.sendMessage(ChatColor.YELLOW+"An exit is already open for "+window.remaining()+"s.");return;
            }
            updateGates();
            title(ChatColor.GOLD+"GLADE EXIT OPEN",ChatColor.GREEN+"Escape now! "+window.remaining()+" seconds remaining.");
            announce("The "+window.active().name().toLowerCase(Locale.ROOT)+" exit is open for "+window.remaining()+" seconds. Follow the key holder!");
            return;
        }
        if(e.getAction()==Action.RIGHT_CLICK_BLOCK&&b!=null&&b.getType()==Material.CHEST)return;
        if(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK){
            if(item!=null&&(item.getType().isEdible()||item.getType()==Material.BOW||item.getType()==Material.SHIELD)){
                e.setUseInteractedBlock(Event.Result.DENY);e.setUseItemInHand(Event.Result.ALLOW);return;
            }
        }
        e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||!in(p)||!(e.getView().getTopInventory().getHolder() instanceof Chest))return;
        boolean top=e.getRawSlot()>=0&&e.getRawSlot()<e.getView().getTopInventory().getSize();
        if(top&&(e.getCursor()!=null&&!e.getCursor().getType().isAir()||e.getClick()==ClickType.NUMBER_KEY||e.getClick()==ClickType.SWAP_OFFHAND||e.getClick()==ClickType.DROP||e.getClick()==ClickType.CONTROL_DROP)
            ||!top&&e.isShiftClick()||e.getClick()==ClickType.DOUBLE_CLICK)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void drag(InventoryDragEvent e){
        if(e.getWhoClicked() instanceof Player p&&in(p)&&e.getView().getTopInventory().getHolder() instanceof Chest&&
            e.getRawSlots().stream().anyMatch(i->i<e.getView().getTopInventory().getSize()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void drop(PlayerDropItemEvent e){if(in(e.getPlayer())&&isKey(e.getItemDrop().getItemStack()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void blockBreak(BlockBreakEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void blockDamage(BlockDamageEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void place(BlockPlaceEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void bucketFill(PlayerBucketFillEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void bucketEmpty(PlayerBucketEmptyEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void entityInteract(PlayerInteractEntityEvent e){if(in(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void explosion(EntityExplodeEvent e){if(in(e.getLocation().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void blockExplosion(BlockExplodeEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void piston(BlockPistonExtendEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void retract(BlockPistonRetractEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void burn(BlockBurnEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void ignite(BlockIgniteEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void changeBlock(EntityChangeBlockEvent e){if(in(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void spawn(CreatureSpawnEvent e){if(in(e.getLocation().getWorld())&&e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.CUSTOM)e.setCancelled(true);}
}
