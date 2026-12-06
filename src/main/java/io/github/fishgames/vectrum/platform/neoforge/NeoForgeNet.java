package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.net.VectrumNet;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** NeoForge transport: one payload type that carries the message id and its bytes. */
final class NeoForgeNet {
    private static final String PROTOCOL = "1";

    /** Message: id and payload bytes. */
    private record Raw(ResourceLocation id, byte[] data) implements CustomPacketPayload {
        static final Type<Raw> TYPE = new Type<>(Vectrum.id("main"));
        static final StreamCodec<FriendlyByteBuf, Raw> CODEC = StreamCodec.of(Raw::write, Raw::read);

        static void write(FriendlyByteBuf buf, Raw message) {
            buf.writeResourceLocation(message.id());
            buf.writeByteArray(message.data());
        }

        static Raw read(FriendlyByteBuf buf) {
            return new Raw(buf.readResourceLocation(), buf.readByteArray());
        }

        static Raw of(ResourceLocation id, FriendlyByteBuf payload) {
            byte[] bytes = new byte[payload.readableBytes()];
            payload.getBytes(payload.readerIndex(), bytes);
            return new Raw(id, bytes);
        }

        FriendlyByteBuf payload() {
            return new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private NeoForgeNet() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(NeoForgeNet::register);
        VectrumNet.setServerSender((player, id, payload) -> PacketDistributor.sendToPlayer(player, Raw.of(id, payload)));
        VectrumNet.setClientSender((id, payload) -> PacketDistributor.sendToServer(Raw.of(id, payload)));
    }

    private static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playBidirectional(Raw.TYPE, Raw.CODEC, NeoForgeNet::handle);
    }

    /** Handler for both directions; runs on the main thread. */
    private static void handle(Raw message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) {
            VectrumNet.receiveOnServer(sender, message.id(), message.payload());
        } else {
            VectrumNet.receiveOnClient(message.id(), message.payload());
        }
    }
}
