package com.storebase.controller;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.model.OrcamentoVersao;
import com.storebase.security.Acesso;
import com.storebase.service.OrcamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/orcamentos")
@PreAuthorize(Acesso.ORCAMENTOS)
public class OrcamentoController {

    @Autowired
    private OrcamentoService orcamentoService;

    @GetMapping
    public List<Orcamento> listarTodos(@RequestParam(required = false) String status) {
        List<Orcamento> todos = orcamentoService.listarTodos();
        List<Orcamento> result = new ArrayList<>();
        for (Orcamento o : todos) {
            // Normaliza o status para o padrão usado pelo frontend (ABERTO/FECHADO)
            String label = "aberto".equalsIgnoreCase(o.getStatus()) ? "ABERTO"
                    : "perdido".equalsIgnoreCase(o.getStatus()) ? "PERDIDO" : "FECHADO";
            o.setStatus(label);
            if (status == null || status.isBlank() || status.equalsIgnoreCase(label)) {
                result.add(o);
            }
        }
        return result;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Orcamento> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(orcamentoService.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criar(@RequestBody Map<String, Object> body, Authentication usuario) {
        Orcamento orc = lerOrcamento(body);
        // O autor e o dono do token, nunca o que a tela mandou. Editar nao muda o autor.
        orc.setUsuarioId(Integer.parseInt(usuario.getName()));
        orcamentoService.criar(orc);
        return ResponseEntity.status(201).body(resumo(orc));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> atualizar(@PathVariable int id, @RequestBody Map<String, Object> body) {
        Orcamento orc = lerOrcamento(body);
        orc.setId(id);
        orcamentoService.atualizar(orc);
        return ResponseEntity.ok(resumo(orc));
    }

    /** O total enviado pela tela e ignorado: quem calcula e o service. */
    private static Orcamento lerOrcamento(Map<String, Object> body) {
        Orcamento orc = new Orcamento();
        Integer clienteId = inteiro(body.get("clienteId"));
        orc.setClienteId(clienteId != null ? clienteId : 0);
        orc.setNomeComprador(body.get("clienteNome") != null ? (String) body.get("clienteNome") : "Sem nome");
        orc.setCpfCnpj((String) body.get("cpfCnpj"));
        orc.setValidadeDias(inteiro(body.get("validadeDias")));
        orc.setDesconto(Dinheiro.ler(body.get("desconto")));
        orc.setFormaPagamento((String) body.get("formaPagamento"));
        orc.setParcelas(inteiro(body.get("parcelas")));
        orc.setTaxaJuros(Dinheiro.ler(body.get("taxaJuros")));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itensJson = (List<Map<String, Object>>) body.get("itens");
        if (itensJson != null) {
            List<ItemOrcamento> itens = new ArrayList<>();
            for (Map<String, Object> itemJson : itensJson) {
                Produto p = new Produto();
                p.setId(((Number) itemJson.get("produtoId")).intValue());
                BigDecimal qtd = Objects.requireNonNullElse(Quantidade.ler(itemJson.get("quantidade")), Quantidade.ZERO);
                BigDecimal preco = Dinheiro.ler(itemJson.get("precoUnitario"));
                if (preco == null) {
                    throw new IllegalArgumentException("Informe o preço de cada item.");
                }
                ItemOrcamento item = new ItemOrcamento(0, p, qtd, preco);
                item.setDescontoUnitario(Dinheiro.ler(itemJson.get("descontoUnitario")));
                itens.add(item);
            }
            orc.setItens(itens);
        }
        return orc;
    }

    private static Map<String, Object> resumo(Orcamento orc) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id",    orc.getId());
        resp.put("total", orc.getValorTotal());
        resp.put("impostosSomados", orc.getImpostosSomados());
        return resp;
    }

    private static Integer inteiro(Object valor) {
        return valor != null ? ((Number) valor).intValue() : null;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable int id) {
        orcamentoService.deletar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/itens")
    public ResponseEntity<Void> adicionarItem(@PathVariable int id, @RequestBody ItemOrcamento item) {
        orcamentoService.adicionarItem(id, item);
        return ResponseEntity.status(201).build();
    }

    @DeleteMapping("/{id}/itens/{produtoId}")
    public ResponseEntity<Void> removerItem(@PathVariable int id, @PathVariable int produtoId) {
        orcamentoService.removerItem(id, produtoId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/versoes")
    public List<OrcamentoVersao> versoes(@PathVariable int id) {
        return orcamentoService.versoes(id);
    }

    @PostMapping("/{id}/versoes/{numero}/aprovar")
    public Map<String, Object> aprovarVersao(@PathVariable int id, @PathVariable int numero) {
        return resumo(orcamentoService.aprovarVersao(id, numero));
    }

    @PostMapping("/{id}/converter")
    @PreAuthorize(Acesso.CONVERTER_ORCAMENTO)
    public ResponseEntity<Venda> converter(@PathVariable int id,
                                           @RequestParam(defaultValue = "false") boolean entrega,
                                           @RequestParam(defaultValue = "0") BigDecimal credito,
                                           @RequestParam(required = false) BigDecimal impostosSomados) {
        Venda venda = orcamentoService.converterEmVenda(id, entrega, credito, impostosSomados);
        return ResponseEntity.status(201).body(venda);
    }
}
