package io.github.fishgames.vectrum.core.digital;

import io.github.fishgames.vectrum.core.digital.CoderLinks.Coder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoderLinksTest {
    private static Coder coder(long pos, long network, Integer... networks) {
        return new Coder(pos, Set.of(networks), network);
    }

    @Test
    void networksWithACommonWirelessNetworkAreCoupled() {
        List<Coder> coders = List.of(coder(1, 10, 1), coder(2, 20, 1), coder(3, 30, 1));

        assertEquals(List.of(coders.get(1), coders.get(2)), CoderLinks.partners(10, coders));
        assertEquals(List.of(coders.get(0), coders.get(2)), CoderLinks.partners(20, coders));
    }

    @Test
    void differentWirelessNetworksStayApart() {
        List<Coder> coders = List.of(coder(1, 10, 1), coder(2, 20, 2), coder(3, 30, 1));

        assertEquals(List.of(coders.get(2)), CoderLinks.partners(10, coders));
        assertTrue(CoderLinks.partners(20, coders).isEmpty());
    }

    @Test
    void aCoderInSeveralNetworksCouplesWithEachOfThem() {
        List<Coder> coders = List.of(coder(1, 10, 1, 2), coder(2, 20, 1), coder(3, 30, 2), coder(4, 40, 3));

        assertEquals(List.of(coders.get(1), coders.get(2)), CoderLinks.partners(10, coders));
        assertTrue(CoderLinks.partners(40, coders).isEmpty());
    }

    @Test
    void aNetworkWithSeveralCodersUsesAllTheirWirelessNetworks() {
        List<Coder> coders = List.of(coder(1, 10, 1), coder(2, 10, 2), coder(3, 20, 1), coder(4, 30, 2),
                coder(5, 40, 3));

        assertEquals(List.of(coders.get(2), coders.get(3)), CoderLinks.partners(10, coders));
    }

    @Test
    void eachPartnerNetworkAppearsOnceWithItsFirstCoder() {
        List<Coder> coders = List.of(coder(9, 20, 1), coder(4, 20, 1), coder(1, 10, 1));

        assertEquals(List.of(coder(4, 20, 1)), CoderLinks.partners(10, coders));
    }

    @Test
    void codersWithoutWirelessNetworkOrTransportNetworkAreIgnored() {
        List<Coder> coders = List.of(coder(1, 10, 1), coder(2, 20), coder(3, -1, 1), coder(4, 10, 1));

        assertTrue(CoderLinks.partners(10, coders).isEmpty());
    }

    @Test
    void noCoderInTheNetworkMeansNoPartners() {
        List<Coder> coders = List.of(coder(2, 20, 1), coder(3, 30, 1));

        assertTrue(CoderLinks.partners(99, coders).isEmpty());
    }
}
