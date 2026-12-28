package com.storebase.controller;

import com.storebase.model.FichaCliente;
import com.storebase.service.FichaClienteService;
import io.swagger.v3.oas.annotations.Operation;
import com.storebase.model.Cliente;
import com.storebase.model.Endereco;
import com.storebase.model.Pagina;
import com.storebase.model.Venda;
import com.storebase.security.Acesso;
import com.storebase.repository.AcessoDadoRepository;
import com.storebase.util.UsuarioAtual;
import com.storebase.service.ClienteService;
import com.storebase.service.RelacionamentoService;
import com.storebase.model.PerfilCompra;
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
    private RelacionamentoService relacionamentoService;

    @Autowired
    private FichaClienteService fichaService;

    @Autowired
    private AcessoDadoRepository acessos;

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
                                        @RequestParam(defaultValue = "") String search,
                                        @RequestParam(required = false) PerfilCompra.Perfil perfil) {
        return perfil == null ? clienteService.listarPagina(page, size, search)
                : clienteService.listarPagina(page, size, search, relacionamentoService.idsDoPerfil(perfil));
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public ResponseEntity<Cliente> buscarPorId(@PathVariable int id) {
        Cliente cliente = clienteService.buscarPorId(id);
        cliente.setPreferencias(relacionamentoService.preferencias(id));
        return ResponseEntity.ok(abrir(cliente, "Cadastro do cliente"));
    }

    @GetMapping("/buscar")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public List<Cliente> buscarPorNome(@RequestParam String nome) {
        return clienteService.buscarPorNome(nome);
    }

    @GetMapping("/cpf/{cpf}")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public ResponseEntity<Cliente> buscarPorCpf(@PathVariable String cpf) {
        return ResponseEntity.ok(abrir(clienteService.buscarPorCpf(cpf), "Busca por CPF"));
    }

    @GetMapping("/{id}/enderecos")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public List<Endereco> enderecos(@PathVariable int id) {
        return clienteService.listarEnderecos(id);
    }

    @PostMapping("/{id}/enderecos")
    public ResponseEntity<Endereco> novoEndereco(@PathVariable int id, @RequestBody Endereco endereco) {
        return ResponseEntity.status(201).body(clienteService.salvarEndereco(id, null, endereco));
    }

    @PutMapping("/{id}/enderecos/{enderecoId}")
    public Endereco alterarEndereco(@PathVariable int id, @PathVariable int enderecoId,
                                    @RequestBody Endereco endereco) {
        return clienteService.salvarEndereco(id, enderecoId, endereco);
    }

    @DeleteMapping("/{id}/enderecos/{enderecoId}")
    public ResponseEntity<Void> excluirEndereco(@PathVariable int id, @PathVariable int enderecoId) {
        clienteService.excluirEndereco(id, enderecoId);
        return ResponseEntity.noContent().build();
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
        FichaCliente ficha = fichaService.buscar(id);
        abrir(clienteService.buscarPorId(id), "Ficha do cliente");
        return ficha;
    }

    public record Observacoes(String observacoes) {
    }

    @PutMapping("/{id}/observacoes")
    public ResponseEntity<Void> mudarObservacoes(@PathVariable int id, @RequestBody Observacoes dados) {
        fichaService.mudarObservacoes(id, dados.observacoes());
        return ResponseEntity.noContent().build();
    }

    /** Quem abriu o que e de quem fica na Auditoria. */
    private Cliente abrir(Cliente cliente, String tela) {
        Integer usuario = UsuarioAtual.id();
        if (usuario != null && cliente != null) {
            acessos.registrar(usuario, cliente.getId(), cliente.getNome(), tela);
        }
        return cliente;
    }

    @GetMapping("/{id}/historico")
    public List<Venda> verHistorico(@PathVariable int id) {
        return clienteService.verHistorico(id);
    }
}
