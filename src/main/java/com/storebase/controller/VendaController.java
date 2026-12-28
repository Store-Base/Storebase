package com.storebase.controller;

import com.storebase.util.Quantidade;
import org.springframework.web.bind.annotation.PutMapping;
import com.storebase.model.Cartao;
import com.storebase.service.PlanoContaService;
import com.storebase.model.PlanoContas.Classificacao;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.math.BigDecimal;
import com.storebase.model.Cliente;
import com.storebase.model.Comprovante;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.LinhaDoTempo;
import com.storebase.service.LinhaDoTempoService;
import com.storebase.model.PrecoPago;
import com.storebase.model.Produto;
import com.storebase.model.TributosVenda;
import com.storebase.model.Venda;
import com.storebase.security.Acesso;
import com.storebase.service.VendaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/vendas")
@PreAuthorize(Acesso.VENDER)
public class VendaController {

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private VendaService vendaService;

    @Autowired
    private LinhaDoTempoService linhaDoTempoService;

    @GetMapping
    @PreAuthorize(Acesso.LISTAR_VENDAS)
    public Map<String, Object> listarTodas(
            @RequestParam(required = false) String dataInicio,
            @RequestParam(required = false) String dataFim,
            @RequestParam(required = false) String formaPagamento) {

        List<Venda> vendas = vendaService.listarTodas();

        List<Venda> filtradas = new ArrayList<>();
        for (Venda v : vendas) {
            String dia = v.getData() != null ? v.getData().toString() : "";
            if (dataInicio != null && !dataInicio.isBlank() && dia.compareTo(dataInicio) < 0) continue;
            if (dataFim != null && !dataFim.isBlank() && dia.compareTo(dataFim) > 0) continue;
            if (formaPagamento != null && !formaPagamento.isBlank()
                    && !formaPagamento.equals(v.getFormaPagamento())
                    && v.getPagamentos().stream().noneMatch(p -> formaPagamento.equals(p.formaPagamento()))) continue;
            filtradas.add(v);
        }

        BigDecimal receita = Dinheiro.somar(filtradas, Venda::getValorLiquido);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("vendas", filtradas);
        resp.put("totalVendas", filtradas.stream().filter(v -> !v.isCancelada()).count());
        resp.put("receitaPeriodo", receita);
        return resp;
    }

    @GetMapping("/cliente/{clienteId}/precos")
    @PreAuthorize(Acesso.HISTORICO_PRECO)
    public List<PrecoPago> precosPagos(@PathVariable int clienteId, @RequestParam List<Integer> produtos) {
        return vendaService.precosPagos(clienteId, produtos);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<Venda> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(vendaService.buscarPorId(id));
    }

    @Operation(summary = "Tributos gravados no momento do pedido de venda",
            description = "Traz so os itens que tinham regra vigente. Sem nenhum, itens vem vazio e totais, nulo.")
    @GetMapping("/{id}/tributos")
    @PreAuthorize(Acesso.LER_VENDA)
    public TributosVenda buscarTributos(@PathVariable int id) {
        return vendaService.buscarTributos(id);
    }

    @GetMapping("/{id}/linha-do-tempo")
    @PreAuthorize(Acesso.LER_VENDA)
    public List<LinhaDoTempo.Evento> linhaDoTempo(@PathVariable int id) {
        return linhaDoTempoService.eventos(id);
    }

