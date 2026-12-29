package com.storebase.service;

import com.storebase.model.PosicaoFrota;
import com.storebase.model.PosicaoFrota.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.model.DadosPublicos.Malha;
import com.storebase.repository.PosicaoFrotaRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PosicaoFrotaService {
    private static final Set<String> UFS = Set.of("AC","AL","AP","AM","BA","CE","DF","ES","GO","MA","MT","MS","MG",
            "PA","PB","PR","PE","PI","RJ","RN","RS","RO","RR","SC","SP","SE","TO");
    private final PosicaoFrotaRepository repository;
    private final VeiculoRepository veiculos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;
    private final DadosPublicosService dadosPublicos;

    public PosicaoFrotaService(PosicaoFrotaRepository repository, VeiculoRepository veiculos, EmpresaService empresas,
                              AuditoriaService auditoria, DadosPublicosService dadosPublicos) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
        this.dadosPublicos = dadosPublicos;
    }

    public List<VeiculoMapa> mapa() {
        empresas.conferirFrota();
        return repository.mapa();
    }

    public Malha malha() {
        empresas.conferirFrota();
        return dadosPublicos.malha();
    }

    public List<PosicaoFrota> historico(int veiculo) {
        empresas.conferirFrota();
        if (!repository.existeVeiculo(veiculo)) throw new IllegalArgumentException("Veículo não encontrado.");
        return repository.historico(veiculo);
    }

    @Transactional
    public PosicaoFrota registrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        Veiculo v = veiculos.travar(e.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        if (v.situacao() == Veiculo.Situacao.INATIVO) throw new IllegalArgumentException("Veículo inativo.");
        int id = repository.inserir(e, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.POSICAO_FROTA, id);
        return buscar(id, false);
    }

    @Transactional
    public PosicaoFrota cancelar(int id, Cancelamento c) {
        empresas.conferirFrota();
        String motivo = texto(c == null ? null : c.motivo(), 250, "Motivo", true);
        PosicaoFrota p = buscar(id, true);
        if (p.canceladaEm() != null) throw new IllegalArgumentException("Posição já cancelada.");
        repository.cancelar(id, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.POSICAO_FROTA, id, p.cidade(), Acao.CANCELADA,
                List.of(new Alteracao("motivo_cancelamento", null, motivo)));
        return buscar(id, false);
    }

    private PosicaoFrota buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Posição não encontrada."));
    }

    static Entrada validar(Entrada e) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.uf() == null)
            throw new IllegalArgumentException("Informe veículo e UF.");
        String uf = e.uf().strip().toUpperCase(Locale.ROOT);
        if (!UFS.contains(uf)) throw new IllegalArgumentException("UF inválida.");
        if ((e.latitude() == null) != (e.longitude() == null))
            throw new IllegalArgumentException("Informe latitude e longitude juntas.");
        BigDecimal lat = coordenada(e.latitude(), 90), lon = coordenada(e.longitude(), 180);
        return new Entrada(e.veiculoId(), uf, texto(e.cidade(), 100, "Cidade", true), texto(e.endereco(), 180, "Endereço", false),
                lat, lon, texto(e.observacoes(), 500, "Observações", false));
    }

    private static BigDecimal coordenada(BigDecimal n, int limite) {
        if (n == null) return null;
        if (n.abs().compareTo(BigDecimal.valueOf(limite)) > 0 || n.stripTrailingZeros().scale() > 6)
            throw new IllegalArgumentException("Confira as coordenadas. Use até seis casas decimais.");
        return n.setScale(6);
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }
}
