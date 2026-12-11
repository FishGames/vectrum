package io.github.fishgames.vectrum.core.routing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceFilterTest {
    @Test
    void emptyFilterLetsEverythingPass() {
        assertTrue(ResourceFilter.NONE.matches("minecraft:stone"));
        assertTrue(ResourceFilter.NONE.withBlacklist(true).matches("minecraft:stone"));
        assertTrue(ResourceFilter.NONE.isEmpty());
    }

    @Test
    void whitelistOnlyPassesListedIds() {
        ResourceFilter filter = ResourceFilter.NONE.with("minecraft:stone");

        assertTrue(filter.matches("minecraft:stone"));
        assertFalse(filter.matches("minecraft:dirt"));
    }

    @Test
    void blacklistPassesEverythingButListedIds() {
        ResourceFilter filter = ResourceFilter.NONE.withBlacklist(true).with("minecraft:stone");

        assertFalse(filter.matches("minecraft:stone"));
        assertTrue(filter.matches("minecraft:dirt"));
    }

    @Test
    void removingTheLastEntryTurnsTheFilterOff() {
        ResourceFilter filter = ResourceFilter.NONE.with("a:b").without("a:b");

        assertTrue(filter.isEmpty());
        assertTrue(filter.matches("x:y"));
    }

    @Test
    void clearedKeepsTheKindButDropsTheEntries() {
        ResourceFilter filter = ResourceFilter.NONE.withBlacklist(true).with("a:b").cleared();

        assertTrue(filter.blacklist());
        assertTrue(filter.isEmpty());
    }

    @Test
    void entriesKeepTheirOrderAndAreImmutable() {
        ResourceFilter filter = ResourceFilter.NONE.with("b:b").with("a:a");

        assertEquals("b:b", filter.ids().iterator().next());
        try {
            filter.ids().add("c:c");
            throw new AssertionError("Set must be immutable");
        } catch (UnsupportedOperationException expected) {
            // ok
        }
    }

    @Test
    void restrictedFilterOnlyKeepsEntriesOfTheRelevantType() {
        ResourceFilter filter = ResourceFilter.NONE.with("minecraft:dirt").with("minecraft:water");

        ResourceFilter itemsOnly = filter.restrictedTo(id -> id.equals("minecraft:dirt"));
        assertTrue(itemsOnly.matches("minecraft:dirt"));
        assertFalse(itemsOnly.matches("minecraft:stone"));
    }

    @Test
    void filterWithNoRelevantEntriesLetsEverythingPass() {
        ResourceFilter whitelist = ResourceFilter.NONE.with("minecraft:dirt");
        ResourceFilter fluidsOnly = whitelist.restrictedTo(id -> id.equals("minecraft:water"));

        assertTrue(fluidsOnly.isEmpty());
        assertTrue(fluidsOnly.matches("minecraft:lava"));
        assertTrue(ResourceFilter.NONE.restrictedTo(id -> false).isEmpty());
    }

    @Test
    void entriesMayBeMixedAndAreSwappedOneByOne() {
        ResourceFilter filter = ResourceFilter.NONE.with("a:a").with("b:b", true).with("c:c");

        assertTrue(filter.matches("a:a"));
        assertFalse(filter.matches("b:b"));
        // a whitelist entry exists: anything not listed is held back
        assertFalse(filter.matches("x:x"));
        assertFalse(filter.uniform());

        ResourceFilter swapped = filter.toggled("a:a").toggled("c:c");
        assertFalse(swapped.matches("a:a"));
        assertTrue(swapped.isBlacklisted("c:c"));
        assertTrue(swapped.uniform());
        // only blacklist entries left: the rest passes
        assertTrue(swapped.matches("x:x"));
        assertEquals("a:a", swapped.ids().iterator().next());
    }

    @Test
    void addingAnExistingIdKeepsItsPlaceAndKind() {
        ResourceFilter filter = ResourceFilter.NONE.with("a:a", true).with("b:b").with("a:a");

        assertTrue(filter.isBlacklisted("a:a"));
        assertEquals(2, filter.ids().size());
    }
    @Test
    void aVariantEntryOnlyLetsThatVariantPass() {
        ResourceFilter filter = ResourceFilter.NONE.with("minecraft:potion@minecraft:healing");

        assertTrue(filter.matches("minecraft:potion@minecraft:healing"));
        assertFalse(filter.matches("minecraft:potion@minecraft:swiftness"));
        assertFalse(filter.matches("minecraft:potion"));
        assertFalse(filter.matches("minecraft:splash_potion@minecraft:healing"));
    }

    @Test
    void aPlainEntryCoversEveryVariant() {
        ResourceFilter whitelist = ResourceFilter.NONE.with("minecraft:potion");
        ResourceFilter blacklist = ResourceFilter.NONE.withBlacklist(true).with("minecraft:potion");

        assertTrue(whitelist.matches("minecraft:potion@minecraft:healing"));
        assertTrue(whitelist.matches("minecraft:potion"));
        assertFalse(blacklist.matches("minecraft:potion@minecraft:healing"));
        assertFalse(blacklist.matches("minecraft:potion"));
        assertTrue(blacklist.matches("minecraft:stone"));
    }

    @Test
    void aBlacklistedVariantOnlyBlocksThatVariant() {
        ResourceFilter filter = ResourceFilter.NONE.withBlacklist(true).with("minecraft:potion@minecraft:healing");

        assertFalse(filter.matches("minecraft:potion@minecraft:healing"));
        assertTrue(filter.matches("minecraft:potion@minecraft:swiftness"));
        assertTrue(filter.matches("minecraft:potion"));
    }

    @Test
    void aBlacklistedEntryWinsOverAWhitelistedOneOfTheSameItem() {
        ResourceFilter filter = ResourceFilter.NONE.with("minecraft:potion")
                .with("minecraft:potion@minecraft:healing", true);

        assertFalse(filter.matches("minecraft:potion@minecraft:healing"));
        assertTrue(filter.matches("minecraft:potion@minecraft:swiftness"));
    }

    @Test
    void plainIdAndOverlap() {
        assertEquals("minecraft:potion", ResourceFilter.plainId("minecraft:potion@minecraft:healing"));
        assertEquals("minecraft:stone", ResourceFilter.plainId("minecraft:stone"));
        assertTrue(ResourceFilter.overlap("minecraft:potion", "minecraft:potion@a:b"));
        assertTrue(ResourceFilter.overlap("minecraft:potion@a:b", "minecraft:potion"));
        assertFalse(ResourceFilter.overlap("minecraft:potion@a:b", "minecraft:potion@a:c"));
        assertFalse(ResourceFilter.overlap("minecraft:potion", "minecraft:stone"));
    }
}
