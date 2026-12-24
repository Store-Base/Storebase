package com.storebase.service;

import com.storebase.model.Chat;
import com.storebase.model.Funcionario;
import com.storebase.repository.ChatRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.security.Tela;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Chat entre funcionarios. Quem pergunta e sempre o dono do token, e so enxerga as proprias conversas. */
@Service
public class ChatService {

    private static final int TAMANHO = 2000;
    private static final int POR_PAGINA = 100;

    @Autowired
    private ChatRepository repository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private ChaveChat chave;

    /** Quem tem o chat, mais quem ja conversou e saiu. As conversas mais recentes no alto. */
    public List<Chat.Conversa> conversas(int eu) {
        Map<Integer, ChatRepository.Resumo> resumos = repository.resumos(eu).stream()
                .collect(Collectors.toMap(ChatRepository.Resumo::outroId, Function.identity()));
        List<Chat.Conversa> conversas = new ArrayList<>();
        for (Funcionario funcionario : funcionarioRepository.listarTodos()) {
            if (funcionario.getId() != eu && temChat(funcionario)) {
                ChatRepository.Resumo resumo = resumos.remove(funcionario.getId());
                conversas.add(new Chat.Conversa(funcionario.getId(), funcionario.getNome(), true,
                        resumo == null ? null : resumo.ultimaEm(), resumo == null ? 0 : resumo.naoLidas()));
            }
        }
        resumos.values().forEach(resumo -> conversas.add(new Chat.Conversa(resumo.outroId(), resumo.nome(), false,
                resumo.ultimaEm(), resumo.naoLidas())));
        conversas.sort(Comparator
                .comparing(Chat.Conversa::ultimaEm, Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                .thenComparing(Chat.Conversa::nome, String.CASE_INSENSITIVE_ORDER));
        return conversas;
    }

    /** @param antesDe nulo traz as mais novas */
    public Chat.Pagina mensagens(int eu, int outro, Long antesDe) {
        List<Chat.Cifrada> gravadas = repository.mensagens(eu, outro, antesDe == null ? Long.MAX_VALUE : antesDe,
                POR_PAGINA + 1);
        boolean maisAntigas = gravadas.size() > POR_PAGINA;
        List<Chat.Mensagem> abertas = gravadas.stream().skip(maisAntigas ? 1 : 0).map(mensagem -> {
            String texto = chave.decifrar(mensagem.conteudo(), contexto(mensagem.deId(), mensagem.paraId()))
                    .orElse(null);
            return new Chat.Mensagem(mensagem.id(), mensagem.deId() == eu, texto, mensagem.enviadaEm(),
                    mensagem.lida(), texto == null);
        }).toList();
        return new Chat.Pagina(abertas, maisAntigas);
    }

    @Transactional
    public void enviar(int eu, int outro, String texto) {
        if (eu == outro) {
            throw new IllegalArgumentException("Escolha outra pessoa.");
        }
        funcionarioRepository.buscarPorId(outro).filter(ChatService::temChat).orElseThrow(
                () -> new IllegalArgumentException("Esta pessoa não está no chat."));
        String limpo = TextoUtil.limitar(texto, TAMANHO);
        if (limpo == null) {
            throw new IllegalArgumentException("Escreva a mensagem.");
        }
        repository.inserir(eu, outro, chave.cifrar(limpo, contexto(eu, outro)));
    }

    public void marcarLidas(int eu, int outro, long ate) {
        repository.marcarLidas(eu, outro, ate);
    }

    public Chat.NaoLidas naoLidas(int eu) {
        return repository.naoLidas(eu);
    }

    private static boolean temChat(Funcionario funcionario) {
        return funcionario.getTelas().contains(Tela.CHAT);
    }

    private static String contexto(int de, int para) {
        return de + ">" + para;
    }
}
