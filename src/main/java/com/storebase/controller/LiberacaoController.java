package com.storebase.controller;

import com.storebase.model.AprovacaoConta;
import com.storebase.model.Bloqueio;
import com.storebase.model.Pagina;
import com.storebase.security.Acesso;
import com.storebase.service.AprovacaoContaService;
import com.storebase.service.BloqueioService;
import com.storebase.service.LiberacaoService;
import com.storebase.util.UsuarioAtual;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/liberacoes")
@PreAuthorize(Acesso.LIBERACOES)
public class LiberacaoController {

    @Autowired
    private LiberacaoService service;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private AprovacaoContaService aprovacaoService;

    public record Motivo(String motivo) {
    }

    public record Senha(String login, String senha, String motivo) {
    }

    public record Decisao(boolean aprovar, String resposta) {
    }

    @GetMapping
    public Pagina<Bloqueio.Liberacao> listar(@RequestParam(required = false) Bloqueio.Situacao situacao,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return service.listar(situacao, page, size);
    }

    @PostMapping("/{id}/decidir")
    public Bloqueio.Liberacao decidir(@PathVariable int id, @RequestBody Decisao decisao, Authentication usuario) {
        return service.decidir(id, decisao.aprovar(), decisao.resposta(), id(usuario));
    }

    // De quem foi barrado: qualquer funcionario, so nos proprios pedidos.

    @PostMapping("/{id}/pedir")
    @PreAuthorize(Acesso.TODOS)
    public Bloqueio.Liberacao pedir(@PathVariable int id, @RequestBody Motivo corpo, Authentication usuario) {
        return service.pedir(id, corpo.motivo(), id(usuario));
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize(Acesso.TODOS)
    public Bloqueio.Liberacao confirmar(@PathVariable int id, @RequestBody Motivo corpo, Authentication usuario) {
        return service.confirmar(id, corpo.motivo(), id(usuario));
    }

    @Operation(summary = "Libera com a senha de quem pode autorizar, na propria tela")
    @PostMapping("/{id}/liberar")
    @PreAuthorize(Acesso.TODOS)
    public Bloqueio.Liberacao liberar(@PathVariable int id, @RequestBody Senha corpo, Authentication usuario) {
        return service.liberarComSenha(id, corpo.login(), corpo.senha(), corpo.motivo(), id(usuario));
    }

    @GetMapping("/avisos")
    @PreAuthorize(Acesso.TODOS)
    public Bloqueio.Avisos avisos(Authentication usuario) {
        boolean temTela = usuario.getAuthorities().stream()
                .anyMatch(a -> "TELA_LIBERACOES".equals(a.getAuthority()));
        return service.avisos(id(usuario), temTela);
    }

    // Contas a pagar que precisam de aprovacao. So o administrador mexe na regra.

    @GetMapping("/contas")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public AprovacaoConta.Regras regrasDasContas() {
        return aprovacaoService.regras();
    }

    @PutMapping("/contas/regra")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public AprovacaoConta.Regras salvarRegraDasContas(@RequestBody AprovacaoConta.Regra regra) {
        return aprovacaoService.salvarRegra(regra);
    }

    @PutMapping("/contas/limite")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public AprovacaoConta.Regras salvarLimiteDasContas(@RequestBody AprovacaoConta.Limite limite) {
        return aprovacaoService.salvarLimite(limite);
    }

    // Alertas e regras

    @GetMapping("/alertas")
    public List<Bloqueio.Alerta> alertas() {
        return service.alertas();
    }

    @GetMapping("/regras")
    public Bloqueio.Configuracao regras() {
        return bloqueioService.configuracao();
    }

    /** So o administrador muda: senao a pessoa aumentaria o proprio limite. */
    @PutMapping("/regras")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public Bloqueio.Configuracao salvarRegras(@RequestBody Bloqueio.Configuracao regras) {
        return service.salvarConfiguracao(regras);
    }

    @GetMapping("/limites")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public List<Bloqueio.Limite> limites() {
        return service.limites();
    }

    @PutMapping("/limites")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public List<Bloqueio.Limite> salvarLimite(@RequestBody Bloqueio.Limite limite) {
        service.salvarLimite(limite);
        return service.limites();
    }

    @GetMapping("/excecoes")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public List<Bloqueio.Excecao> excecoes() {
        return service.excecoes();
    }

    @PutMapping("/excecoes/{clienteId}")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public List<Bloqueio.Excecao> salvarExcecao(@PathVariable int clienteId, @RequestBody Motivo corpo) {
        service.salvarExcecao(clienteId, corpo.motivo());
        return service.excecoes();
    }

    @DeleteMapping("/excecoes/{clienteId}")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public List<Bloqueio.Excecao> excluirExcecao(@PathVariable int clienteId) {
        service.excluirExcecao(clienteId);
        return service.excecoes();
    }

    private static int id(Authentication usuario) {
        return Integer.parseInt(usuario.getName());
    }
}
