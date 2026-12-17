package com.coint.ui.client.menu;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ReactorBlueprintTest {
    // HubReactorMenu snapshots, with 100% materials already delivered.
    private static final String EMPTY = "coint:reactor:2:c5e597bb:building:demo:eAEDAAAAAAE";
    private static final String FOOT = "coint:reactor:2:c5e597bb:building:demo:eAHljbERwCAMA8VRUDICo5CRskE8WkZhhJQUHIrMJV02iAv7dZZs8jdV8FUBaIBF7MAUUybK2pgFDBhSncRFJiOrQ9FaJOlW9UNhjdWjIkyu30xeR053dUZgCExgFUjPe2w33s8qNQ";
    private static final String ONLINE = "coint:reactor:2:c5e597bb:live:demo:eAHt0CEBAAAAAqDo_8V6wwATaDFgwIABAwYMGDBg4HcgAwJopvs";

    private HubPing.Reactor parse(String marker) throws IOException {
        return HubPing.parse("""
                {"description":{"insertion":"coint:gto:1:32:165","extra":[
                  {"insertion":"coint:reactor:1:10000:live:demo"},
                  {"insertion":"%s"}]}}
                """.formatted(marker), false, 1).reactor();
    }

    @Test void noReplyNeverBuildsTheReactor() throws IOException {
        var partial = parse(FOOT);
        var full = parse(ONLINE);
        assertNull(HubPing.Reactor.forMenu(null, null));
        assertSame(partial, HubPing.Reactor.forMenu(null, partial));
        assertNull(HubPing.Reactor.forMenu(null, full));
        assertNull(HubPing.Reactor.forMenu(parse("bad mask"), partial));
        assertSame(full, HubPing.Reactor.forMenu(full, partial));
        assertEquals(0, HubPing.Reactor.forMenu(parse(EMPTY), full).build().rows());
    }

    @Test void visibleBlocksAndPercentageComeFromTheSameMask() throws IOException {
        assertEquals(0, parse(EMPTY).build().rows());
        var foot = parse(FOOT);
        assertEquals("building", foot.state());
        assertEquals(999, foot.basisPoints());
        assertEquals(2395, foot.build().owned().cardinality());
        char[] blocks = foot.build().blocks();
        assertNotEquals(0, blocks[ReactorBlueprint.index(0, 0, 0)]);
        assertEquals(0, blocks[ReactorBlueprint.index(0, 59, 0)]);
        int count = 0;
        for (char cell : blocks) if (cell != 0) count++;
        assertEquals(2395, count);
        assertEquals(foot.build(), parse(FOOT.replace("building", "paused")).build());
        var online = parse(ONLINE);
        assertEquals(10000, online.basisPoints());
        assertEquals("live", online.state());
        assertEquals(60, online.build().rows());
        assertArrayEquals(ReactorBlueprint.AURORA.preview(), online.build().blocks());
    }

    @Test void supportsOlderSitesAndRejectsMismatchedOrDamagedMasks() throws IOException {
        assertEquals(12555, parse("coint:reactor:2:a331bbd:live:demo:eAH7_38UjIbAaAiMhsBoCIyGAJYQYAcAoAgbQQ").build().owned().cardinality());
        assertEquals(13403, parse("coint:reactor:2:cb6a0d45:live:demo:eAH7_38UjIbAaAiMhsBoCIyGwICGADsAYnmE1w").build().owned().cardinality());
        for (String invalid : new String[]{FOOT.replace("building", "live"), EMPTY.replace("building","waiting"),
                ONLINE.replace("c5e597bb", "a331bbd"), ONLINE.replace("c5e597bb","ff"),
                FOOT.substring(0, FOOT.length() - 3), FOOT + "AA"}) {
            assertEquals(new HubPing.Reactor(10000, "live", true), parse(invalid));
        }
    }
}
