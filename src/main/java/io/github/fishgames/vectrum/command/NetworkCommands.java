package io.github.fishgames.vectrum.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.fishgames.vectrum.block.CoderBlock;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.wireless.WirelessTable;
import io.github.fishgames.vectrum.world.WirelessRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/**
 * Wireless networks for operators:
 * <ul>
 *   <li>{@code /vectrum network list}: all networks with name, owner, visibility and number of blocks.</li>
 *   <li>{@code /vectrum network create <transporter|coder> <public|private> [<name>]}: a new network owned by the
 *       executing player; transporters only join transporter networks, coders only coder networks.</li>
 *   <li>{@code /vectrum network rename <id> <name>} / {@code visibility <id> <public|private>}: change a network,
 *       whoever owns it.</li>
 *   <li>{@code /vectrum network delete <id>}: deletes a network, whoever owns it.</li>
 *   <li>{@code /vectrum network show <pos>} / {@code join <pos> <id>} / {@code leave <pos> <id>}: the networks of
 *       a wireless transporter or a coder.</li>
 * </ul>
 * Players choose networks in the screen of the block; these commands are for administration and tests.
 */
final class NetworkCommands {
    private static final UUID CONSOLE = new UUID(0, 0);

    private NetworkCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("network")
                .then(Commands.literal("list").executes(NetworkCommands::list))
                .then(Commands.literal("create")
                        .then(kindNode("transporter", WirelessTable.Kind.TRANSPORTER))
                        .then(kindNode("coder", WirelessTable.Kind.CODER)))
                .then(Commands.literal("rename")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(NetworkCommands::rename))))
                .then(Commands.literal("visibility")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .then(Commands.literal("public").executes(context -> visibility(context, true)))
                                .then(Commands.literal("private").executes(context -> visibility(context, false)))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(NetworkCommands::delete)))
                .then(Commands.literal("show")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(NetworkCommands::show)))
                .then(Commands.literal("join")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                        .executes(context -> select(context, true)))))
                .then(Commands.literal("leave")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                        .executes(context -> select(context, false)))));
    }

    /** {@code <kind> <public|private> [<name>]} */
    private static LiteralArgumentBuilder<CommandSourceStack> kindNode(String literal, WirelessTable.Kind kind) {
        return Commands.literal(literal)
                .then(Commands.literal("public").executes(context -> create(context, true, kind))
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(context -> create(context, true, kind))))
                .then(Commands.literal("private").executes(context -> create(context, false, kind))
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(context -> create(context, false, kind))));
    }

    private static UUID player(CommandContext<CommandSourceStack> context) {
        return context.getSource().getEntity() != null ? context.getSource().getEntity().getUUID() : CONSOLE;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        WirelessRegistry registry = WirelessRegistry.get(context.getSource().getServer());
        if (registry.networks().isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.none"), false);
            return 0;
        }
        for (WirelessTable.Network network : registry.networks()) {
            context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.entry",
                    network.id(), network.displayName(), Component.translatable(network.kind()
                            == WirelessTable.Kind.CODER ? "gui.vectrum.networks.kind_coder"
                            : "gui.vectrum.networks.kind_transporter"), Component.translatable(network.isPublic()
                            ? "gui.vectrum.networks.public" : "gui.vectrum.networks.private"),
                    network.ownerName().isEmpty() ? network.owner().toString() : network.ownerName(),
                    registry.memberCount(network.id())), false);
        }
        return registry.networks().size();
    }

    private static int create(CommandContext<CommandSourceStack> context, boolean isPublic,
                              WirelessTable.Kind kind) {
        WirelessRegistry registry = WirelessRegistry.get(context.getSource().getServer());
        String name = "";
        try {
            name = StringArgumentType.getString(context, "name");
        } catch (IllegalArgumentException noName) {
            // The name is optional
        }
        String ownerName = context.getSource().getTextName();
        WirelessTable.Network network = registry.create(player(context), ownerName, name, isPublic, kind);
        context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.created",
                network.id(), network.displayName()), true);
        return network.id();
    }

    private static int rename(CommandContext<CommandSourceStack> context) {
        int id = IntegerArgumentType.getInteger(context, "id");
        WirelessRegistry registry = WirelessRegistry.get(context.getSource().getServer());
        String name = StringArgumentType.getString(context, "name");
        if (!registry.rename(id, name, player(context), true)) {
            context.getSource().sendFailure(Component.translatable("command.vectrum.network.unknown", id));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.renamed", id,
                registry.network(id).displayName()), true);
        return 1;
    }

    private static int visibility(CommandContext<CommandSourceStack> context, boolean isPublic) {
        int id = IntegerArgumentType.getInteger(context, "id");
        WirelessRegistry registry = WirelessRegistry.get(context.getSource().getServer());
        if (!registry.setPublic(id, isPublic, player(context), true)) {
            context.getSource().sendFailure(Component.translatable("command.vectrum.network.unknown", id));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.visibility", id,
                Component.translatable(isPublic ? "gui.vectrum.networks.public" : "gui.vectrum.networks.private")),
                true);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> context) {
        int id = IntegerArgumentType.getInteger(context, "id");
        WirelessRegistry registry = WirelessRegistry.get(context.getSource().getServer());
        if (!registry.delete(id, player(context), true, context.getSource().getServer())) {
            context.getSource().sendFailure(Component.translatable("command.vectrum.network.unknown", id));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.deleted", id), true);
        return 1;
    }

    private static boolean isTransporter(CommandContext<CommandSourceStack> context, BlockPos pos) {
        Object block = context.getSource().getLevel().getBlockState(pos).getBlock();
        if (block instanceof WirelessBlock || block instanceof CoderBlock) {
            return true;
        }
        context.getSource().sendFailure(Component.translatable("command.vectrum.network.not_wireless", pos.toShortString()));
        return false;
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        if (!isTransporter(context, pos)) {
            return 0;
        }
        ServerLevel level = context.getSource().getLevel();
        java.util.Set<Integer> chosen = WirelessRegistry.get(level).networksOf(level, pos);
        context.getSource().sendSuccess(() -> Component.translatable("command.vectrum.network.show", pos.toShortString(),
                chosen.isEmpty() ? "-" : chosen.toString()), false);
        return chosen.size();
    }

    private static int select(CommandContext<CommandSourceStack> context, boolean on) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        if (!isTransporter(context, pos)) {
            return 0;
        }
        int id = IntegerArgumentType.getInteger(context, "id");
        ServerLevel level = context.getSource().getLevel();
        WirelessRegistry registry = WirelessRegistry.get(level);
        if (on && registry.network(id) == null) {
            context.getSource().sendFailure(Component.translatable("command.vectrum.network.unknown", id));
            return 0;
        }
        registry.select(level, pos, id, on);
        if (on && !registry.networksOf(level, pos).contains(id)) {
            context.getSource().sendFailure(Component.translatable("command.vectrum.network.wrong_kind", id));
            return 0;
        }
        if (level.getBlockState(pos).getBlock() instanceof WirelessBlock block) {
            block.refresh(level, pos);
        }
        context.getSource().sendSuccess(() -> Component.translatable(on ? "command.vectrum.network.joined"
                : "command.vectrum.network.left", pos.toShortString(), id), true);
        return 1;
    }
}
