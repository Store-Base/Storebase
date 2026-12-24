package com.storebase.model;

import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Vinculo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** O quadro de tarefas: as tarefas da Agenda em colunas. */
public final class Quadro {

    private Quadro() {}

    public enum Prioridade { BAIXA, NORMAL, ALTA, URGENTE }

    /** @param conclui o cartao que entra nesta coluna fica concluido */
    public record Coluna(int id, String nome, String cor, int ordem, Integer limite, boolean conclui) {
    }

    public record Etiqueta(int id, String nome, String cor) {
    }

    /**
     * @param pessoas  quem mais faz a tarefa, alem do responsavel
     * @param feitos   itens marcados, de {@code itens}
     * @param notion   endereco do cartao no Notion; nulo se nao esta la
     * @param google   esta na agenda Google de quem pede o quadro
     */
    public record Cartao(int id, String titulo, String descricao, int colunaId, double posicao, Prioridade prioridade,
                         int responsavelId, String responsavel, List<Integer> pessoas, int criadaPorId,
                         LocalDate data, LocalTime hora, Integer lembreteMinutos, Vinculo vinculoTipo,
                         Integer vinculoId, String vinculo, List<Integer> etiquetas, int itens, int feitos,
                         int comentarios, int anexos, boolean concluida, LocalDateTime concluidaEm, String notion,
                         boolean google) {
    }

    public record Item(int id, String texto, boolean feito) {
    }

    public record Comentario(int id, int usuarioId, String autor, LocalDateTime data, String texto) {
    }

    public record Anexo(int id, String nome, int tamanho, String autor, LocalDateTime data) {
    }

    /** @param quem nulo quando foi o sistema (automacao ou sincronizacao) */
    public record Registro(String quem, LocalDateTime data, String texto) {
    }

    public record Detalhe(Cartao cartao, List<Item> itens, List<Comentario> comentarios, List<Anexo> anexos,
                          List<Registro> historico) {
    }

    public record Tela(List<Coluna> colunas, List<Etiqueta> etiquetas, List<Opcao> pessoas, List<Cartao> cartoes) {
    }

    /** O que se preenche num cartao. Coluna nula: a primeira aberta. */
    public record Entrada(String titulo, String descricao, Integer colunaId, Prioridade prioridade,
                          Integer responsavelId, List<Integer> pessoas, LocalDate data, LocalTime hora,
                          Integer lembreteMinutos, Vinculo vinculoTipo, Integer vinculoId, List<Integer> etiquetas) {
    }

    /** @param antesDe cartao acima do qual soltar; nulo, no fim da coluna */
    public record Movimento(int colunaId, Integer antesDe) {
    }

    public record Automacoes(boolean concluirOs, boolean concluirConta, boolean concluirPedido,
                             boolean concluirChecklist, boolean cartaoParaOs) {
    }
}
