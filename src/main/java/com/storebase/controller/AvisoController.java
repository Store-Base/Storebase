package com.storebase.controller;

import com.storebase.model.CentralAvisos.Aviso;
import com.storebase.model.CentralAvisos.Configuracao;
import com.storebase.model.CentralAvisos.Regra;
import com.storebase.model.CentralAvisos.Resumo;
import com.storebase.security.Acesso;
import com.storebase.service.CentralAvisoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/avisos")
public class AvisoController {

    @Autowired
    private CentralAvisoService central;

    @GetMapping
    @PreAuthorize(Acesso.AVISOS)
    public List<Aviso> listar() {
        return central.listar();
    }

    @GetMapping("/nao-lidos")
    @PreAuthorize(Acesso.AVISOS)
    public Map<String, Integer> naoLidos() {
        return Map.of("quantos", central.naoLidos());
    }

    @PostMapping("/{id}/lido")
    @PreAuthorize(Acesso.AVISOS)
    public void lido(@PathVariable int id) {
        central.marcarLido(id);
    }

    @PostMapping("/lidos")
    @PreAuthorize(Acesso.AVISOS)
    public void todos() {
        central.marcarTodos();
    }

    /** Refaz agora, sem esperar o agendador. */
    @PostMapping("/atualizar")
    @PreAuthorize(Acesso.AVISOS)
    public void atualizar() {
        central.gerar(LocalDate.now());
    }

    @GetMapping("/configuracao")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public Configuracao configuracao() {
        return central.configuracao();
    }

    @PutMapping("/configuracao")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public void salvar(@RequestBody Regra regra) {
        central.salvarRegra(regra);
    }

    // O resumo do dia e de cada um, e cada secao segue o acesso dele.

    @GetMapping("/resumo-do-dia")
    public Resumo resumo() {
        return central.resumo();
    }

    @PostMapping("/resumo-do-dia/visto")
    public void visto() {
        central.verResumo();
    }

    @PutMapping("/resumo-do-dia")
    public void desligar(@RequestParam boolean desligado) {
        central.desligarResumo(desligado);
    }
}
