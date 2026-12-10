package org.pawling.maze;
import java.util.*;

/** Snapshot-based group rewards, one result per window. Tick timestamps are
 * monotonic within a server session. Rescue needs a distinct first arrival. */
public final class RoundRewards {
    public enum Tier {
        BRONZE("Bronze"),IRON("Iron"),GOLD("Gold"),DIAMOND("Diamond"),UNITED("United");
        public final String label;Tier(String label){this.label=label;}
        public static Tier of(int escaped,int total){
            if(total<=0)return BRONZE;
            if(escaped==total)return UNITED;
            if(escaped*4>=total*3)return DIAMOND;
            if(escaped*2>=total)return GOLD;
            if(escaped*4>=total)return IRON;
            return BRONZE;
        }
    }
    public record Result(int total,Set<UUID> escaped,Set<UUID> rescuers,Tier tier){}
    private record Trip(long tick,int arrivals){}
    private final Set<UUID> cohort=new HashSet<>(),first=new HashSet<>(),rescued=new HashSet<>();
    private final Map<UUID,Trip> trips=new HashMap<>();
    public void begin(Collection<UUID> ids){clear();cohort.addAll(ids);}
    public void clear(){cohort.clear();first.clear();rescued.clear();trips.clear();}
    public void cross(UUID id,boolean intoCamp,long tick){
        if(!cohort.contains(id))return;
        if(intoCamp){
            Trip trip=trips.remove(id);
            if(trip!=null&&tick-trip.tick>=300&&first.size()>trip.arrivals)rescued.add(id);
            first.add(id);
        }else if(first.contains(id)){trips.put(id,new Trip(tick,first.size()));}
    }
    public void interrupt(UUID id){trips.remove(id);rescued.remove(id);}
    public Result finish(Set<UUID> physicallySafe){
        Set<UUID> winners=new HashSet<>(first);winners.retainAll(physicallySafe);
        Set<UUID> bonus=new HashSet<>(rescued);bonus.retainAll(winners);
        Result result=new Result(cohort.size(),Set.copyOf(winners),Set.copyOf(bonus),Tier.of(winners.size(),cohort.size()));
        clear();return result;
    }
}
