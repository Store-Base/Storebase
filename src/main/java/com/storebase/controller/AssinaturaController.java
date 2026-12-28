package com.storebase.controller;

import com.storebase.model.Assinatura.Adesao;
import com.storebase.model.Assinatura.Cancelamento;
import com.storebase.model.Assinatura.Detalhe;
import com.storebase.model.Assinatura.Entrega;
import com.storebase.model.Assinatura.EntregaItens;
import com.storebase.model.Assinatura.Inadimplente;
import com.storebase.model.Assinatura.NovoUso;
import com.storebase.model.Assinatura.Painel;
import com.storebase.model.Assinatura.Pausa;
import com.storebase.model.Assinatura.Plano;
import com.storebase.model.Assinatura.PlanoEntrada;
import com.storebase.model.Assinatura.Resumo;
import com.storebase.model.Assinatura.Situacao;
import com.storebase.model.Assinatura.TrocaPlano;
import com.storebase.security.Acesso;
import com.storebase.service.AssinaturaService;
import com.storebase.util.UsuarioAtual;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "Assinaturas")
@RestController
@RequestMapping("/assinaturas")
public class AssinaturaController {

    @Autowired
    private AssinaturaService service;

    // --- Planos (N296) ---

    @GetMapping("/planos")
    @PreAuthorize(Acesso.LER_PLANOS_ASSINATURA)
    public List<Plano> listarPlanos() {
        return service.listarPlanos();
    }

    @PostMapping("/planos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Acesso.PLANOS_ASSINATURA)
    public Plano cadastrarPlano(@RequestBody PlanoEntrada entrada) {
        return service.cadastrarPlano(entrada);
    }

    @PutMapping("/planos/{id}")
    @PreAuthorize(Acesso.PLANOS_ASSINATURA)
    public Plano atualizarPlano(@PathVariable int id, @RequestBody PlanoEntrada entrada) {
        return service.atualizarPlano(id, entrada);
    }

    // --- Assinaturas, adesao, uso, troca, pausa, inadimplencia, cancelamento ---

    @GetMapping
    @PreAuthorize(Acesso.ASSINATURAS)
    public List<Resumo> listar(@RequestParam(required = false) Situacao situacao) {
        return service.listar(situacao);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe detalhar(@PathVariable int id) {
        return service.detalhar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe aderir(@RequestBody Adesao adesao) {
        return service.aderir(adesao, UsuarioAtual.id());
    }

    @PostMapping("/cobrancas/gerar")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Map<String, Integer> gerarCobrancas() {
        return Map.of("geradas", service.gerarCobrancasPendentes());
    }

    @PostMapping("/{id}/usos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Acesso.ASSINATURAS)
    public void registrarUso(@PathVariable int id, @RequestBody(required = false) NovoUso entrada) {
        service.registrarUso(id, entrada, UsuarioAtual.id());
    }

    @DeleteMapping("/{id}/usos/{usoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(Acesso.ASSINATURAS)
    public void estornarUso(@PathVariable int id, @PathVariable int usoId) {
        service.estornarUso(id, usoId, UsuarioAtual.id());
    }

    @PostMapping("/{id}/trocar-plano")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe trocarPlano(@PathVariable int id, @RequestBody TrocaPlano dados) {
        return service.trocarPlano(id, dados, UsuarioAtual.id());
    }

    @PostMapping("/{id}/pausar")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe pausar(@PathVariable int id, @RequestBody Pausa dados) {
        return service.pausar(id, dados, UsuarioAtual.id());
    }

    @PostMapping("/{id}/retomar")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe retomar(@PathVariable int id) {
        return service.retomar(id, UsuarioAtual.id());
    }

    @GetMapping("/inadimplentes")
    @PreAuthorize(Acesso.ASSINATURAS)
    public List<Inadimplente> listarInadimplentes() {
        return service.listarInadimplentes();
    }

    @PostMapping("/{id}/suspender")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe suspender(@PathVariable int id) {
        return service.suspenderPorInadimplencia(id, UsuarioAtual.id());
    }

    @PostMapping("/{id}/reativar")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe reativar(@PathVariable int id) {
        return service.reativarInadimplente(id, UsuarioAtual.id());
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize(Acesso.ASSINATURAS)
    public Detalhe cancelar(@PathVariable int id, @RequestBody Cancelamento dados) {
        return service.cancelar(id, dados, UsuarioAtual.id());
    }

    // --- Caixa do mes (N304) ---

    @GetMapping("/caixas")
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public List<Entrega> listarEntregas(@RequestParam(required = false) String mes) {
        return service.listarEntregas(mes);
    }

    @PostMapping("/caixas/gerar")
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public Map<String, Integer> gerarEntregas(@RequestParam(required = false) String mes) {
        return Map.of("criadas", service.gerarEntregasMes(mes, UsuarioAtual.id()));
    }

    @PutMapping("/caixas/{entregaId}")
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public Entrega atualizarEntrega(@PathVariable int entregaId, @RequestBody EntregaItens dados) {
        return service.atualizarItensEntrega(entregaId, dados);
    }

    @PostMapping("/caixas/{entregaId}/entregar")
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public Entrega confirmarEntrega(@PathVariable int entregaId) {
        return service.confirmarEntrega(entregaId, UsuarioAtual.id());
    }

    @PostMapping("/caixas/{entregaId}/estornar")
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public Entrega estornarEntrega(@PathVariable int entregaId) {
        return service.estornarEntrega(entregaId, UsuarioAtual.id());
    }

    @PostMapping("/caixas/{entregaId}/cancelar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(Acesso.CAIXA_ASSINATURA)
    public void cancelarEntrega(@PathVariable int entregaId) {
        service.cancelarEntrega(entregaId);
    }

    // --- Painel (N305) ---

    @GetMapping("/painel")
    @PreAuthorize(Acesso.PAINEL_ASSINATURAS)
    public Painel painel() {
        return service.painel();
    }
}
