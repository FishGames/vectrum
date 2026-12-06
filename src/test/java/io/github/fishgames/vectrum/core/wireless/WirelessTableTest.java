package io.github.fishgames.vectrum.core.wireless;

import io.github.fishgames.vectrum.core.network.BlockCoord;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WirelessTableTest {
    private static final BlockCoord A = new BlockCoord("minecraft:overworld", 0, 0, 0);
    private static final BlockCoord B = new BlockCoord("minecraft:overworld", 5, 0, 0);
    private static final BlockCoord C = new BlockCoord("minecraft:the_nether", 1, 0, 0);
    private static final UUID ALICE = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();

    private final WirelessTable table = new WirelessTable();

    @Test
    void newTransportersBelongToNoNetwork() {
        assertTrue(table.register(A));
        assertFalse(table.register(A));

        assertTrue(table.networksOf(A).isEmpty());
        assertTrue(table.peers(List.of(1)).isEmpty());
    }

    @Test
    void transportersOfOneNetworkAreFoundAcrossDimensions() {
        int id = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        for (BlockCoord pos : List.of(C, B, A)) {
            table.register(pos);
            table.select(pos, id, true, WirelessTable.Kind.TRANSPORTER);
        }

        assertEquals(List.of(A, B, C), table.members(id)); // order: dimension, then position
    }

    @Test
    void aTransporterCanBelongToSeveralNetworksAndPeersAreFoundOnce() {
        int first = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        int second = table.create(ALICE, "n", "", false, WirelessTable.Kind.TRANSPORTER).id();
        table.register(A);
        table.register(B);
        table.register(C);
        table.select(A, first, true, WirelessTable.Kind.TRANSPORTER);
        table.select(A, second, true, WirelessTable.Kind.TRANSPORTER);
        table.select(B, first, true, WirelessTable.Kind.TRANSPORTER);
        table.select(C, second, true, WirelessTable.Kind.TRANSPORTER);

        assertEquals(Set.of(first, second), table.networksOf(A));
        assertEquals(List.of(A, B, C), table.peers(List.of(first, second)));
        assertEquals(List.of(A, B), table.peers(List.of(first)));
        assertFalse(table.select(A, first, true, WirelessTable.Kind.TRANSPORTER));
    }

    @Test
    void anUnknownNetworkCannotBeJoined() {
        table.register(A);
        assertFalse(table.select(A, 99, true, WirelessTable.Kind.TRANSPORTER));
        assertTrue(table.networksOf(A).isEmpty());
    }

    @Test
    void deletingANetworkRemovesItFromEveryTransporter() {
        int id = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        table.register(A);
        table.select(A, id, true, WirelessTable.Kind.TRANSPORTER);

        assertTrue(table.delete(id));

        assertTrue(table.networksOf(A).isEmpty());
        assertTrue(table.members(id).isEmpty());
        assertNull(table.network(id));
        assertFalse(table.delete(id));
    }

    @Test
    void idsAreNeverReused() {
        int first = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        table.delete(first);

        assertEquals(first + 1, table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id());
    }

    @Test
    void restoringKeepsKnownNetworksAndDropsUnknownOnes() {
        table.restoreNetwork(new WirelessTable.Network(4, ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER));
        table.restoreNextId(9);
        table.restore(A, List.of(4, 7));

        assertEquals(Set.of(4), table.networksOf(A));
        assertEquals(List.of(A), table.members(4));
        assertEquals(9, table.create(BOB, "n", "", false, WirelessTable.Kind.TRANSPORTER).id());
    }

    @Test
    void unregisteringLeavesTheNetworks() {
        int id = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        table.register(A);
        table.select(A, id, true, WirelessTable.Kind.TRANSPORTER);

        assertTrue(table.unregister(A));

        assertTrue(table.members(id).isEmpty());
        assertFalse(table.unregister(A));
        assertTrue(table.networks().stream().anyMatch(network -> network.id() == id));
    }

    @Test
    void everyChangeRaisesTheVersion() {
        long before = table.version();
        table.register(A);
        int id = table.create(ALICE, "n", "", true, WirelessTable.Kind.TRANSPORTER).id();
        table.select(A, id, true, WirelessTable.Kind.TRANSPORTER);

        assertTrue(table.version() > before + 2);
        long now = table.version();
        table.select(A, id, true, WirelessTable.Kind.TRANSPORTER);
        assertEquals(now, table.version());
    }

    @Test
    void namesAreCleanedMayRepeatAndFallBackToTheNumber() {
        WirelessTable.Network first = table.create(ALICE, "Alice", "  Farm  ", true, WirelessTable.Kind.TRANSPORTER);
        WirelessTable.Network second = table.create(BOB, "Bob", "Farm", true, WirelessTable.Kind.TRANSPORTER);
        WirelessTable.Network unnamed = table.create(ALICE, "Alice", "", false, WirelessTable.Kind.TRANSPORTER);

        assertEquals("Farm", first.name());
        assertEquals(first.name(), second.name());
        assertEquals("#" + unnamed.id(), unnamed.displayName());
        assertEquals(WirelessTable.MAX_NAME_LENGTH, WirelessTable.clean("x".repeat(80)).length());
    }

    @Test
    void renamingAndChangingTheVisibilityKeepMembers() {
        WirelessTable.Network network = table.create(ALICE, "Alice", "Old", true, WirelessTable.Kind.TRANSPORTER);
        table.register(A);
        table.select(A, network.id(), true, WirelessTable.Kind.TRANSPORTER);

        assertTrue(table.update(network.withName("New").withPublic(false)));

        assertEquals("New", table.network(network.id()).name());
        assertFalse(table.network(network.id()).isPublic());
        assertEquals(Set.of(network.id()), table.networksOf(A));
        assertFalse(table.update(new WirelessTable.Network(99, ALICE, "Alice", "x", true, WirelessTable.Kind.TRANSPORTER)));
    }

    @Test
    void selectingRegistersABlockThatIsMissing() {
        int id = table.create(ALICE, "Alice", "", true, WirelessTable.Kind.TRANSPORTER).id();

        assertTrue(table.select(A, id, true, WirelessTable.Kind.TRANSPORTER));
        assertTrue(table.contains(A));
        assertFalse(table.select(B, id, false, WirelessTable.Kind.TRANSPORTER));
    }

    @Test
    void aPrivateNetworkIsOnlyListedForItsOwnerUnlessTheBlockIsAlreadyIn() {
        WirelessTable.Network open = table.create(ALICE, "Alice", "Open", true, WirelessTable.Kind.TRANSPORTER);
        WirelessTable.Network secret = table.create(ALICE, "Alice", "Secret", false, WirelessTable.Kind.TRANSPORTER);

        assertEquals(List.of(open, secret), table.list(ALICE, Set.of(), "", WirelessTable.Kind.TRANSPORTER));
        assertEquals(List.of(open), table.list(BOB, Set.of(), "", WirelessTable.Kind.TRANSPORTER));
        // A block of Bob that already belongs to the network keeps listing it, so that he can leave it
        assertEquals(List.of(secret, open), table.list(BOB, Set.of(secret.id()), "", WirelessTable.Kind.TRANSPORTER));
    }

    @Test
    void makingANetworkPrivateHidesItFromOthersButKeepsItsMembers() {
        WirelessTable.Network network = table.create(ALICE, "Alice", "Farm", true, WirelessTable.Kind.TRANSPORTER);
        table.select(A, network.id(), true, WirelessTable.Kind.TRANSPORTER);
        table.update(network.withPublic(false));

        assertTrue(table.list(BOB, Set.of(), "", WirelessTable.Kind.TRANSPORTER).isEmpty());
        assertEquals(Set.of(network.id()), table.networksOf(A));
    }

    @Test
    void onlyTheOwnerOrAnOperatorMayEdit() {
        WirelessTable.Network network = table.create(ALICE, "Alice", "Farm", false, WirelessTable.Kind.TRANSPORTER);

        assertTrue(WirelessTable.mayEdit(network, ALICE, false));
        assertFalse(WirelessTable.mayEdit(network, BOB, false));
        assertTrue(WirelessTable.mayEdit(network, BOB, true));
        assertFalse(WirelessTable.mayEdit(null, ALICE, true));
    }

    @Test
    void transportersAndCodersOnlyJoinAndSeeNetworksOfTheirOwnKind() {
        WirelessTable.Network wireless = table.create(ALICE, "Alice", "Funk", true, WirelessTable.Kind.TRANSPORTER);
        WirelessTable.Network coders = table.create(ALICE, "Alice", "Coder", true, WirelessTable.Kind.CODER);

        assertFalse(table.select(A, coders.id(), true, WirelessTable.Kind.TRANSPORTER));
        assertFalse(table.select(B, wireless.id(), true, WirelessTable.Kind.CODER));
        assertTrue(table.select(B, coders.id(), true, WirelessTable.Kind.CODER));
        assertEquals(List.of(wireless), table.list(ALICE, Set.of(), "", WirelessTable.Kind.TRANSPORTER));
        assertEquals(List.of(coders), table.list(ALICE, Set.of(), "", WirelessTable.Kind.CODER));
    }

    @Test
    void searchMatchesPartOfTheNameOrTheNumber() {
        WirelessTable.Network farm = table.create(ALICE, "Alice", "Iron Farm", true, WirelessTable.Kind.TRANSPORTER);
        table.create(ALICE, "Alice", "Storage", true, WirelessTable.Kind.TRANSPORTER);

        assertEquals(List.of(farm), table.list(BOB, Set.of(), "farm", WirelessTable.Kind.TRANSPORTER));
        assertEquals(List.of(farm), table.list(BOB, Set.of(), "#" + farm.id(), WirelessTable.Kind.TRANSPORTER));
    }
}
