package com.storebase.controller;

import com.storebase.model.Equilibrio;
import com.storebase.model.PlanoContas.Dre;
import com.storebase.service.EquilibrioService;
import com.storebase.model.PlanoContas.Lancamento;
import com.storebase.security.Acesso;
import com.storebase.service.DreService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Demonstrativo de resultado, gerencial: nao substitui o do contador. */
@RestController
@RequestMapping("/dre")
@PreAuthorize(Acesso.DRE)
public class DreController {

    @Autowired
    private DreService service;

    @Autowired
    private EquilibrioService equilibrioService;

    /** @param mes em branco, o atual */
    @GetMapping("/equilibrio")
    public Equilibrio.Resultado equilibrio(@RequestParam(required = false) String mes) {
        return equilibrioService.calcular(mes);
    }

    @GetMapping("/equilibrio/configuracao")
    public Equilibrio.Configuracao configuracaoDoEquilibrio() {
        return equilibrioService.configuracao();
    }

    @PutMapping("/equilibrio/configuracao")
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public ResponseEntity<Void> salvarEquilibrio(@RequestBody Equilibrio.Configuracao configuracao) {
        equilibrioService.salvar(configuracao);
        return ResponseEntity.noContent().build();
    }

    /** @param base "pagamento" conta o dinheiro que entrou e saiu; o padrao e o mes do faturamento */
    @GetMapping
    public Dre montar(@RequestParam String de, @RequestParam String ate,
                      @RequestParam(defaultValue = "faturamento") String base) {
        return service.montar(de, ate, "pagamento".equals(base));
    }

    @GetMapping("/lancamentos")
    public List<Lancamento> detalhar(@RequestParam int contaId, @RequestParam String mes,
                                     @RequestParam(defaultValue = "faturamento") String base) {
        return service.detalhar(contaId, mes, "pagamento".equals(base));
    }
}
