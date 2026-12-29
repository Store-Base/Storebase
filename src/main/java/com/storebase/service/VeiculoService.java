package com.storebase.service;

import com.storebase.model.Modulo;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.Contexto;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class VeiculoService {
    private final VeiculoRepository veiculos;
    private final EmpresaRepository empresas;
    private final AuditoriaService auditoria;

    public VeiculoService(VeiculoRepository veiculos, EmpresaRepository empresas, AuditoriaService auditoria) {
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    private void conferirModulo() {
        if (empresas.buscar(Contexto.empresa()).filter(e -> e.ativa() && e.modulos().contains(Modulo.FROTA)).isEmpty()) {
            throw new AccessDeniedException("Frota não está habilitada nesta empresa.");
        }
    }

    public List<Veiculo> listar() {
        conferirModulo();
        return veiculos.listar();
    }

    @Transactional
    public Veiculo cadastrar(Veiculo entrada) {
        conferirModulo();
        Veiculo novo = gravar(validar(null, entrada));
        auditoria.registrarCadastro(Entidade.VEICULO, novo.id());
        return novo;
    }

    @Transactional
    public Veiculo atualizar(int id, Veiculo entrada) {
        conferirModulo();
        Veiculo atual = veiculos.travar(id).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        if (!Objects.equals(atual.revisao(), entrada.revisao())) {
            throw new IllegalArgumentException("O veículo mudou. Atualize a lista antes de editar novamente.");
        }
        Veiculo v = validar(id, entrada);
        if (v.km() < atual.km()) {
            throw new IllegalArgumentException("A quilometragem não pode ser menor que a registrada.");
        }
        if (v.equals(atual)) return atual;
        var antes = auditoria.fotografar(Entidade.VEICULO, id);
        Veiculo salvo = gravar(v);
        auditoria.registrar(antes);
        return salvo;
    }

    private Veiculo gravar(Veiculo v) {
        try {
            return v.id() == null ? veiculos.inserir(v) : veiculos.atualizar(v);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Placa, número de frota, chassi ou Renavam já cadastrado nesta empresa.", e);
        }
    }

    static Veiculo validar(Integer id, Veiculo v) {
        String placa = obrigatorio(v.placa(), 8, "Placa").toUpperCase(Locale.ROOT);
        if (!placa.matches("[A-Z]{3}-?[0-9][0-9A-Z][0-9]{2}")) {
            throw new IllegalArgumentException("Placa inválida. Use ABC1234 ou ABC1D23.");
        }
        String frota = obrigatorio(v.numeroFrota(), 25, "Número de frota").toUpperCase(Locale.ROOT);
        String chassi = texto(v.chassi(), 17, "Chassi");
        if (chassi != null) {
            chassi = chassi.toUpperCase(Locale.ROOT);
            if (!chassi.matches("[A-HJ-NPR-Z0-9]{17}")) {
                throw new IllegalArgumentException("O chassi deve ter 17 caracteres, sem I, O ou Q.");
            }
        }
        String renavam = texto(v.renavam(), 11, "Renavam");
        if (renavam != null && !renavam.matches("[0-9]{9}|[0-9]{11}")) {
            throw new IllegalArgumentException("O Renavam deve ter 9 ou 11 dígitos.");
        }
        if (renavam != null && renavam.length() == 9) renavam = "00" + renavam;
        if (v.situacao() == null || v.km() == null || v.km() < 0) {
            throw new IllegalArgumentException("Informe a situação e uma quilometragem válida.");
        }
        if (anoInvalido(v.anoFabricacao()) || anoInvalido(v.anoModelo()) ||
                (v.anoFabricacao() != null && v.anoModelo() != null && v.anoModelo() < v.anoFabricacao())) {
            throw new IllegalArgumentException("Confira os anos de fabricação e modelo.");
        }
        if ((v.tanqueLitros() != null && v.tanqueLitros() <= 0) || (v.pbtKg() != null && v.pbtKg() <= 0)
                || (v.taraKg() != null && (v.taraKg() < 0 || (v.pbtKg() != null && v.taraKg() > v.pbtKg())))) {
            throw new IllegalArgumentException("Confira o tanque e os pesos. A tara não pode superar o PBT.");
        }
        return new Veiculo(id, placa.replace("-", ""), frota, obrigatorio(v.tipo(), 40, "Tipo"),
                obrigatorio(v.marcaModelo(), 90, "Marca e modelo"), v.anoFabricacao(), v.anoModelo(), chassi, renavam,
                texto(v.localizacao(), 100, "Localização"), texto(v.combustivel(), 40, "Combustível"),
                v.tanqueLitros(), v.pbtKg(), v.taraKg(), v.km(), v.situacao(),
                texto(v.observacoes(), 500, "Observações"), id == null ? null : v.revisao());
    }

    private static boolean anoInvalido(Integer ano) {
        return ano != null && (ano < 1886 || ano > Year.now().getValue() + 1);
    }

    private static String obrigatorio(String valor, int limite, String campo) {
        String s = texto(valor, limite, campo);
        if (s == null) throw new IllegalArgumentException("Preencha o campo " + campo + ".");
        return s;
    }

    private static String texto(String valor, int limite, String campo) {
        if (valor == null || valor.isBlank()) return null;
        String s = valor.strip();
        if (s.length() > limite) throw new IllegalArgumentException(campo + " excede " + limite + " caracteres.");
        return s;
    }
}
