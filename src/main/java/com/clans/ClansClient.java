package com.clans;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ClansClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // No teclado ABNT2 a tecla Ç fica na posição do ";" americano.
        KeyBinding tecla = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.clans.abrir", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_SEMICOLON, "category.clans"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (tecla.wasPressed()) {
                if (ClientPlayNetworking.canSend(Net.Acao.ID)) ClientPlayNetworking.send(new Net.Acao(Net.LISTAR, ""));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(Net.Lista.ID, (lista, ctx) -> {
            if (lista.abrir()) ctx.client().setScreen(new TelaClans(lista.dados()));
            else if (ctx.client().currentScreen instanceof TelaClans tela) tela.atualizar(lista.dados());
        });
    }
}
