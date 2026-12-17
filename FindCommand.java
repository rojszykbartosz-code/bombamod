package pl.bartek;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import com.mojang.brigadier.context.CommandContext;

/** /find <nick> [ip] - wypisuje na czacie (tylko u Ciebie) LOSOWE, nieprawdziwe IP. */
public final class FindCommand {
    private FindCommand() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
                dispatcher.register(ClientCommandManager.literal("find")
                        .then(ClientCommandManager.argument("nick", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (String n : ctx.getSource().getPlayerNames()) b.suggest(n);
                                    return b.buildFuture();
                                })
                                .executes(FindCommand::run)
                                .then(ClientCommandManager.literal("ip").executes(FindCommand::run)))));
    }

    private static int run(CommandContext<FabricClientCommandSource> ctx) {
        String nick = StringArgumentType.getString(ctx, "nick");
        FakeIp.Leak l = FakeIp.forNick(nick);
        FabricClientCommandSource src = ctx.getSource();
        src.sendFeedback(Component.literal("\u00A78[\u00A7bBomba\u00A78] \u00A77IP gracza \u00A7f" + nick
                + "\u00A77: \u00A7a" + l.ip() + " \u00A78(losowe, nieprawdziwe)"));
        src.sendFeedback(Component.literal("\u00A78[\u00A7bBomba\u00A78] \u00A77Serwery \u00A78("
                + l.servers().size() + ")\u00A77:"));
        for (int i = 0; i < l.servers().size(); i++) {
            src.sendFeedback(Component.literal("\u00A78 - \u00A7f" + l.servers().get(i)
                    + " \u00A78\u203A \u00A7a" + l.ips().get(i)));
        }
        Compat.ding();
        return 1;
    }
}
