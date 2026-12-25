package com.storebase.controller;

import com.storebase.model.Banco;
import com.storebase.security.Acesso;
import com.storebase.service.BancoService;
import com.storebase.service.FuncionarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/contas-bancarias")
@PreAuthorize(Acesso.CONTAS_BANCARIAS)
public class BancoController {

    @Autowired
    private BancoService service;

    @Autowired
    private FuncionarioService funcionarioService;

    @GetMapping
    @PreAuthorize(Acesso.LER_CONTAS_BANCARIAS)
    public List<Banco.Conta> listar() {
        return service.listar();
    }

    /** Para escolher a conta numa baixa ou num recebimento, sem saldo. */
    @GetMapping("/opcoes")
    @PreAuthorize(Acesso.ESCOLHER_CONTA)
    public List<Banco.Opcao> opcoes() {
        return service.opcoes();
    }

    @GetMapping("/saldos")
    public Banco.Saldos saldos(Authentication auth) {
        return service.saldos(funcionarioService.buscarPorId(Integer.parseInt(auth.getName())));
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Banco.Conta conta) {
        return ResponseEntity.status(201).body(Map.of("id", service.cadastrar(conta)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Banco.Conta conta) {
        service.atualizar(id, conta);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/extrato")
    public Banco.Extrato extrato(@PathVariable int id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.extrato(id, dataInicio, dataFim);
    }

    @PostMapping("/{id}/lancamentos")
    public ResponseEntity<Void> lancar(@PathVariable int id, @RequestBody Banco.Lancamento lancamento,
                                       Authentication auth) {
        service.lancar(id, lancamento, null, Integer.parseInt(auth.getName()));
        return ResponseEntity.status(201).build();
    }

    @DeleteMapping("/lancamentos/{id}")
    public ResponseEntity<Void> excluir(@PathVariable long id) {
        service.excluirMovimento(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transferencias")
    public ResponseEntity<Void> transferir(@RequestBody Banco.Transferencia transferencia, Authentication auth) {
        service.transferir(transferencia, Integer.parseInt(auth.getName()));
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/destinos")
    public List<Banco.Destino> destinos() {
        return service.destinos();
    }

    @PutMapping("/destinos")
    public ResponseEntity<Void> salvarDestinos(@RequestBody List<Banco.Destino> destinos) {
        service.salvarDestinos(destinos);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/bancos")
    @PreAuthorize(Acesso.LER_BANCOS)
    public List<Banco.Instituicao> bancos() {
        return service.instituicoes();
    }

    @PostMapping("/bancos/atualizar")
    @PreAuthorize(Acesso.LER_BANCOS)
    public List<Banco.Instituicao> atualizarBancos() {
        return service.atualizarInstituicoes();
    }
}
