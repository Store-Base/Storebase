package com.storebase.service;

import com.storebase.model.FormaPagamento;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.FormaPagamentoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Cadastro das formas de pagamento. Nao ha exclusao: a venda antiga precisa do nome da forma. */
@Service
public class FormaPagamentoService {

    private static final int MAXIMO_PARCELAS = 12;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private FormaPagamentoRepository formaRepository;

    public List<FormaPagamento> listar() {
        return formaRepository.listar();
    }

    /** O codigo sai do nome: Vale-troca vira VALE_TROCA. */
    @Transactional
    public FormaPagamento cadastrar(FormaPagamento forma) {
        String nome = conferirNome(forma.nome(), null);
        String codigo = gerarCodigo(nome);
        if (codigo.isEmpty()) {
            throw new IllegalArgumentException("O nome da forma de pagamento precisa ter letras ou números.");
        }
        if (codigo.equals(FormaPagamento.CREDITO_DO_CLIENTE.codigo())) {
            throw new IllegalArgumentException("O crédito do cliente já é usado na própria venda. Use outro nome.");
        }
        if (codigo.equals(FormaPagamento.VARIAS) || codigo.equals(FormaPagamento.SINAL.codigo())) {
            throw new IllegalArgumentException("Este nome é usado pelo sistema. Use outro.");
        }
        formaRepository.buscar(codigo).ifPresent(outra -> {
            throw new IllegalArgumentException("O nome é parecido demais com a forma " + outra.nome()
                    + ". Use outro nome.");
        });
        FormaPagamento nova = new FormaPagamento(codigo, nome, conferirParcelas(forma.maximoParcelas(), 1), true,
                conferirPrazo(codigo, forma.aPrazo()), conferirDias(forma.diasPrazo(), 30));
        formaRepository.inserir(nova);
        auditoria.registrarCadastro(Entidade.FORMA_PAGAMENTO, codigo);
        return nova;
    }

    /** Campo nao enviado mantem o que estava gravado. */
    @Transactional
    public void atualizar(String codigo, FormaPagamento forma) {
        FormaPagamento existente = formaRepository.buscar(codigo)
                .orElseThrow(() -> new IllegalArgumentException("Forma de pagamento não encontrada: " + codigo));
        String nome = forma.nome() == null ? existente.nome() : conferirNome(forma.nome(), codigo);
        boolean ativo = forma.ativo() == null ? existente.ativo() : forma.ativo();
        if (!ativo && formaRepository.listar().stream()
                .noneMatch(outra -> outra.ativo() && !outra.codigo().equals(codigo))) {
            throw new IllegalArgumentException("Deixe ao menos uma forma de pagamento ativa.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FORMA_PAGAMENTO, codigo);
        formaRepository.atualizar(new FormaPagamento(codigo, nome,
                conferirParcelas(forma.maximoParcelas(), existente.maximoParcelas()), ativo,
                conferirPrazo(codigo, forma.aPrazo() == null ? existente.aPrazo() : forma.aPrazo()),
                conferirDias(forma.diasPrazo(), existente.diasPrazo())));
        auditoria.registrar(antes);
    }

    /** O nome para mostrar; o proprio codigo, se a forma nao esta no cadastro. */
    public String nome(String codigo) {
        if (FormaPagamento.VARIAS.equals(codigo)) {
            return "Várias formas";
        }
        if (FormaPagamento.SINAL.codigo().equals(codigo)) {
            return FormaPagamento.SINAL.nome();
        }
        return formaRepository.buscar(codigo).map(FormaPagamento::nome).orElse(codigo);
    }

    /** A forma a prazo, ou vazio para a forma a vista e para o que nao esta no cadastro. */
    public Optional<FormaPagamento> buscarAPrazo(String codigo) {
        if (FormaPagamento.SINAL.codigo().equals(codigo)) {
            return Optional.of(FormaPagamento.SINAL);
        }
        return Optional.ofNullable(codigo).flatMap(formaRepository::buscar)
                .filter(forma -> Boolean.TRUE.equals(forma.aPrazo()));
    }

    /** A baixa de uma conta usa uma forma ativa em que o dinheiro muda de mao na hora. */
    public void validarBaixa(String codigo) {
        validar(codigo, 1);
        if (buscarAPrazo(codigo).isPresent()) {
            throw new IllegalArgumentException("A baixa não pode ser feita numa forma a prazo.");
        }
    }

    /** Confere a forma e as parcelas de uma venda ou de um orcamento. */
    public void validar(String codigo, int parcelas) {
        FormaPagamento forma = Optional.ofNullable(codigo)
                .flatMap(formaRepository::buscar)
                .orElseThrow(() -> new IllegalArgumentException("Forma de pagamento inválida."));
        if (!forma.ativo()) {
            throw new IllegalArgumentException("A forma de pagamento " + forma.nome() + " está desativada.");
        }
        if (parcelas > 1 && forma.maximoParcelas() == 1) {
            throw new IllegalArgumentException("Pagamentos em " + forma.nome() + " não podem ser parcelados.");
        }
        if (parcelas < 1 || parcelas > forma.maximoParcelas()) {
            throw new IllegalArgumentException("O número de parcelas em " + forma.nome()
                    + " deve ficar entre 1 e " + forma.maximoParcelas() + ".");
        }
    }

    private String conferirNome(String nome, String codigo) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Informe o nome da forma de pagamento.");
        }
        String limpo = nome.trim();
        if (limpo.length() > 50) {
            throw new IllegalArgumentException("O nome da forma de pagamento deve ter até 50 caracteres.");
        }
        formaRepository.listar().stream()
                .filter(outra -> outra.nome().equalsIgnoreCase(limpo) && !outra.codigo().equals(codigo))
                .findFirst().ifPresent(outra -> {
                    throw new IllegalArgumentException("Já existe a forma de pagamento " + outra.nome()
                            + (outra.ativo() ? "." : ", desativada. Ative essa forma em vez de criar outra."));
                });
        return limpo;
    }

    private static int conferirParcelas(Integer parcelas, int padrao) {
        int maximo = parcelas == null ? padrao : parcelas;
        if (maximo < 1 || maximo > MAXIMO_PARCELAS) {
            throw new IllegalArgumentException("O máximo de parcelas deve ficar entre 1 e " + MAXIMO_PARCELAS + ".");
        }
        return maximo;
    }

    private static boolean conferirPrazo(String codigo, Boolean aPrazo) {
        if (Boolean.TRUE.equals(aPrazo) && codigo.equals("DINHEIRO")) {
            throw new IllegalArgumentException("Dinheiro é sempre à vista. Crie outra forma para a venda a prazo.");
        }
        return Boolean.TRUE.equals(aPrazo);
    }

    private static int conferirDias(Integer dias, Integer padrao) {
        int valor = dias != null ? dias : padrao == null ? 30 : padrao;
        if (valor < 1 || valor > 365) {
            throw new IllegalArgumentException("O prazo deve ficar entre 1 e 365 dias.");
        }
        return valor;
    }

    private static String gerarCodigo(String nome) {
        return Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
    }
}