    @GetMapping("/cliente/{clienteId}")
    public List<Venda> listarPorCliente(@PathVariable int clienteId) {
        return vendaService.listarPorCliente(clienteId);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> registrarVenda(@RequestBody Map<String, Object> body, Authentication usuario) {
        Venda venda = new Venda();

        if (body.get("clienteId") != null) {
            Cliente cliente = new Cliente();
            cliente.setId(((Number) body.get("clienteId")).intValue());
            venda.setCliente(cliente);
        } else {
            venda.setCliente(null); // venda avulsa
        }

        Funcionario funcionario = new Funcionario();
        // Quem vende e o dono do token, nunca o que a tela mandou.
        funcionario.setId(Integer.parseInt(usuario.getName()));
        venda.setFuncionario(funcionario);

        venda.setFormaPagamento((String) body.get("formaPagamento"));
        venda.setDesconto(Dinheiro.ler(body.get("desconto")));

        Object parc = body.get("parcelas");
        venda.setParcelas(parc != null ? ((Number) parc).intValue() : 1);
        venda.setTaxaJuros(Dinheiro.ler(body.get("taxaJuros")));
        venda.setCreditoUsado(Dinheiro.ler(body.get("creditoUsado")));
        venda.setObservacoes((String) body.get("observacoes"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itensJson = (List<Map<String, Object>>) body.get("itens");
        List<ItemVenda> itens = new ArrayList<>();
        for (Map<String, Object> itemJson : itensJson) {
            Produto produto = new Produto();
            produto.setId(((Number) itemJson.get("produtoId")).intValue());
            BigDecimal qtd = Objects.requireNonNullElse(Quantidade.ler(itemJson.get("quantidade")), Quantidade.ZERO);
            ItemVenda item = new ItemVenda(produto, qtd);
            item.setDescontoUnitario(Dinheiro.ler(itemJson.get("descontoUnitario")));
            item.setIncluidoEm(momento(itemJson.get("incluidoEm")));
            item.setCfop((String) itemJson.get("cfop"));
            item.setCst((String) itemJson.get("cst"));
            itens.add(item);
        }
        venda.setItens(itens);

        if (body.get("repeticaoId") instanceof Number repeticao) {
            venda.setRepeticao(repeticao.intValue(), data(body.get("repeticaoData")));
        }
        venda.setRetiradaPosterior(Boolean.TRUE.equals(body.get("retiradaPosterior")));
        venda.setDataEntrega(data(body.get("dataEntrega")));
        venda.setEnderecoId(body.get("enderecoId") instanceof Number endereco ? endereco.intValue() : null);
        if (body.get("sinal") instanceof Map<?, ?> sinal && sinal.get("valor") != null) {
            venda.setSinal(new Venda.Pagamento((String) sinal.get("formaPagamento"), Dinheiro.ler(sinal.get("valor"))));
        }
        venda.setPlanoContaId(body.get("planoContaId") instanceof Number tipo ? tipo.intValue() : null);
        venda.setValorRecebido(Dinheiro.ler(body.get("valorRecebido")));
        if (body.get("pagamentos") instanceof List<?> partes) {
            venda.setPagamentos(partes.stream().map(parte -> (Map<?, ?>) parte)
                    .map(parte -> new Venda.Pagamento((String) parte.get("formaPagamento"),
                            Dinheiro.ler(parte.get("valor"))))
                    .toList());
        }

        if (body.get("cartoes") instanceof List<?> cartoes) {
            venda.setCartoes(cartoes.stream().map(cartao -> (Map<?, ?>) cartao)
                    .map(cartao -> new Cartao.Escolha((String) cartao.get("formaPagamento"),
                            cartao.get("operadoraId") instanceof Number operadora ? operadora.intValue() : null,
                            (String) cartao.get("bandeira")))
                    .toList());
        }

        vendaService.registrarVenda(venda, Boolean.TRUE.equals(body.get("entrega")),
                Dinheiro.ler(body.get("impostosSomados")),
                body.get("esperaId") instanceof Number espera ? espera.intValue() : null,
                body.get("autorizacaoId") instanceof Number autorizacao ? autorizacao.intValue() : null);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id",    venda.getId());
        resp.put("total", venda.getValorTotal());
        resp.put("impostosSomados", venda.getImpostosSomados());
        return ResponseEntity.status(201).body(resp);
    }

    private static LocalDate data(Object texto) {
        try {
            return texto == null ? null : LocalDate.parse(texto.toString());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida: " + texto);
        }
    }

    /** @param formaDevolucao como o dinheiro voltou ao cliente; nula, a mesma forma da venda */
    public record Cancelamento(String motivo, String formaDevolucao, Integer autorizacaoId) {
    }

    @Operation(summary = "Cancela o pedido de venda, devolve os itens ao estoque e o credito usado ao cliente")
    @PostMapping("/{id}/cancelar")
    public Venda cancelar(@PathVariable int id, @RequestBody Cancelamento cancelamento, Authentication usuario) {
        return vendaService.cancelar(id, cancelamento.motivo(), cancelamento.formaDevolucao(),
                Integer.parseInt(usuario.getName()), cancelamento.autorizacaoId(),
                UsuarioAtual.ehAdministrador(usuario));
    }

    @GetMapping("/{id}/comprovante")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<Comprovante> gerarComprovante(@PathVariable int id) {
        return ResponseEntity.ok(vendaService.gerarComprovante(id));
    }

    @GetMapping("/{id}/classificacao")
    @PreAuthorize(Acesso.VENDAS)
    public Classificacao classificacao(@PathVariable int id) {
        return planoService.buscarClassificacaoVenda(id);
    }

    /** Troca o tipo do plano de contas de uma venda ja registrada. */
    @PutMapping("/{id}/classificacao")
    @PreAuthorize(Acesso.VENDAS)
    public ResponseEntity<Void> classificar(@PathVariable int id, @RequestBody Classificacao classificacao) {
        planoService.reclassificarVenda(id, classificacao.planoContaId());
        return ResponseEntity.noContent().build();
    }

    /** O instante que o navegador manda, na hora do servidor. */
    private static LocalDateTime momento(Object valor) {
        if (!(valor instanceof String texto) || texto.isBlank()) return null;
        try {
            return LocalDateTime.ofInstant(Instant.parse(texto), ZoneId.systemDefault());
        } catch (DateTimeParseException erro) {
            throw new IllegalArgumentException("Hora de inclusão do item inválida.");
        }
    }
}
