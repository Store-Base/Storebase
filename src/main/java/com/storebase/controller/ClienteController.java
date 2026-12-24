package com.storebase.controller;

import com.storebase.model.FichaCliente;
import com.storebase.service.FichaClienteService;
import io.swagger.v3.oas.annotations.Operation;
import com.storebase.model.Cliente;
import com.storebase.model.Pagina;
import com.storebase.model.Venda;
import com.storebase.security.Acesso;
import com.storebase.service.ClienteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/clientes")
@PreAuthorize(Acesso.CLIENTES)
public class ClienteController {

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private FichaClienteService fichaService;

    @GetMapping
    @PreAuthorize(Acesso.LER_CLIENTES)
    public List<Cliente> listarTodos() {
        return clienteService.listarTodos();
    }

    /** Com page a resposta vem paginada; sem ele, a lista inteira (D14). */
    @GetMapping(params = "page")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public Pagina<Cliente> listarPagina(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size,
                                        @RequestParam(defaultValue = "") String search) {
        return clienteService.listarPagina(page, size, search);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public ResponseEntity<Cliente> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(clienteService.buscarPorId(id));
    }

    @GetMapping("/buscar")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public List<Cliente> buscarPorNome(@RequestParam String nome) {
        return clienteService.buscarPorNome(nome);
    }

    @GetMapping("/cpf/{cpf}")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public ResponseEntity<Cliente> buscarPorCpf(@PathVariable String cpf) {
        return ResponseEntity.ok(clienteService.buscarPorCpf(cpf));
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody Cliente cliente) {
        clienteService.cadastrar(cliente);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Cliente cliente) {
        cliente.setId(id);
        clienteService.atualizar(cliente);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable int id) {
        clienteService.deletar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Tudo sobre o cliente; cada parte so vem para quem tem a tela dela")
    @GetMapping("/{id}/ficha")
    public FichaCliente ficha(@PathVariable int id) {
        return fichaService.buscar(id);
    }

    public record Observacoes(String observacoes) {
    }

    @PutMapping("/{id}/observacoes")
    public ResponseEntity<Void> mudarObservacoes(@PathVariable int id, @RequestBody Observacoes dados) {
        fichaService.mudarObservacoes(id, dados.observacoes());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/historico")
    public List<Venda> verHistorico(@PathVariable int id) {
        return clienteService.verHistorico(id);
    }
}
