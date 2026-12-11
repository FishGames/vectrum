package io.github.fishgames.vectrum.net;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.gui.EndpointMenu;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.transfer.ResourceIds;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.world.ProbeLines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Messages between client and server; the loaders provide the transport.
 * <ul>
 *   <li>{@link #FILTER_ID} (client to server): filter entry dropped from a recipe viewer.</li>
 *   <li>{@link #PORT_NAME} and {@link #PORT_PRIORITY} (client to server): name typed and priority clicked in the screen.</li>
 *   <li>{@link #PIPE_VALUE} (client to server): number clicked in the pipe screen (field and value).</li>
 *   <li>{@link #PROBE} (client to server): block position and hit point of a tooltip mod look.</li>
 *   <li>{@link #PROBE_REPLY} (server to client): position and info lines.</li>
 *   <li>{@link #NET_QUERY} and {@link #NET_ACTION} (client to server): page and search of the network list, and a
 *   change of a network; {@link #NET_PAGE} (server to client): one page of the list (see {@link NetworkPages}).</li>
 * </ul>
 */
public final class VectrumNet {
    public static final ResourceLocation FILTER_ID = Vectrum.id("filter_id");
    public static final ResourceLocation PORT_NAME = Vectrum.id("port_name");
    public static final ResourceLocation PORT_PRIORITY = Vectrum.id("port_priority");
    public static final ResourceLocation PIPE_VALUE = Vectrum.id("pipe_value");
    public static final ResourceLocation PROBE = Vectrum.id("probe");
    public static final ResourceLocation PROBE_REPLY = Vectrum.id("probe_reply");
    public static final ResourceLocation NET_QUERY = Vectrum.id("net_query");
    public static final ResourceLocation NET_ACTION = Vectrum.id("net_action");
    public static final ResourceLocation NET_PAGE = Vectrum.id("net_page");

    /** Longest accepted filter id. */
    private static final int MAX_ID_LENGTH = 256;
    /** Longest variant of a filter id (an enchanted book with many enchantments). */
    private static final int MAX_VARIANT_LENGTH = 200;
    /** Maximum distance in blocks of a probe. */
    private static final double PROBE_RANGE = 12;
    /** Minimum milliseconds between two probes of one player. */
    private static final long PROBE_PAUSE = 150;

    /** Sends a message to the server (client side). */
    public interface ClientSender {
        void send(ResourceLocation id, FriendlyByteBuf payload);
    }

    /** Sends a message to a player (server side). */
    public interface ServerSender {
        void send(ServerPlayer player, ResourceLocation id, FriendlyByteBuf payload);
    }

    private static ClientSender clientSender = (id, payload) -> {
    };
    private static ServerSender serverSender = (player, id, payload) -> {
    };
    private static BiConsumer<ResourceLocation, FriendlyByteBuf> clientHandler = (id, payload) -> {
    };
    private static final Map<UUID, Long> LAST_PROBE = new HashMap<>();

    private VectrumNet() {
    }

    public static void setClientSender(ClientSender sender) {
        clientSender = sender;
    }

    public static void setServerSender(ServerSender sender) {
        serverSender = sender;
    }

    /** Sets the handler of messages received on the client. */
    public static void setClientHandler(BiConsumer<ResourceLocation, FriendlyByteBuf> handler) {
        clientHandler = handler;
    }

    // Client side

    /** Sends a message to the server. */
    public static void sendToServer(ResourceLocation id, Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf payload = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        writer.accept(payload);
        clientSender.send(id, payload);
    }

    /** Requests the info lines of a block. */
    public static void sendProbe(BlockPos pos, Vec3 hit, Direction face) {
        sendToServer(PROBE, payload -> {
            payload.writeBlockPos(pos);
            payload.writeDouble(hit.x);
            payload.writeDouble(hit.y);
            payload.writeDouble(hit.z);
            payload.writeByte(face.get3DDataValue());
        });
    }

    /** Sends a filter entry for the open endpoint screen. */
    public static void sendFilterId(String id) {
        // A variant that does not fit (enchanted book with many enchantments) falls back to the plain item id
        String sent = id.length() > MAX_ID_LENGTH || ResourceIds.variantOf(id) != null
                && ResourceIds.variantOf(id).length() > MAX_VARIANT_LENGTH ? ResourceIds.baseOf(id) : id;
        sendToServer(FILTER_ID, payload -> payload.writeUtf(sent, MAX_ID_LENGTH));
    }

    /** Sends the name typed into the open endpoint screen. */
    public static void sendPortName(String name) {
        sendToServer(PORT_NAME, payload -> payload.writeUtf(name, PortSettings.MAX_NAME_LENGTH));
    }

    /** Sends the priority clicked in the open endpoint screen. */
    public static void sendPortPriority(int value) {
        sendToServer(PORT_PRIORITY, payload -> payload.writeInt(value));
    }

    /** Sends a number clicked in the open pipe screen. */
    public static void sendPipeValue(int field, int value) {
        sendToServer(PIPE_VALUE, payload -> {
            payload.writeByte(field);
            payload.writeInt(value);
        });
    }

    /** Asks for a page of the network list. */
    public static void sendNetQuery(int page, String search) {
        sendToServer(NET_QUERY, payload -> {
            payload.writeVarInt(page);
            payload.writeUtf(search, NetworkPages.MAX_SEARCH);
        });
    }

    /** Sends a change of a network together with the page that is open, which the answer refreshes. */
    public static void sendNetAction(int action, int id, String text, boolean flag, int page, String search) {
        sendToServer(NET_ACTION, payload -> {
            payload.writeByte(action);
            payload.writeVarInt(id);
            payload.writeUtf(text, 64);
            payload.writeBoolean(flag);
            payload.writeVarInt(page);
            payload.writeUtf(search, NetworkPages.MAX_SEARCH);
        });
    }

    /** Called by the loader on the client thread. */
    public static void receiveOnClient(ResourceLocation id, FriendlyByteBuf payload) {
        clientHandler.accept(id, payload);
    }

    // Server side

    /** Sends a message to a player. */
    public static void sendToPlayer(ServerPlayer player, ResourceLocation id, FriendlyByteBuf payload) {
        serverSender.send(player, id, payload);
    }

    /** Called by the loader on the server thread. */
    public static void receiveOnServer(ServerPlayer player, ResourceLocation id, FriendlyByteBuf payload) {
        if (FILTER_ID.equals(id)) {
            String entry = payload.readUtf(MAX_ID_LENGTH);
            if (isFilterId(entry)) {
                if (player.containerMenu instanceof EndpointMenu menu) {
                    menu.addFilterId(entry);
                } else if (player.containerMenu instanceof PipeMenu menu) {
                    menu.addFilterId(entry);
                }
            }
        } else if (PORT_NAME.equals(id)) {
            String name = payload.readUtf(PortSettings.MAX_NAME_LENGTH);
            if (player.containerMenu instanceof EndpointMenu menu) {
                menu.setName(name);
            }
        } else if (PORT_PRIORITY.equals(id)) {
            int value = payload.readInt();
            if (player.containerMenu instanceof EndpointMenu menu) {
                menu.setPriority(value);
            }
        } else if (PIPE_VALUE.equals(id)) {
            int field = payload.readByte();
            int value = payload.readInt();
            if (player.containerMenu instanceof PipeMenu menu) {
                menu.setValue(field, value);
            }
        } else if (NET_QUERY.equals(id)) {
            int page = payload.readVarInt();
            NetworkPages.query(player, page, payload.readUtf(NetworkPages.MAX_SEARCH));
        } else if (NET_ACTION.equals(id)) {
            int action = payload.readByte();
            int network = payload.readVarInt();
            String text = payload.readUtf(64);
            boolean flag = payload.readBoolean();
            int page = payload.readVarInt();
            NetworkPages.act(player, action, network, text, flag, page, payload.readUtf(NetworkPages.MAX_SEARCH));
        } else if (PROBE.equals(id)) {
            BlockPos pos = payload.readBlockPos();
            Vec3 hit = new Vec3(payload.readDouble(), payload.readDouble(), payload.readDouble());
            Direction face = Direction.from3DDataValue(payload.readByte());
            probe(player, pos, hit, face);
        }
    }

    private static boolean isFilterId(String id) {
        String variant = ResourceIds.variantOf(id);
        if (variant != null && (variant.isEmpty() || variant.length() > MAX_VARIANT_LENGTH
                || !ResourceIds.belongsTo(TransportType.ITEM, id))) {
            return false;
        }
        return ResourceLocation.tryParse(ResourceIds.baseOf(id)) != null && (ResourceIds.belongsTo(TransportType.ITEM, id)
                || ResourceIds.belongsTo(TransportType.FLUID, id) || ResourceIds.belongsTo(TransportType.GAS, id));
    }

    private static void probe(ServerPlayer player, BlockPos pos, Vec3 hit, Direction face) {
        long now = System.currentTimeMillis();
        Long last = LAST_PROBE.put(player.getUUID(), now);
        if (last != null && now - last < PROBE_PAUSE) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > PROBE_RANGE * PROBE_RANGE) {
            return;
        }
        List<Component> lines = new ArrayList<>(ProbeLines.of(level, pos, hit, face));
        serverSender.send(player, PROBE_REPLY, encodeReply(pos, lines));
    }

    private static FriendlyByteBuf encodeReply(BlockPos pos, List<Component> lines) {
        FriendlyByteBuf payload = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        payload.writeBlockPos(pos);
        payload.writeVarInt(lines.size());
        for (Component line : lines) {
            //? if >=1.21 {
            /*payload.writeJsonWithCodec(net.minecraft.network.chat.ComponentSerialization.CODEC, line);
            *///?} else {
            payload.writeComponent(line);
            //?}
        }
        return payload;
    }

    /** Reads a reply written by the server. */
    public static List<Component> readReply(FriendlyByteBuf payload) {
        int count = payload.readVarInt();
        List<Component> lines = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            //? if >=1.21 {
            /*lines.add(payload.readJsonWithCodec(net.minecraft.network.chat.ComponentSerialization.CODEC));
            *///?} else {
            lines.add(payload.readComponent());
            //?}
        }
        return lines;
    }
}
