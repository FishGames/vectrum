package io.github.fishgames.vectrum.transfer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypeLogTest {
    @Test
    void aCopyDoesNotReachTheOriginal() {
        TypeLog log = new TypeLog();
        log.<String>held().add("dirt");
        TypeLog copy = log.copy();
        copy.<String>held().add("stone");

        assertEquals(1, log.size());
        assertEquals(2, copy.size());
    }

    @Test
    void onlyTheTypesAfterTheCopiedOnesAreTakenOver() {
        TypeLog earlier = new TypeLog();
        earlier.<String>held().add("dirt");
        TypeLog working = earlier.copy();
        working.<String>held().add("stone");
        working.<String>held().add("dirt");

        TypeLog group = new TypeLog();
        group.addFrom(working, earlier.size());

        assertEquals(2, group.size());
        assertTrue(group.<String>held().contains("stone"));
        assertTrue(group.<String>held().contains("dirt"));
    }
}
