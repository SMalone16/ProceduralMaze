package org.pawling.maze;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class RoundRewardsTest {
    @Test void tiers(){
        assertEquals(RoundRewards.Tier.BRONZE,RoundRewards.Tier.of(1,8));
        assertEquals(RoundRewards.Tier.IRON,RoundRewards.Tier.of(2,8));
        assertEquals(RoundRewards.Tier.GOLD,RoundRewards.Tier.of(4,8));
        assertEquals(RoundRewards.Tier.DIAMOND,RoundRewards.Tier.of(6,8));
        assertEquals(RoundRewards.Tier.UNITED,RoundRewards.Tier.of(8,8));
    }
    @Test void rescueRequiresNewArrivalAndFifteenSeconds(){
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID(),late=UUID.randomUUID();
        RoundRewards r=new RoundRewards();r.begin(List.of(a,b,c));
        r.cross(a,true,1);r.cross(a,false,10);r.cross(late,true,30);r.cross(b,true,60);r.cross(a,true,309);
        r.cross(a,false,320);r.cross(c,true,500);r.cross(a,true,620);
        var result=r.finish(Set.of(a,b,c,late));
        assertEquals(3,result.total());assertEquals(Set.of(a,b,c),result.escaped());assertEquals(Set.of(a),result.rescuers());
        assertTrue(r.finish(Set.of(a,b,c)).escaped().isEmpty());
    }
    @Test void disconnectAndReentryDoNotInflateScore(){
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();RoundRewards r=new RoundRewards();r.begin(List.of(a,b));
        r.cross(a,true,1);r.cross(a,false,2);r.cross(a,true,310);r.cross(b,true,311);r.interrupt(b);
        var result=r.finish(Set.of(a));assertEquals(2,result.total());assertEquals(Set.of(a),result.escaped());assertTrue(result.rescuers().isEmpty());
    }
}
