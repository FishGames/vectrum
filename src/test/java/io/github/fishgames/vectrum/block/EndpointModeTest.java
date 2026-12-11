package io.github.fishgames.vectrum.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EndpointModeTest {
    @Test
    void theWrenchCyclesPushPullOff() {
        assertEquals(EndpointMode.SOURCE, EndpointMode.TARGET.next());
        assertEquals(EndpointMode.OFF, EndpointMode.SOURCE.next());
        assertEquals(EndpointMode.TARGET, EndpointMode.OFF.next());
    }
}
