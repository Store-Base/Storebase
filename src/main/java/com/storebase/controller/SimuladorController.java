package com.storebase.controller;

import com.storebase.model.Simulador.EntradaRegime;
import com.storebase.model.Simulador.FaixaSimples;
import com.storebase.model.Simulador.ItemTabela;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.Parametros;
import com.storebase.model.Simulador.PedidoTabela;
import com.storebase.model.Simulador.Ponto;
import com.storebase.model.Simulador.PrecosUf;
import com.storebase.model.Simulador.Reforma;
import com.storebase.model.Simulador.ResultadoRegime;
import com.storebase.model.Simulador.TabelaUf;
import com.storebase.security.Acesso;
import com.storebase.service.SimuladorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/simuladores")
public class SimuladorController {

    @Autowired
    private SimuladorService service;

    @GetMapping("/parametros")
    @PreAuthorize(Acesso.LER_PARAMETROS_FISCAIS)
    public Parametros parametros() {
        return service.parametros();
    }

    /** Aliquota errada muda as contas de todos: quem altera tambem cuida da matriz tributaria. */
    @PutMapping("/parametros")
    @PreAuthorize(Acesso.MATRIZ_TRIBUTARIA)
    public ResponseEntity<Void> salvarParametro(@RequestBody Parametro parametro) {
        service.salvar(parametro);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/faixas")
    @PreAuthorize(Acesso.MATRIZ_TRIBUTARIA)
    public ResponseEntity<Void> salvarFaixa(@RequestBody FaixaSimples faixa) {
        service.salvar(faixa);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/regime/dados")
    @PreAuthorize(Acesso.SIMULADOR_REGIME)
    public Ponto dados() {
        return service.ponto();
    }

    @PostMapping("/regime")
    @PreAuthorize(Acesso.SIMULADOR_REGIME)
    public ResultadoRegime regime(@RequestBody EntradaRegime entrada) {
        return service.simularRegime(entrada);
    }

    @GetMapping("/reforma")
    @PreAuthorize(Acesso.SIMULADOR_REFORMA)
    public Reforma reforma(@RequestParam(required = false) String regime,
                           @RequestParam(defaultValue = "PRECO") String modo,
                           @RequestParam(required = false) BigDecimal icms) {
        return service.reforma(regime, modo, icms);
    }

    @GetMapping("/preco-uf")
    @PreAuthorize(Acesso.PRECO_UF)
    public PrecosUf precosUf(@RequestParam String uf, @RequestParam(defaultValue = "false") boolean contribuinte,
                             @RequestParam(required = false) BigDecimal frete) {
        return service.precosUf(uf, contribuinte, frete);
    }

    @GetMapping("/preco-uf/tabelas")
    @PreAuthorize(Acesso.PRECO_UF)
    public List<TabelaUf> tabelas() {
        return service.tabelas();
    }

    @GetMapping("/preco-uf/tabelas/{id}")
    @PreAuthorize(Acesso.PRECO_UF)
    public List<ItemTabela> itens(@PathVariable int id) {
        return service.itens(id);
    }

    @PostMapping("/preco-uf/tabelas")
    @PreAuthorize(Acesso.PRECO_UF)
    public ResponseEntity<Integer> salvarTabela(@RequestBody PedidoTabela pedido) {
        return ResponseEntity.status(201).body(service.salvarTabela(pedido));
    }

    @DeleteMapping("/preco-uf/tabelas/{id}")
    @PreAuthorize(Acesso.PRECO_UF)
    public ResponseEntity<Void> excluirTabela(@PathVariable int id) {
        service.excluirTabela(id);
        return ResponseEntity.noContent().build();
    }
}
