package com.storebase.service;

import com.storebase.model.DespesaFixa;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.DespesaFixaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class DespesaFixaService {

    @Autowired
    private DespesaFixaRepository repository;

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private FornecedorService fornecedorService;

    @Autowired
    private AuditoriaService auditoria;

    public List<DespesaFixa> listar() {
        return repository.listar();
    }

    public void lancarPendentes() {
        repository.lancarPendentes();
    }

    @Transactional
    public void cadastrar(DespesaFixa dados, int funcionarioId) {
        DespesaFixa despesa = conferir(0, dados);
        int id = repository.inserir(despesa, data(despesa.inicio()), data(despesa.fim()), funcionarioId);
        auditoria.registrarCadastro(Entidade.DESPESA_FIXA, id);
        repository.lancarPendentes();
    }

    /** Muda so o que ainda vai ser lancado; as contas ja lancadas ficam como estao. */
    @Transactional
    public void atualizar(int id, DespesaFixa dados) {
        DespesaFixa atual = repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Despesa fixa não encontrada."));
        DespesaFixa despesa = conferir(id, dados);
        // Ao religar, os meses em que ficou parada nao sao cobrados.
        String agora = YearMonth.now().toString();
        if (!atual.ativo() && despesa.ativo() && despesa.inicio().compareTo(agora) < 0) {
            despesa = new DespesaFixa(id, despesa.descricao(), despesa.fornecedorId(), null, despesa.planoContaId(),
                    despesa.valor(), despesa.diaVencimento(), agora, despesa.fim(), true);
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.DESPESA_FIXA, id);
        repository.atualizar(despesa, data(despesa.inicio()), data(despesa.fim()));
        auditoria.registrar(antes);
        repository.lancarPendentes();
    }

    private DespesaFixa conferir(int id, DespesaFixa d) {
        String descricao = TextoUtil.limitar(d.descricao(), 160);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva a despesa.");
        }
        if (d.planoContaId() == null) {
            throw new IllegalArgumentException("Escolha o tipo da despesa.");
        }
        planoService.conferirTipo(d.planoContaId());
        if (d.fornecedorId() != null) {
            fornecedorService.buscar(d.fornecedorId());
        }
        BigDecimal valor = Dinheiro.arredondar(d.valor());
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("O valor deve ser maior que zero.");
        }
        if (d.diaVencimento() == null || d.diaVencimento() < 1 || d.diaVencimento() > 31) {
            throw new IllegalArgumentException("O dia do vencimento vai de 1 a 31.");
        }
        LocalDate inicio = PlanoContaService.mes(d.inicio());
        LocalDate fim = PlanoContaService.mes(d.fim());
        if (inicio == null) {
            throw new IllegalArgumentException("Informe o primeiro mês.");
        }
        if (inicio.isBefore(LocalDate.now().minusYears(2).withDayOfMonth(1))) {
            throw new IllegalArgumentException("O primeiro mês pode ser de no máximo 2 anos atrás.");
        }
        if (fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("O último mês vem depois do primeiro.");
        }
        return new DespesaFixa(id, descricao, d.fornecedorId(), null, d.planoContaId(), valor, d.diaVencimento(),
                d.inicio().trim(), fim == null ? null : d.fim().trim(), d.ativo() == null || d.ativo());
    }

    private static Date data(String mes) {
        LocalDate dia = PlanoContaService.mes(mes);
        return dia == null ? null : Date.valueOf(dia);
    }
}
