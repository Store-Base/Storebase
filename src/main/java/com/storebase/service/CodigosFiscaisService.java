package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.CodigosVenda;
import com.storebase.model.Emitente;
import com.storebase.model.Produto;
import com.storebase.model.RegimeTributario;
import com.storebase.model.SimulacaoEntrada;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.CodigosFiscais;
import com.storebase.util.CodigosFiscais.Cfop;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * CFOP e CST de cada item da venda. O informado na venda vale sobre o do produto, e o que nao combina
 * bloqueia. Sem os dados da loja nao ha regime para conferir, e a venda sai sem os codigos.
 */
@Service
public class CodigosFiscaisService {

    private static final int INDICADOR_NAO_CONTRIBUINTE = 9;
    private static final int TAMANHO_CPF = 11;
    /** Dao credito ao cliente e exigem informar quanto: so entram se o produto ou a pessoa pedir. */
    private static final Set<String> COM_CREDITO = Set.of("101", "201");

    @Autowired
    private com.storebase.repository.ClienteEnderecoRepository enderecoRepository;

    @Autowired
    private EmitenteRepository emitenteRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    /** @param naoContribuinte a venda avulsa conta como de nao contribuinte */
    private record Contexto(int crt, boolean interestadual, boolean naoContribuinte) {

        boolean usaCsosn() {
            return RegimeTributario.usaCsosn(crt);
        }

        boolean mei() {
            return crt == RegimeTributario.CRT_MEI;
        }

        boolean permite(Cfop cfop) {
            return !mei() || CodigosFiscais.permitidoAoMei(cfop);
        }

        boolean permite(Cfop cfop, String cst) {
            return cfop.aceita(cst, naoContribuinte) && (!mei() || CodigosFiscais.permitidoAoMei(cfop, cst));
        }

        String nomeCst() {
            return usaCsosn() ? "CSOSN" : "CST";
        }
    }

    /** Lista para o cadastro do produto: dentro do estado e para qualquer cliente. */
    public CodigosVenda listar() {
        return emitenteRepository.buscar()
                .map(emitente -> montar(new Contexto(emitente.crt(), false, false), List.of()))
                .orElseGet(CodigosFiscaisService::semDados);
    }

    public CodigosVenda conferir(SimulacaoEntrada entrada) {
        List<SimulacaoEntrada.Item> itens = entrada.itens() == null ? List.of() : entrada.itens();
        return buscarContexto(entrada.clienteId(), entrada.entrega(), entrada.enderecoId())
                .map(contexto -> montar(contexto, itens.stream()
                        .map(item -> resolver(contexto, buscarProduto(item.produtoId()), item.cfop(), item.cst()))
                        .toList()))
                .orElseGet(CodigosFiscaisService::semDados);
    }

    private static CodigosVenda semDados() {
        return new CodigosVenda(false, false, false, List.of(), List.of(), List.of());
    }

