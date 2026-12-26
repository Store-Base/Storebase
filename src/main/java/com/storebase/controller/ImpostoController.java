package com.storebase.controller;

import com.storebase.model.Impostos;
import com.storebase.security.Acesso;
import com.storebase.service.AuditoriaFiscalService;
import com.storebase.service.BeneficioFiscalService;
import com.storebase.service.ConferenciaXmlService;
import com.storebase.service.ConsultaTributariaService;
import com.storebase.service.DifalCompraService;
import com.storebase.service.ExplicacaoImpostoService;
import com.storebase.service.ImportacaoFiscalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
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

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/impostos")
@Tag(name = "Impostos: consultar e conferir", description = "Tudo simulado, sem valor fiscal.")
public class ImpostoController {

    private static final int TAMANHO_MAXIMO = 5 * 1024 * 1024;

    @Autowired
    private ExplicacaoImpostoService explicacao;
    @Autowired
    private ConsultaTributariaService consulta;
    @Autowired
    private BeneficioFiscalService beneficios;
    @Autowired
    private AuditoriaFiscalService auditoria;
    @Autowired
    private DifalCompraService difal;
    @Autowired
    private ImportacaoFiscalService importacao;
    @Autowired
    private ConferenciaXmlService conferencia;

    @Operation(summary = "Explica os impostos gravados em um pedido de venda")
    @GetMapping("/explicar/venda/{id}")
    @PreAuthorize(Acesso.VENDER)
    public Impostos.Explicacao explicarVenda(@PathVariable int id) {
        return explicacao.daVenda(id);
    }

    @Operation(summary = "Explica os impostos do XML de uma nota", description = "Origem: NFCE, NFE ou RECEBIDA.")
    @GetMapping("/explicar/nota/{origem}/{id}")
    @PreAuthorize(Acesso.NOTAS_FISCAIS)
    public Impostos.Explicacao explicarNota(@PathVariable String origem, @PathVariable int id) {
        return explicacao.daNota(origem, id);
    }

    @PostMapping("/consulta")
    @PreAuthorize(Acesso.CONSULTA_TRIBUTARIA)
    public Impostos.Resultado consultar(@jakarta.validation.Valid @RequestBody Impostos.Consulta pedido) {
        return consulta.consultar(pedido);
    }

    @GetMapping("/beneficios")
    @PreAuthorize(Acesso.BENEFICIOS_FISCAIS)
    public List<Impostos.Beneficio> beneficios() {
        return beneficios.listar();
    }

    @PostMapping("/beneficios")
    @PreAuthorize(Acesso.BENEFICIOS_FISCAIS)
    public ResponseEntity<Map<String, Long>> cadastrar(@RequestBody Impostos.Beneficio dados) {
        return ResponseEntity.status(201).body(Map.of("id", beneficios.cadastrar(dados)));
    }

    @PutMapping("/beneficios/{id}")
    @PreAuthorize(Acesso.BENEFICIOS_FISCAIS)
    public void atualizar(@PathVariable long id, @RequestBody Impostos.Beneficio dados) {
        beneficios.atualizar(id, dados);
    }

    @DeleteMapping("/beneficios/{id}")
    @PreAuthorize(Acesso.BENEFICIOS_FISCAIS)
    public void excluir(@PathVariable long id) {
        beneficios.excluir(id);
    }

    @Operation(summary = "Procura no cadastro o que pode sair errado em uma nota, sem mudar nada")
    @GetMapping("/auditoria")
    @PreAuthorize(Acesso.AUDITORIA_FISCAL)
    public List<Impostos.Achado> auditar() {
        return auditoria.auditar();
    }

    @GetMapping("/difal-compras")
    @PreAuthorize(Acesso.DIFAL_COMPRAS)
    public List<Impostos.EntradaDeFora> entradas() {
        return difal.listar();
    }

    @GetMapping("/difal-compras/meses")
    @PreAuthorize(Acesso.DIFAL_COMPRAS)
    public List<Impostos.MesDifal> meses() {
        return difal.porMes();
    }

    @GetMapping("/difal-compras/{id}")
    @PreAuthorize(Acesso.DIFAL_COMPRAS)
    public Impostos.EntradaDetalhe entrada(@PathVariable int id) {
        return difal.detalhe(id);
    }

    @PostMapping("/difal-compras/{id}/calculo")
    @PreAuthorize(Acesso.DIFAL_COMPRAS)
    public Impostos.Difal calcular(@PathVariable int id, @RequestBody Impostos.Escolha escolha) {
        return difal.calcular(id, escolha);
    }

    @PutMapping("/difal-compras/{id}")
    @PreAuthorize(Acesso.DIFAL_COMPRAS)
    public Impostos.Difal gravar(@PathVariable int id, @RequestBody Impostos.Escolha escolha, Authentication usuario) {
        return difal.gravar(id, escolha, Integer.parseInt(usuario.getName()));
    }

    @GetMapping("/importacao")
    @PreAuthorize(Acesso.IMPORTACAO_FISCAL)
    public List<Impostos.Importacao> importacoes() {
        return importacao.listar();
    }

    @PostMapping("/importacao/previa")
    @PreAuthorize(Acesso.IMPORTACAO_FISCAL)
    public List<Impostos.ResultadoLinha> previa(@RequestBody Impostos.PlanilhaFiscal planilha) {
        return importacao.previa(planilha);
    }

    @PostMapping("/importacao")
    @PreAuthorize(Acesso.IMPORTACAO_FISCAL)
    public List<Impostos.ResultadoLinha> importar(@RequestBody Impostos.PlanilhaFiscal planilha,
                                                  Authentication usuario) {
        return importacao.importar(planilha, Integer.parseInt(usuario.getName()));
    }

    @DeleteMapping("/importacao/{id}")
    @PreAuthorize(Acesso.IMPORTACAO_FISCAL)
    public Map<String, Integer> desfazer(@PathVariable int id) {
        return Map.of("mantidas", importacao.desfazer(id));
    }

    @Operation(summary = "Confere NCM, CFOP, impostos e totais do XML de uma nota de fornecedor, so avisando",
            description = "O corpo e o proprio arquivo, de ate 5 MB.")
    @PostMapping("/conferir-xml")
    @PreAuthorize(Acesso.ENTRADAS)
    public List<Impostos.Achado> conferirXml(InputStream corpo,
                                             @RequestParam(defaultValue = "") String fornecedor) throws IOException {
        byte[] xml = corpo.readNBytes(TAMANHO_MAXIMO + 1);
        if (xml.length > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("O arquivo passa de 5 MB.");
        }
        return conferencia.conferir(xml, fornecedor);
    }
}
