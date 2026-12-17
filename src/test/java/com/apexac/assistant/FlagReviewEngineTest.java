package com.apexac.assistant;

import com.apexac.violation.CheckSignal;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagReviewEngineTest {
    private final FlagReviewEngine engine = new FlagReviewEngine();
    private final UUID player = UUID.randomUUID();
    private final long now = 2_000_000L;

    @Test void oneObservationIsInconclusive() {
        var r = engine.review(player, List.of(s("reach","COMBAT",1,.95,45,20,now)), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, r.verdict());
        assertEquals(1, r.signalCount());
    }

    @Test void independentStableEvidenceCanBeLikelyGenuine() {
        var r = engine.review(player, List.of(
            s("reach","COMBAT",10,.78,55,20,now-5000), s("reach","COMBAT",11,.76,55,20,now-4000),
            s("wallhit","COMBAT",12,.60,60,20,now-3000), s("wallhit","COMBAT",13,.61,60,20,now-2000),
            s("nofall","MOVEMENT",14,.66,62,20,now-1000), s("nofall","MOVEMENT",15,.66,62,20,now)), now);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, r.verdict());
        assertEquals(3, r.distinctChecks());
        assertEquals(2, r.distinctCategories());
    }

    @Test void severeLagWithWeakEvidenceIsLikelyFalsePositive() {
        var r = engine.review(player, List.of(
            s("noslow","MOVEMENT",20,.55,460,15.8,now-2000),
            s("noslow","MOVEMENT",21,.58,470,15.7,now-1000),
            s("fastattack","COMBAT",22,.52,455,15.8,now)), now);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE, r.verdict());
        assertEquals(100, r.contextStressPercent());
    }

    @Test void elevatedPingPreventsCrossCheckCorroboration() {
        var r = engine.review(player, List.of(
            s("reach","COMBAT",40,.78,220,20,now-5000), s("reach","COMBAT",41,.76,225,20,now-4000),
            s("wallhit","COMBAT",42,.60,230,20,now-3000), s("wallhit","COMBAT",43,.61,225,20,now-2000),
            s("nofall","MOVEMENT",44,.66,220,20,now-1000), s("nofall","MOVEMENT",45,.66,230,20,now)), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, r.verdict());
        assertTrue(r.reasons().stream().anyMatch(reason -> reason.toLowerCase().contains("ping")));
    }

    @Test void oneBehaviorGroupCannotConfirmGenuine() {
        var r = engine.review(player, List.of(
            s("waterwalk","MOVEMENT",30,.70,50,20,now-3000),
            s("phase","MOVEMENT",31,.56,50,20,now-2000),
            s("speed","MOVEMENT",32,.56,50,20,now)), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, r.verdict());
        assertEquals(1, r.distinctCategories());
    }

    @Test void duplicateSameCheckSameTickCountsOnce() {
        var r = engine.review(player, List.of(
            s("reach","COMBAT",42,.99,50,20,now), s("reach","COMBAT",42,.99,50,20,now-1),
            s("reach","COMBAT",42,.99,50,20,now-2)), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, r.verdict());
        assertEquals(1, r.signalCount());
    }

    @Test void staleEvidenceIsIgnored() {
        var old = s("packet-sanity","PACKET",1,1,40,20,now-FlagReviewEngine.REVIEW_WINDOW_MILLIS-1);
        var r = engine.review(player, List.of(old), now);
        assertEquals(0, r.signalCount());
    }

    @Test void evidenceWithoutRuntimeContextCannotConfirmGenuine() {
        var r = engine.review(player, List.of(
            new CheckSignal(player,"reach","Reach","COMBAT",1,now-3000,.98,1,"range"),
            new CheckSignal(player,"wallhit","WallHit","COMBAT",2,now-2000,.98,1,"block")), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, r.verdict());
    }

    @Test void evidenceFromAnotherPlayerIsIgnored() {
        var other = new CheckSignal(UUID.randomUUID(),"packet-sanity","PacketSanity","PACKET",1,now,.99,1,"invalid",40,20);
        var r = engine.review(player, List.of(other), now);
        assertEquals(0, r.signalCount());
    }

    @Test void risingRecentEvidenceProducesActivityForecast() {
        var r = engine.review(player, List.of(
            s("reach","COMBAT",1,.78,55,20,now-25_000),
            s("wallhit","COMBAT",2,.68,55,20,now-20_000),
            s("speed","MOVEMENT",3,.56,55,20,now-15_000),
            s("reach","COMBAT",4,.78,55,20,now-10_000),
            s("wallhit","COMBAT",5,.68,55,20,now-5_000),
            s("speed","MOVEMENT",6,.56,55,20,now-55_000)), now);
        assertEquals("RISING", r.prediction().trend());
        assertEquals(5, r.prediction().recentWindowSignals());
        assertTrue(r.prediction().predictedNextWindowSignals() > 0);
        assertTrue(r.prediction().momentumScore() > 0);
    }

    @Test void coolingEvidenceDoesNotProduceRisingForecast() {
        var r = engine.review(player, List.of(
            s("reach","COMBAT",11,.78,55,20,now-5_000),
            s("wallhit","COMBAT",12,.68,55,20,now-35_000),
            s("speed","MOVEMENT",13,.56,55,20,now-40_000),
            s("reach","COMBAT",14,.78,55,20,now-45_000),
            s("wallhit","COMBAT",15,.68,55,20,now-50_000)), now);
        assertEquals("COOLING", r.prediction().trend());
    }

    private CheckSignal s(String id,String category,long tick,double confidence,int ping,double tps,long time) {
        return new CheckSignal(player,id,id,category,tick,time,confidence,1,"synthetic test",ping,tps);
    }
}
