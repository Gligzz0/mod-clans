package com.clans;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class ClansMod implements ModInitializer {
    private static final Map<String, Formatting> CORES = new LinkedHashMap<>();
    static {
        String[] nomes = {"preto", "azul_escuro", "verde_escuro", "ciano", "vermelho_escuro", "roxo", "dourado",
                "cinza", "cinza_escuro", "azul", "verde", "aqua", "vermelho", "rosa", "amarelo", "branco"};
        for (int i = 0; i < nomes.length; i++) CORES.put(nomes[i], Formatting.byColorIndex(i));
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(Net.Acao.ID, Net.Acao.CODEC);
        PayloadTypeRegistry.playS2C().register(Net.Lista.ID, Net.Lista.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Net.Acao.ID, (acao, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            Clans clans = Clans.de(p.server);
            if (acao.tipo() == Net.ENTRAR) clans.entrar(p, acao.clan());
            if (acao.tipo() == Net.SAIR) clans.sair(p);
            ServerPlayNetworking.send(p, new Net.Lista(clans.paraTela(p.getUuid()), acao.tipo() == Net.LISTAR));
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                Clans.de(server).aoConectar(handler.player));

        CommandRegistrationCallback.EVENT.register((dispatcher, registros, ambiente) -> {
            dispatcher.register(literal("criar_clan")
                    .then(argument("nome", StringArgumentType.word())
                            .then(argument("cor", StringArgumentType.word())
                                    .suggests((c, b) -> CommandSource.suggestMatching(CORES.keySet(), b))
                                    .executes(c -> {
                                        ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                                        Formatting cor = CORES.get(StringArgumentType.getString(c, "cor").toLowerCase(Locale.ROOT));
                                        if (cor == null) {
                                            c.getSource().sendError(Text.literal("Cores: " + String.join(", ", CORES.keySet())));
                                            return 0;
                                        }
                                        Clans.de(p.server).criar(p, StringArgumentType.getString(c, "nome"), cor);
                                        return 1;
                                    }))));

            dispatcher.register(literal("convidar_para_clan")
                    .then(argument("jogador", EntityArgumentType.player())
                            .executes(c -> {
                                ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                                Clans.de(p.server).convidar(p, EntityArgumentType.getPlayer(c, "jogador"));
                                return 1;
                            })));

            dispatcher.register(literal("entrar_clan")
                    .then(argument("nome", StringArgumentType.word())
                            .suggests((c, b) -> CommandSource.suggestMatching(Clans.de(c.getSource().getServer()).nomes(), b))
                            .executes(c -> {
                                ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                                Clans.de(p.server).entrar(p, StringArgumentType.getString(c, "nome"));
                                return 1;
                            })));

            dispatcher.register(literal("aceitar_para_clan")
                    .executes(c -> {
                        ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                        Clans.de(p.server).aceitar(p, null);
                        return 1;
                    })
                    .then(argument("jogador", StringArgumentType.word())
                            .suggests((c, b) -> CommandSource.suggestMatching(
                                    Clans.de(c.getSource().getServer()).nomesDePedidos(c.getSource().getPlayerOrThrow().getUuid()), b))
                            .executes(c -> {
                                ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                                Clans.de(p.server).aceitar(p, StringArgumentType.getString(c, "jogador"));
                                return 1;
                            })));

            dispatcher.register(literal("sair_do_clan").executes(c -> {
                ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                Clans.de(p.server).sair(p);
                return 1;
            }));
        });
    }
}
