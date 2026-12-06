package io.github.fishgames.vectrum.net;

import io.github.fishgames.vectrum.core.wireless.WirelessTable;
import io.github.fishgames.vectrum.gui.NetworkHost;
import io.github.fishgames.vectrum.world.WirelessRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of the network page: the list of wireless networks a player sees for the block of the open menu (a
 * wireless transporter or a coder) and the changes the player makes there.
 * <ul>
 *   <li>The client asks for a page of the list with a search text ({@link VectrumNet#NET_QUERY}) and sends changes
 *   ({@link VectrumNet#NET_ACTION}); the answer to both is the page ({@link VectrumNet#NET_PAGE}).</li>
 *   <li>Only networks of the block's kind (transporter or coder) the player may see are listed, plus those the block
 *   already belongs to; selected ones come first.</li>
 *   <li>Only the owner or an operator renames, hides or deletes a network.</li>
 * </ul>
 */
public final class NetworkPages {
    /** Rows per page. */
    public static final int ROWS = 5;
    /** Action: add the block to the network or remove it. */
    public static final int TOGGLE = 0;
    /** Action: create a network (name, public flag) and add the block to it. */
    public static final int CREATE = 1;
    public static final int RENAME = 2;
    /** Action: set the visibility (public flag). */
    public static final int VISIBILITY = 3;
    public static final int DELETE = 4;
    /** Longest search text. */
    public static final int MAX_SEARCH = 32;

    private NetworkPages() {
    }

    /** Operator level a player needs to edit the networks of others. */
    private static final int OPERATOR = 2;

    private static NetworkHost host(ServerPlayer player) {
        return player.containerMenu instanceof NetworkHost host && host.hostsNetworks() ? host : null;
    }

    /** Sends the requested page. */
    public static void query(ServerPlayer player, int page, String search) {
        NetworkHost host = host(player);
        if (host != null) {
            send(player, host, page, search);
        }
    }

    /** Runs a change of the player, then sends the page the player has open. */
    public static void act(ServerPlayer player, int action, int id, String text, boolean flag, int page,
                           String search) {
        NetworkHost host = host(player);
        if (host == null) {
            return;
        }
        ServerLevel level = host.networkLevel();
        BlockPos pos = host.networkPos();
        WirelessRegistry registry = WirelessRegistry.get(level);
        UUID uuid = player.getUUID();
        boolean operator = player.hasPermissions(OPERATOR);
        boolean changed = false;
        switch (action) {
            case TOGGLE -> {
                WirelessTable.Network network = registry.network(id);
                boolean selected = registry.networksOf(level, pos).contains(id);
                if (network != null && (selected || network.visibleTo(uuid))) {
                    registry.select(level, pos, id, !selected);
                    changed = true;
                }
            }
            case CREATE -> {
                WirelessTable.Network network = registry.create(uuid, player.getGameProfile().getName(), text, flag,
                        WirelessRegistry.kindAt(level, pos));
                registry.select(level, pos, network.id(), true);
                changed = true;
            }
            case RENAME -> changed = registry.rename(id, text, uuid, operator);
            case VISIBILITY -> changed = registry.setPublic(id, flag, uuid, operator);
            case DELETE -> changed = registry.delete(id, uuid, operator, level.getServer());
            default -> {
            }
        }
        if (changed) {
            host.networksChanged();
        }
        send(player, host, page, search);
    }

    private static void send(ServerPlayer player, NetworkHost host, int page, String search) {
        ServerLevel level = host.networkLevel();
        WirelessRegistry registry = WirelessRegistry.get(level);
        UUID uuid = player.getUUID();
        boolean operator = player.hasPermissions(OPERATOR);
        Set<Integer> selected = registry.networksOf(level, host.networkPos());
        List<WirelessTable.Network> found = registry.list(uuid, selected, search,
                WirelessRegistry.kindAt(level, host.networkPos()));
        int pages = Math.max(1, (found.size() + ROWS - 1) / ROWS);
        int shownPage = Math.max(0, Math.min(page, pages - 1));
        int from = shownPage * ROWS;
        int to = Math.min(found.size(), from + ROWS);

        FriendlyByteBuf payload = new FriendlyByteBuf(Unpooled.buffer());
        payload.writeVarInt(shownPage);
        payload.writeVarInt(pages);
        payload.writeVarInt(to - from);
        for (WirelessTable.Network network : found.subList(from, to)) {
            payload.writeVarInt(network.id());
            payload.writeUtf(network.name(), WirelessTable.MAX_NAME_LENGTH);
            payload.writeUtf(network.ownerName(), 64);
            payload.writeBoolean(network.isPublic());
            payload.writeBoolean(WirelessRegistry.mayEdit(network, uuid, operator));
            payload.writeBoolean(selected.contains(network.id()));
            payload.writeVarInt(registry.memberCount(network.id()));
        }
        VectrumNet.sendToPlayer(player, VectrumNet.NET_PAGE, payload);
    }
}
