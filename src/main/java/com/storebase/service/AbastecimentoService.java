package com.storebase.service;

import com.storebase.model.Abastecimento;
import com.storebase.model.Abastecimento.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.repository.AbastecimentoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class AbastecimentoService {
    private final AbastecimentoRepository repository;
    private final VeiculoRepository veiculos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public AbastecimentoService(AbastecimentoRepository repository, VeiculoRepository veiculos,
                               EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    public Opcoes opcoes() {
        empresas.conferirFrota();
        return new Opcoes(repository.veiculos(), repository.motoristas());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Historico historico(int veiculoId, LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw new IllegalArgumentException("Confira o período.");
        if (repository.veiculos().stream().noneMatch(v -> v.id() == veiculoId))
            throw new IllegalArgumentException("Veículo não encontrado.");
        return calcular(repository.ate(veiculoId, fim), inicio, fim);
    }

    @Transactional
    public Abastecimento cadastrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        Veiculo v = travarVeiculo(e.veiculoId());
        if (v.situacao() == Veiculo.Situacao.INATIVO) throw new IllegalArgumentException("Veículo inativo.");
        if (e.motoristaId() != null && !repository.motoristaAtivo(e.motoristaId()))
            throw new IllegalArgumentException("Motorista não encontrado ou inativo.");
        if (!repository.ordemValida(e))
            throw new IllegalArgumentException("A quilometragem não corresponde às datas dos abastecimentos anteriores ou posteriores.");
        BigDecimal total = Dinheiro.vezes(e.precoLitro(), e.litros());
        if (total.signum() <= 0) throw new IllegalArgumentException("O total precisa ser de pelo menos R$ 0,01.");
        int id;
        try {
            id = repository.inserir(e, total, UsuarioAtual.id());
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("Já existe um abastecimento ativo com esses dados.", ex);
        }
        auditoria.registrarCadastro(Entidade.ABASTECIMENTO, id);
        if (e.km() > v.km()) {
            var antes = auditoria.fotografar(Entidade.VEICULO, v.id());
            veiculos.atualizarKm(v.id(), e.km());
            auditoria.registrar(antes);
        }
        return buscar(id);
    }

    @Transactional
    public Abastecimento cancelar(int id, Cancelamento c) {
        empresas.conferirFrota();
        String motivo = texto(c == null ? null : c.motivo(), 250, "Motivo", true);
        Abastecimento a = buscar(id);
        travarVeiculo(a.veiculoId());
        if (!repository.cancelar(id, motivo, UsuarioAtual.id()))
            throw new IllegalArgumentException("Abastecimento já cancelado.");
        auditoria.registrarAcontecimento(Entidade.ABASTECIMENTO, id, a.posto(), Acao.CANCELADA,
                List.of(new Alteracao("motivo_cancelamento", null, motivo)));
        // A leitura do hodômetro é um fato separado. O cancelamento não reduz o km do cadastro.
        return buscar(id);
    }

    private Veiculo travarVeiculo(int id) {
        return veiculos.travar(id).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
    }

    private Abastecimento buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Abastecimento não encontrado."));
    }

    static Entrada validar(Entrada e) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.data() == null
                || e.data().isAfter(LocalDate.now()) || e.km() == null || e.km() < 0 || e.tanqueCheio() == null)
            throw new IllegalArgumentException("Informe veículo, data até hoje, quilometragem e se o tanque ficou cheio.");
        BigDecimal litros = positivo(e.litros(), 3, new BigDecimal("100000"), "Litros");
        BigDecimal preco = positivo(e.precoLitro(), 4, new BigDecimal("1000"), "Preço por litro");
        return new Entrada(e.veiculoId(), e.motoristaId(), e.data(), e.km(),
                texto(e.combustivel(), 40, "Combustível", true).toUpperCase(Locale.ROOT), litros, preco, e.tanqueCheio(),
                texto(e.posto(), 100, "Posto", true), texto(e.comprovante(), 80, "Comprovante", false),
                texto(e.observacoes(), 500, "Observações", false));
    }

    private static BigDecimal positivo(BigDecimal valor, int casas, BigDecimal limite, String campo) {
        if (valor == null || valor.signum() <= 0 || valor.compareTo(limite) > 0
                || valor.stripTrailingZeros().scale() > casas)
            throw new IllegalArgumentException(campo + ": informe valor positivo dentro do limite e com até " + casas + " casas decimais.");
        return valor.setScale(casas);
    }

    private static String texto(String valor, int limite, String campo, boolean obrigatorio) {
        String s = valor == null ? "" : valor.strip();
        if ((obrigatorio && s.isEmpty()) || s.length() > limite)
            throw new IllegalArgumentException("Confira o campo " + campo + ".");
        return s.isEmpty() ? null : s;
    }

    /** Histórico ordenado por data, km e id. Um ciclo conta na data do segundo tanque cheio. */
    static Historico calcular(List<Abastecimento> historico, LocalDate inicio, LocalDate fim) {
        List<Abastecimento> periodo = new ArrayList<>();
        BigDecimal litros = BigDecimal.ZERO, gasto = BigDecimal.ZERO, litrosMedidos = BigDecimal.ZERO,
                custoMedido = BigDecimal.ZERO, litrosCiclo = BigDecimal.ZERO, custoCiclo = BigDecimal.ZERO;
        long quantidade = 0, kmMedidos = 0, ciclos = 0;
        Integer inicioKm = null;
        for (Abastecimento a : historico) {
            if (a.data().isAfter(fim)) break;
            boolean noPeriodo = !a.data().isBefore(inicio);
            if (noPeriodo) periodo.add(a);
            if (a.canceladoEm() != null) continue;
            if (noPeriodo) {
                quantidade++;
                litros = litros.add(a.litros());
                gasto = gasto.add(a.total());
            }
            if (inicioKm != null) {
                litrosCiclo = litrosCiclo.add(a.litros());
                custoCiclo = custoCiclo.add(a.total());
            }
            if (!a.tanqueCheio()) continue;
            if (inicioKm == null || a.km() > inicioKm) {
                if (inicioKm != null && noPeriodo) {
                    kmMedidos += a.km() - inicioKm;
                    litrosMedidos = litrosMedidos.add(litrosCiclo);
                    custoMedido = custoMedido.add(custoCiclo);
                    ciclos++;
                }
                inicioKm = a.km();
                litrosCiclo = BigDecimal.ZERO;
                custoCiclo = BigDecimal.ZERO;
            }
        }
        Collections.reverse(periodo);
        return new Historico(periodo, new Resumo(quantidade, litros, gasto, razao(gasto, litros, 4),
                kmMedidos, litrosMedidos, ciclos, razao(BigDecimal.valueOf(kmMedidos), litrosMedidos, 2),
                razao(custoMedido, BigDecimal.valueOf(kmMedidos), 2)));
    }

    private static BigDecimal razao(BigDecimal a, BigDecimal b, int casas) {
        return b.signum() > 0 ? a.divide(b, casas, RoundingMode.HALF_UP) : null;
    }
}
