package io.github.fishgames.vectrum.gui;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A menu whose block belongs to wireless networks (wireless transporter, coder). The network page of the screen
 * works on the block of the menu the player has open.
 */
public interface NetworkHost {
    /** Level of the block; {@code null} on the client. */
    ServerLevel networkLevel();

    /** Position of the block. */
    BlockPos networkPos();

    /** Whether the block of this menu can join networks. */
    boolean hostsNetworks();

    /** Called after the networks of the block changed (the menu refreshes what it shows). */
    void networksChanged();
}
