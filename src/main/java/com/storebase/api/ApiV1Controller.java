package com.storebase.api;

import com.storebase.api.ConsultaApiRepository.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A API de consulta para outros programas. So responde a chave de API (ver ApiSecurityConfig). */
@Tag(name = "API do StoreBase (chave)")
@RestController
@RequestMapping("/api/v1")
public class ApiV1Controller {

    private static final int TAMANHO_MAXIMO = 200;

    @Autowired
    private ConsultaApiRepository consultas;

    @Operation(summary = "A empresa da chave e o que ela pode consultar")
    @GetMapping
    public Map<String, Object> raiz(@RequestAttribute(ChaveApiFilter.ATRIBUTO) ChaveApi chave) {
        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("empresa", chave.empresa());
        resposta.put("chave", chave.nome());
        resposta.put("recursos", chave.recursos().stream().map(Enum::name).toList());
        resposta.put("dadosPessoais", chave.dadosPessoais());
        return resposta;
    }

    @GetMapping("/produtos")
    @PreAuthorize("hasAuthority('API_PRODUTOS')")
    public Pagina produtos(@RequestParam(required = false) String busca,
                           @RequestParam(defaultValue = "1") int pagina,
                           @RequestParam(defaultValue = "50") int tamanho) {
        return consultas.produtos(busca, conferir(pagina), limitar(tamanho));
    }

    @GetMapping("/produtos/{id}")
    @PreAuthorize("hasAuthority('API_PRODUTOS')")
    public ResponseEntity<Map<String, Object>> produto(@PathVariable int id) {
        return um(consultas.produto(id));
    }

    @GetMapping("/estoque")
    @PreAuthorize("hasAuthority('API_ESTOQUE')")
    public Pagina estoque(@RequestParam(defaultValue = "false") boolean abaixoDoMinimo,
                          @RequestParam(defaultValue = "1") int pagina,
                          @RequestParam(defaultValue = "50") int tamanho) {
        return consultas.estoque(abaixoDoMinimo, conferir(pagina), limitar(tamanho));
    }

    @GetMapping("/clientes")
    @PreAuthorize("hasAuthority('API_CLIENTES')")
    public Pagina clientes(@RequestAttribute(ChaveApiFilter.ATRIBUTO) ChaveApi chave,
                           @RequestParam(defaultValue = "1") int pagina,
                           @RequestParam(defaultValue = "50") int tamanho) {
        return consultas.clientes(chave.dadosPessoais(), conferir(pagina), limitar(tamanho));
    }

    @Operation(summary = "Vendas do periodo (datas AAAA-MM-DD); sem datas, os ultimos 30 dias")
    @GetMapping("/vendas")
    @PreAuthorize("hasAuthority('API_VENDAS')")
    public Pagina vendas(@RequestAttribute(ChaveApiFilter.ATRIBUTO) ChaveApi chave,
                         @RequestParam(required = false) String de,
                         @RequestParam(required = false) String ate,
                         @RequestParam(defaultValue = "1") int pagina,
                         @RequestParam(defaultValue = "50") int tamanho) {
        LocalDate fim = data(ate, LocalDate.now());
        return consultas.vendas(data(de, fim.minusDays(30)), fim, chave.recursos().contains(Recurso.CLIENTES),
                conferir(pagina), limitar(tamanho));
    }

    @GetMapping("/vendas/{id}")
    @PreAuthorize("hasAuthority('API_VENDAS')")
    public ResponseEntity<Map<String, Object>> venda(@RequestAttribute(ChaveApiFilter.ATRIBUTO) ChaveApi chave,
                                                     @PathVariable int id) {
        List<Map<String, Object>> venda = consultas.venda(id, chave.recursos().contains(Recurso.CLIENTES));
        if (!venda.isEmpty()) {
            venda.get(0).put("itens", consultas.itens(id));
        }
        return um(venda);
    }

    @Operation(summary = "Contas a receber por vencimento; situacao=todas traz tambem as pagas e canceladas")
    @GetMapping("/contas-receber")
    @PreAuthorize("hasAuthority('API_FINANCEIRO')")
    public Pagina contasReceber(@RequestParam(defaultValue = "abertas") String situacao,
                                @RequestParam(required = false) String de,
                                @RequestParam(required = false) String ate,
                                @RequestParam(defaultValue = "1") int pagina,
                                @RequestParam(defaultValue = "50") int tamanho) {
        return contas("conta_receber", situacao, de, ate, pagina, tamanho);
    }

    @GetMapping("/contas-pagar")
    @PreAuthorize("hasAuthority('API_FINANCEIRO')")
    public Pagina contasPagar(@RequestParam(defaultValue = "abertas") String situacao,
                              @RequestParam(required = false) String de,
                              @RequestParam(required = false) String ate,
                              @RequestParam(defaultValue = "1") int pagina,
                              @RequestParam(defaultValue = "50") int tamanho) {
        return contas("conta_pagar", situacao, de, ate, pagina, tamanho);
    }

    private Pagina contas(String tabela, String situacao, String de, String ate, int pagina, int tamanho) {
        if (!situacao.equals("abertas") && !situacao.equals("todas")) {
            throw new IllegalArgumentException("A situação é abertas ou todas.");
        }
        return consultas.contas(tabela, situacao.equals("abertas"), data(de, LocalDate.of(1900, 1, 1)),
                data(ate, LocalDate.of(9999, 12, 31)), conferir(pagina), limitar(tamanho));
    }

    private static ResponseEntity<Map<String, Object>> um(List<Map<String, Object>> linhas) {
        return linhas.isEmpty() ? ResponseEntity.notFound().build() : ResponseEntity.ok(linhas.get(0));
    }

    private static LocalDate data(String texto, LocalDate padrao) {
        if (texto == null || texto.isBlank()) {
            return padrao;
        }
        try {
            return LocalDate.parse(texto);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida: use AAAA-MM-DD.");
        }
    }

    private static int conferir(int pagina) {
        if (pagina < 1) {
            throw new IllegalArgumentException("A página começa em 1.");
        }
        return pagina;
    }

    private static int limitar(int tamanho) {
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("O tamanho vai de 1 a " + TAMANHO_MAXIMO + ".");
        }
        return tamanho;
    }
}
