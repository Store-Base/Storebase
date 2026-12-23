package com.storebase.controller;

import com.storebase.model.Cliente;
import com.storebase.model.Comprovante;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/vendas")
@PreAuthorize(Acesso.VENDAS)
public class VendaController {

    @Autowired
    private VendaService vendaService;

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
                    && !formaPagamento.equals(v.getFormaPagamento())) continue;
            filtradas.add(v);
        }

        double receita = 0;
        for (Venda v : filtradas) receita += v.getValorLiquido();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("vendas", filtradas);
        resp.put("totalVendas", filtradas.stream().filter(v -> !v.isCancelada()).count());
        resp.put("receitaPeriodo", receita);
        return resp;
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<Venda> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(vendaService.buscarPorId(id));
    }

    @Operation(summary = "Tributos gravados no momento da venda",
            description = "Traz so os itens que tinham regra vigente. Sem nenhum, itens vem vazio e totais, nulo.")
    @GetMapping("/{id}/tributos")
    @PreAuthorize(Acesso.LER_VENDA)
    public TributosVenda buscarTributos(@PathVariable int id) {
        return vendaService.buscarTributos(id);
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
        Object desc = body.get("desconto");
        venda.setDesconto(desc != null ? ((Number) desc).doubleValue() : 0);

        Object parc = body.get("parcelas");
        venda.setParcelas(parc != null ? ((Number) parc).intValue() : 1);
        Object taxa = body.get("taxaJuros");
        venda.setTaxaJuros(taxa != null ? ((Number) taxa).doubleValue() : 0);
        Object credito = body.get("creditoUsado");
        venda.setCreditoUsado(credito != null ? ((Number) credito).doubleValue() : 0);
        venda.setObservacoes((String) body.get("observacoes"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itensJson = (List<Map<String, Object>>) body.get("itens");
        List<ItemVenda> itens = new ArrayList<>();
        for (Map<String, Object> itemJson : itensJson) {
            Produto produto = new Produto();
            produto.setId(((Number) itemJson.get("produtoId")).intValue());
            int qtd = ((Number) itemJson.get("quantidade")).intValue();
            ItemVenda item = new ItemVenda(produto, qtd);
            Object descontoItem = itemJson.get("descontoUnitario");
            item.setDescontoUnitario(descontoItem != null ? ((Number) descontoItem).doubleValue() : 0);
            item.setCfop((String) itemJson.get("cfop"));
            item.setCst((String) itemJson.get("cst"));
            itens.add(item);
        }
        venda.setItens(itens);

        Object impostos = body.get("impostosSomados");
        vendaService.registrarVenda(venda, Boolean.TRUE.equals(body.get("entrega")),
                impostos != null ? ((Number) impostos).doubleValue() : null);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id",    venda.getId());
        resp.put("total", venda.getValorTotal());
        resp.put("impostosSomados", venda.getImpostosSomados());
        return ResponseEntity.status(201).body(resp);
    }

    /** @param formaDevolucao como o dinheiro voltou ao cliente; nula, a mesma forma da venda */
    public record Cancelamento(String motivo, String formaDevolucao) {
    }

    @Operation(summary = "Cancela a venda, devolve os itens ao estoque e o credito usado ao cliente")
    @PostMapping("/{id}/cancelar")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public Venda cancelar(@PathVariable int id, @RequestBody Cancelamento cancelamento, Authentication usuario) {
        return vendaService.cancelar(id, cancelamento.motivo(), cancelamento.formaDevolucao(),
                Integer.parseInt(usuario.getName()));
    }

    @GetMapping("/{id}/comprovante")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<Comprovante> gerarComprovante(@PathVariable int id) {
        return ResponseEntity.ok(vendaService.gerarComprovante(id));
    }
}
