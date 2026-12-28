package com.storebase.model;

import com.storebase.security.Tela;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** A central de avisos e o resumo do dia. */
public final class CentralAvisos {

    private CentralAvisos() {}

    /** @param telas quem tem uma delas ve; vazia, a regra vem do proprio aviso (ou so o administrador, no backup) */
    public enum Tipo {
        CONTA_PAGAR("Contas a pagar", "/pagar", List.of(Tela.CONTAS_PAGAR)),
        CONTA_RECEBER("Contas a receber", "/receber", List.of(Tela.CONTAS_RECEBER)),
        ESTOQUE("Estoque baixo", "/estoque", List.of(Tela.ESTOQUE, Tela.PRODUTOS)),
        ORCAMENTO("Orçamentos perto de vencer", "/orcamentos", List.of(Tela.ORCAMENTOS)),
        ORDEM_SERVICO("Ordens de serviço", "/ordens-servico", List.of(Tela.ORDENS_SERVICO)),
        LEMBRETE_ITEM("Lembretes de itens de clientes", "/itens-cliente", List.of(Tela.ITENS_CLIENTE)),
        VENDA_REPETIDA("Vendas que se repetem", "/vendas/repetidas", List.of(Tela.VENDAS_REPETIDAS)),
        CONSUMO("Contas de consumo acima do limite", "/consumo", List.of(Tela.CONTAS_CONSUMO)),
        MARCO("Marcos do negócio", "/marcos", List.of(Tela.MARCOS)),
        DATA_COMERCIAL("Datas comerciais", "/datas-comerciais", List.of(Tela.DATAS_COMERCIAIS)),
        AUTOMACAO("Automações", "/automacoes", List.of()),
        RELATORIO("Relatórios gravados sozinhos", "/automacoes", List.of(Tela.AUTOMACOES)),
        BACKUP("Backup", "/backup", List.of());

        private final String titulo;
        private final String caminho;
        private final List<Tela> telas;

        Tipo(String titulo, String caminho, List<Tela> telas) {
            this.titulo = titulo;
            this.caminho = caminho;
            this.telas = telas;
        }

        public String titulo() { return titulo; }
        public String caminho() { return caminho; }
        public List<Tela> telas() { return telas; }
    }

    /** Um aviso a gravar. A chave identifica o registro e a situacao, para nao repetir. */
    public record Novo(Tipo tipo, String chave, String titulo, String texto, String caminho, List<Tela> telas,
                       List<Integer> usuarios) {

        public Novo(Tipo tipo, String chave, String titulo, String texto) {
            this(tipo, chave, titulo, texto, tipo.caminho(), tipo.telas(), List.of());
        }
    }

    public record Aviso(int id, Tipo tipo, String titulo, String texto, String caminho, LocalDateTime criadoEm,
                        boolean lido) {
    }

    /**
     * @param destinatarios funcionarios que recebem; vazia, todos os que tem acesso
     * @param emails        enderecos, separados por virgula
     * @param hora          quando sai pelo Telegram e por e-mail
     */
    public record Regra(Tipo tipo, String titulo, boolean ligado, boolean telegram, boolean email, int hora,
                        List<Integer> destinatarios, String emails) {
    }

    public record Configuracao(List<Regra> regras, List<Agenda.Opcao> pessoas, boolean telegramLigado,
                               boolean emailDisponivel) {
    }

    public record Secao(String titulo, List<String> linhas, String caminho) {
    }

    /** @param mostrar so na primeira entrada do dia, ligado e com o que dizer */
    public record Resumo(boolean mostrar, boolean desligado, LocalDate dia, List<Secao> secoes) {
    }
}
