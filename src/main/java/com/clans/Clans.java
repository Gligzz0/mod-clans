package com.clans;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

import java.util.*;

/** Todos os clãs do mundo, salvos junto com o mapa. */
public class Clans extends PersistentState {
    public static class Clan {
        String nome;
        Formatting cor;
        UUID dono;
        final LinkedHashMap<UUID, String> membros = new LinkedHashMap<>();
        final LinkedHashMap<UUID, String> pedidos = new LinkedHashMap<>();
        final LinkedHashMap<UUID, String> convites = new LinkedHashMap<>();
        String equipe() { return "clan_" + nome.toLowerCase(Locale.ROOT); }
    }

    private final LinkedHashMap<String, Clan> clans = new LinkedHashMap<>();
    private static final Type<Clans> TIPO = new Type<>(Clans::new, Clans::ler, null);

    public static Clans de(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TIPO, "clans_mod");
    }

    public Clan porNome(String nome) { return clans.get(nome.toLowerCase(Locale.ROOT)); }

    public Clan de(UUID jogador) {
        for (Clan c : clans.values()) if (c.membros.containsKey(jogador)) return c;
        return null;
    }

    private static void msg(ServerPlayerEntity p, String texto, Formatting cor) {
        p.sendMessage(Text.literal(texto).formatted(cor));
    }

    private static Text botao(String rotulo, String comando) {
        return Text.literal(rotulo).styled(s -> s.withColor(Formatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, comando)));
    }

    public void criar(ServerPlayerEntity p, String nome, Formatting cor) {
        if (nome.length() > 16) { msg(p, "O nome pode ter no máximo 16 letras.", Formatting.RED); return; }
        if (porNome(nome) != null) { msg(p, "Já existe um clã com esse nome.", Formatting.RED); return; }
        sairSilencioso(p.server, p.getUuid());
        Clan c = new Clan();
        c.nome = nome;
        c.cor = cor;
        c.dono = p.getUuid();
        clans.put(nome.toLowerCase(Locale.ROOT), c);
        adicionar(p.server, c, p.getUuid(), p.getNameForScoreboard());
        msg(p, "Clã " + nome + " criado!", cor);
    }

    public void convidar(ServerPlayerEntity dono, ServerPlayerEntity alvo) {
        Clan c = de(dono.getUuid());
        if (c == null || !c.dono.equals(dono.getUuid())) { msg(dono, "Só o dono de um clã pode convidar.", Formatting.RED); return; }
        if (c.membros.containsKey(alvo.getUuid())) { msg(dono, "Essa pessoa já está no clã.", Formatting.RED); return; }
        c.convites.put(alvo.getUuid(), alvo.getNameForScoreboard());
        markDirty();
        msg(dono, "Convite enviado para " + alvo.getNameForScoreboard() + ".", Formatting.GREEN);
        alvo.sendMessage(Text.literal("Você foi convidado para o clã " + c.nome + " ")
                .append(botao("[ENTRAR]", "/entrar_clan " + c.nome)));
    }

    /** Com convite, entra direto. Sem convite, vira um pedido para o dono. */
    public void entrar(ServerPlayerEntity p, String nome) {
        Clan c = porNome(nome);
        if (c == null) { msg(p, "Esse clã não existe.", Formatting.RED); return; }
        if (c.membros.containsKey(p.getUuid())) { msg(p, "Você já está nesse clã.", Formatting.RED); return; }
        if (c.convites.containsKey(p.getUuid())) {
            sairSilencioso(p.server, p.getUuid());
            adicionar(p.server, c, p.getUuid(), p.getNameForScoreboard());
            msg(p, "Você entrou no clã " + c.nome + "!", c.cor);
            return;
        }
        c.pedidos.put(p.getUuid(), p.getNameForScoreboard());
        markDirty();
        msg(p, "Pedido enviado. Espere o dono aceitar.", Formatting.YELLOW);
        avisarDono(p.server, c, p.getNameForScoreboard());
    }

    private void avisarDono(MinecraftServer server, Clan c, String quem) {
        ServerPlayerEntity dono = server.getPlayerManager().getPlayer(c.dono);
        if (dono != null) dono.sendMessage(Text.literal(quem + " quer entrar no seu clã ")
                .append(botao("[ACEITAR]", "/aceitar_para_clan " + quem)));
    }

    public void aceitar(ServerPlayerEntity dono, String quem) {
        Clan c = de(dono.getUuid());
        if (c == null || !c.dono.equals(dono.getUuid())) { msg(dono, "Só o dono de um clã pode aceitar.", Formatting.RED); return; }
        if (c.pedidos.isEmpty()) { msg(dono, "Não há pedidos.", Formatting.YELLOW); return; }
        if (quem == null && c.pedidos.size() > 1) {
            msg(dono, "Pedidos: " + String.join(", ", c.pedidos.values()) + ". Use /aceitar_para_clan <nome>", Formatting.YELLOW);
            return;
        }
        for (Map.Entry<UUID, String> e : c.pedidos.entrySet()) {
            if (quem != null && !e.getValue().equalsIgnoreCase(quem)) continue;
            UUID id = e.getKey();
            String nome = e.getValue();
            sairSilencioso(dono.server, id);
            adicionar(dono.server, c, id, nome);
            msg(dono, nome + " entrou no clã!", Formatting.GREEN);
            ServerPlayerEntity novo = dono.server.getPlayerManager().getPlayer(id);
            if (novo != null) msg(novo, "Você foi aceito no clã " + c.nome + "!", c.cor);
            return;
        }
        msg(dono, "Essa pessoa não pediu para entrar.", Formatting.RED);
    }

    public List<String> nomesDePedidos(UUID dono) {
        Clan c = de(dono);
        return c != null && c.dono.equals(dono) ? List.copyOf(c.pedidos.values()) : List.of();
    }

    public List<String> nomes() { return clans.values().stream().map(c -> c.nome).toList(); }

    public void sair(ServerPlayerEntity p) {
        if (de(p.getUuid()) == null) { msg(p, "Você não está em um clã.", Formatting.RED); return; }
        sairSilencioso(p.server, p.getUuid());
        msg(p, "Você saiu do clã.", Formatting.YELLOW);
    }

    private void adicionar(MinecraftServer server, Clan c, UUID id, String nome) {
        c.membros.put(id, nome);
        for (Clan outro : clans.values()) { outro.pedidos.remove(id); outro.convites.remove(id); }
        aplicarEquipe(server, c, nome);
        markDirty();
    }

    /** Se o dono sai, o membro mais antigo assume. Clã vazio é apagado. */
    private void sairSilencioso(MinecraftServer server, UUID id) {
        Clan c = de(id);
        if (c == null) return;
        String nome = c.membros.remove(id);
        Scoreboard sb = server.getScoreboard();
        Team equipe = sb.getTeam(c.equipe());
        if (equipe != null && sb.getScoreHolderTeam(nome) == equipe) sb.removeScoreHolderFromTeam(nome, equipe);
        if (c.membros.isEmpty()) {
            clans.remove(c.nome.toLowerCase(Locale.ROOT));
            if (equipe != null) sb.removeTeam(equipe);
        } else if (c.dono.equals(id)) {
            c.dono = c.membros.keySet().iterator().next();
        }
        markDirty();
    }

    /** O nome acima da cabeça usa as equipes do próprio Minecraft. */
    private void aplicarEquipe(MinecraftServer server, Clan c, String jogador) {
        Scoreboard sb = server.getScoreboard();
        Team equipe = sb.getTeam(c.equipe());
        if (equipe == null) equipe = sb.addTeam(c.equipe());
        equipe.setColor(c.cor);
        equipe.setPrefix(Text.literal("[" + c.nome + "] ").formatted(c.cor));
        sb.addScoreHolderToTeam(jogador, equipe);
    }

    public void aoConectar(ServerPlayerEntity p) {
        Clan c = de(p.getUuid());
        if (c == null) return;
        c.membros.put(p.getUuid(), p.getNameForScoreboard());
        aplicarEquipe(p.server, c, p.getNameForScoreboard());
        markDirty();
        if (c.dono.equals(p.getUuid())) c.pedidos.values().forEach(n -> avisarDono(p.server, c, n));
    }

    public NbtCompound paraTela(UUID jogador) {
        NbtList lista = new NbtList();
        for (Clan c : clans.values()) {
            NbtCompound n = new NbtCompound();
            n.putString("nome", c.nome);
            n.putString("cor", c.cor.getName());
            n.putString("dono", c.membros.getOrDefault(c.dono, "?"));
            n.putInt("membros", c.membros.size());
            n.putBoolean("meu", c.membros.containsKey(jogador));
            n.putBoolean("pedido", c.pedidos.containsKey(jogador));
            lista.add(n);
        }
        NbtCompound raiz = new NbtCompound();
        raiz.put("clans", lista);
        return raiz;
    }

    private static NbtList salvarMapa(Map<UUID, String> mapa) {
        NbtList lista = new NbtList();
        mapa.forEach((id, nome) -> {
            NbtCompound n = new NbtCompound();
            n.putUuid("id", id);
            n.putString("nome", nome);
            lista.add(n);
        });
        return lista;
    }

    private static void lerMapa(NbtCompound origem, String chave, Map<UUID, String> destino) {
        for (NbtElement e : origem.getList(chave, NbtElement.COMPOUND_TYPE)) {
            NbtCompound n = (NbtCompound) e;
            destino.put(n.getUuid("id"), n.getString("nome"));
        }
    }

    @Override
    public NbtCompound writeNbt(NbtCompound raiz, RegistryWrapper.WrapperLookup registros) {
        NbtList lista = new NbtList();
        for (Clan c : clans.values()) {
            NbtCompound n = new NbtCompound();
            n.putString("nome", c.nome);
            n.putString("cor", c.cor.getName());
            n.putUuid("dono", c.dono);
            n.put("membros", salvarMapa(c.membros));
            n.put("pedidos", salvarMapa(c.pedidos));
            n.put("convites", salvarMapa(c.convites));
            lista.add(n);
        }
        raiz.put("clans", lista);
        return raiz;
    }

    private static Clans ler(NbtCompound raiz, RegistryWrapper.WrapperLookup registros) {
        Clans estado = new Clans();
        for (NbtElement e : raiz.getList("clans", NbtElement.COMPOUND_TYPE)) {
            NbtCompound n = (NbtCompound) e;
            Clan c = new Clan();
            c.nome = n.getString("nome");
            c.cor = Formatting.byName(n.getString("cor"));
            if (c.cor == null) c.cor = Formatting.WHITE;
            c.dono = n.getUuid("dono");
            lerMapa(n, "membros", c.membros);
            lerMapa(n, "pedidos", c.pedidos);
            lerMapa(n, "convites", c.convites);
            estado.clans.put(c.nome.toLowerCase(Locale.ROOT), c);
        }
        return estado;
    }
}
