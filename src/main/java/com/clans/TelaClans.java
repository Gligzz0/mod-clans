package com.clans;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class TelaClans extends Screen {
    private static final int LINHA = 26, TOPO = 40;
    private NbtList clans;
    private int pagina = 0;

    public TelaClans(NbtCompound dados) {
        super(Text.literal("Clãs do mapa"));
        clans = dados.getList("clans", NbtElement.COMPOUND_TYPE);
    }

    public void atualizar(NbtCompound dados) {
        clans = dados.getList("clans", NbtElement.COMPOUND_TYPE);
        clearAndInit();
    }

    private int porPagina() { return Math.max(1, (height - TOPO - 40) / LINHA); }

    @Override
    protected void init() {
        int paginas = Math.max(1, (clans.size() + porPagina() - 1) / porPagina());
        pagina = Math.min(pagina, paginas - 1);
        int inicio = pagina * porPagina();

        for (int i = inicio; i < Math.min(clans.size(), inicio + porPagina()); i++) {
            NbtCompound c = clans.getCompound(i);
            boolean meu = c.getBoolean("meu"), pedido = c.getBoolean("pedido");
            String nome = c.getString("nome");
            ButtonWidget botao = ButtonWidget.builder(
                            Text.literal(meu ? "Sair" : pedido ? "Aguardando" : "Entrar"),
                            b -> ClientPlayNetworking.send(new Net.Acao(meu ? Net.SAIR : Net.ENTRAR, nome)))
                    .dimensions(width / 2 + 70, TOPO + (i - inicio) * LINHA, 80, 20).build();
            botao.active = meu || !pedido;
            addDrawableChild(botao);
        }

        if (paginas > 1) {
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { pagina = Math.max(0, pagina - 1); clearAndInit(); })
                    .dimensions(width / 2 - 60, height - 30, 40, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { pagina++; clearAndInit(); })
                    .dimensions(width / 2 + 20, height - 30, 40, 20).build());
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFFFFF);
        if (clans.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Nenhum clã criado ainda.", width / 2, TOPO + 10, 0xAAAAAA);
        }
        int inicio = pagina * porPagina();
        for (int i = inicio; i < Math.min(clans.size(), inicio + porPagina()); i++) {
            NbtCompound c = clans.getCompound(i);
            int y = TOPO + (i - inicio) * LINHA;
            Formatting cor = Formatting.byName(c.getString("cor"));
            Text nome = Text.literal(c.getString("nome") + (c.getBoolean("meu") ? " (seu clã)" : ""))
                    .formatted(cor == null ? Formatting.WHITE : cor);
            ctx.drawTextWithShadow(textRenderer, nome, width / 2 - 150, y + 1, 0xFFFFFF);
            ctx.drawTextWithShadow(textRenderer, "Dono: " + c.getString("dono") + "  |  Membros: " + c.getInt("membros"),
                    width / 2 - 150, y + 11, 0xAAAAAA);
        }
    }

    @Override
    public boolean shouldPause() { return false; }
}