    private Produto buscarProduto(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("Informe o produto de cada item.");
        }
        return produtoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado com id: " + id));
    }

    private Optional<Contexto> buscarContexto(Integer clienteId, boolean entrega, Integer enderecoId) {
        Optional<Emitente> emitente = emitenteRepository.buscar();
        if (emitente.isEmpty()) {
            return Optional.empty();
        }
        Cliente cliente = clienteId == null ? null : clienteRepository.buscarPorId(clienteId)
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado com id: " + clienteId));
        cliente = enderecoRepository.aplicar(cliente, enderecoId);
        boolean outroEstado = entrega && cliente != null && cliente.getUf() != null && !cliente.getUf().isBlank()
                && !cliente.getUf().equalsIgnoreCase(emitente.get().uf());
        return Optional.of(new Contexto(emitente.get().crt(), outroEstado, naoContribuinte(cliente)));
    }

    /** Sem o indicador preenchido, CPF conta como nao contribuinte e CNPJ fica sem bloqueio. */
    private static boolean naoContribuinte(Cliente cliente) {
        if (cliente == null) {
            return true;
        }
        if (cliente.getIndicadorIe() != null) {
            return cliente.getIndicadorIe() == INDICADOR_NAO_CONTRIBUINTE;
        }
        return cliente.getCpf() != null && cliente.getCpf().length() == TAMANHO_CPF;
    }

    private static CodigosVenda montar(Contexto contexto, List<CodigosVenda.Item> itens) {
        List<CodigosVenda.Cst> csts = CodigosFiscais.lista(contexto.usaCsosn());
        List<CodigosVenda.Cfop> cfops = CodigosFiscais.CFOPS.stream().filter(contexto::permite)
                .filter(cfop -> csts.stream().anyMatch(cst -> contexto.permite(cfop, cst.codigo())))
                .flatMap(cfop -> cfop.codigos(contexto.interestadual()).stream()
                        .map(codigo -> new CodigosVenda.Cfop(codigo, cfop.descricaoDe(codigo),
                                permitidos(contexto, cfop))))
                .toList();
        return new CodigosVenda(true, contexto.usaCsosn(), contexto.interestadual(), cfops, csts, itens);
    }

    private static List<String> permitidos(Contexto contexto, Cfop cfop) {
        return CodigosFiscais.lista(contexto.usaCsosn()).stream().map(CodigosVenda.Cst::codigo)
                .filter(cst -> contexto.permite(cfop, cst)).toList();
    }

    private static CodigosVenda.Item resolver(Contexto contexto, Produto produto, String cfopInformado,
                                              String cstInformado) {
        String cfopLimpo = CodigosFiscais.soNumeros(cfopInformado);
        String cstLimpo = CodigosFiscais.soNumeros(cstInformado);
        Optional<String> cstDoProduto = CodigosFiscais.buscarCst(produto.getCst(), contexto.usaCsosn())
                .map(cst -> ajustarAoCliente(contexto, cst));

        Cfop cfop;
        String codigo;
        if (cfopLimpo.isEmpty()) {
            cfop = sugerirCfop(contexto, produto, cstDoProduto.orElse(null));
            codigo = cfop.codigo(contexto.interestadual(), contexto.naoContribuinte());
        } else {
            Optional<Cfop> informado = CodigosFiscais.buscarCfop(cfopLimpo);
            if (informado.isEmpty()) {
                return item(produto, cfopLimpo, cstLimpo, "o CFOP " + cfopLimpo + " não é um CFOP de venda conhecido.");
            }
            cfop = informado.get();
            codigo = cfopLimpo;
        }

        String cst = cstLimpo;
        if (cst.isEmpty()) {
            cst = cstDoProduto.filter(doProduto -> cfopLimpo.isEmpty() || contexto.permite(cfop, doProduto))
                    .filter(doProduto -> !contexto.mei() || contexto.permite(cfop, doProduto))
                    .orElseGet(() -> permitidos(contexto, cfop).stream()
                            .filter(permitido -> !COM_CREDITO.contains(permitido)).findFirst().orElse(""));
        }
        return item(produto, codigo, cst, conferir(contexto, cfop, codigo, cst));
    }

    /** O 101 passa credito de ICMS, que so o contribuinte aproveita. */
    private static String ajustarAoCliente(Contexto contexto, String cst) {
        return cst.equals("101") && (contexto.naoContribuinte() || contexto.mei()) ? "102" : cst;
    }

    /** O do produto ou, sem ele, o que combina com o CST do produto. */
    private static Cfop sugerirCfop(Contexto contexto, Produto produto, String cst) {
        Cfop padrao = CodigosFiscais.buscarCfop(CodigosFiscais.CFOP_PADRAO).orElseThrow();
        Optional<Cfop> doProduto = CodigosFiscais.buscarCfop(produto.getCfop()).filter(contexto::permite);
        if (doProduto.isPresent() || cst == null || contexto.mei()) {
            return doProduto.orElse(padrao);
        }
        return List.of(CodigosFiscais.CFOP_PADRAO, CodigosFiscais.CFOP_SUBSTITUIDO, CodigosFiscais.CFOP_SUBSTITUTO)
                .stream().map(codigo -> CodigosFiscais.buscarCfop(codigo).orElseThrow())
                .filter(cfop -> contexto.permite(cfop, cst)).findFirst().orElse(padrao);
    }

    /** Nulo quando esta tudo certo. */
    private static String conferir(Contexto contexto, Cfop cfop, String codigo, String cst) {
        if (!contexto.permite(cfop)) {
            return "o MEI não usa o CFOP " + codigo + " na venda.";
        }
        if (!cfop.codigos(contexto.interestadual()).contains(codigo)) {
            return contexto.interestadual()
                    ? "a entrega é em outro estado, e o CFOP " + codigo + " é de venda dentro do estado."
                    : "o CFOP " + codigo + " é de venda para outro estado, e esta venda é dentro do estado.";
        }
        List<String> permitidos = permitidos(contexto, cfop);
        if (permitidos.isEmpty()) {
            return "o CFOP " + codigo + " cobra substituição tributária e só serve para cliente contribuinte do ICMS.";
        }
        if (!CodigosFiscais.existe(cst, contexto.usaCsosn())) {
            return "o código " + cst + " não é um " + contexto.nomeCst() + " válido no regime da loja.";
        }
        if (permitidos.contains(cst)) {
            return null;
        }
        return "o " + contexto.nomeCst() + " " + cst + " não combina com o CFOP " + codigo + " nesta venda. Use "
                + String.join(", ", permitidos) + ".";
    }

    private static CodigosVenda.Item item(Produto produto, String cfop, String cst, String erro) {
        return new CodigosVenda.Item(produto.getId(), cfop, cst,
                erro == null ? null : produto.getNome() + ": " + erro);
    }
}
