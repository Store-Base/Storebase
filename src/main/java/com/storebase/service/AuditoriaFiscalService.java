package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.Impostos.Achado;
import com.storebase.model.Impostos.Beneficio;
import com.storebase.model.RegimeTributario;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.ImpostoRepository;
import com.storebase.util.CodigosFiscais;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Procura no cadastro o que pode sair errado em uma nota. Nao muda nada: nem o cadastro, nem nota ja emitida.
 */
@Service
public class AuditoriaFiscalService {

    private static final int EXEMPLOS = 30;
    private static final int DIAS_DE_AVISO = 60;
    private static final Set<String> COM_ST = Set.of("10", "30", "60", "70", "201", "202", "203", "500");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> ORDEM = List.of("ALTA", "MEDIA", "BAIXA");

    @Autowired
    private ImpostoRepository repository;
    @Autowired
    private EmitenteRepository emitenteRepository;

    public List<Achado> auditar() {
        List<Achado> achados = new ArrayList<>();
        LocalDate hoje = LocalDate.now();
        Emitente emitente = emitenteRepository.buscar().orElse(null);
        List<ImpostoRepository.ProdutoFiscal> produtos = repository.produtosAtivos();
        if (emitente == null) {
            achados.add(new Achado("ALTA", "Empresa sem dados fiscais",
                    "Sem eles não há regime, UF nem como emitir nota.", "/configuracoes", 1, List.of()));
        }
        adicionar(achados, "ALTA", "Produtos sem NCM de 8 dígitos", "Sem NCM não há regra nem nota.", "/produtos",
                produtos.stream().filter(p -> p.ncm() == null || !p.ncm().matches("\\d{8}"))
                        .map(ImpostoRepository.ProdutoFiscal::nome).toList());
        adicionar(achados, "ALTA", "NCM que não está na tabela", "O código pode ter sido revogado ou digitado errado.",
                "/produtos", repository.ncmForaDaTabela());
        if (emitente != null) {
            boolean csosn = RegimeTributario.usaCsosn(emitente.crt());
            adicionar(achados, "ALTA", csosn ? "CSOSN do produto não vale no regime" : "CST do produto não vale no regime",
                    "O código do cadastro é de outro regime tributário.", "/produtos",
                    produtos.stream().filter(p -> p.cst() != null && !p.cst().isBlank()
                                    && !CodigosFiscais.existe(CodigosFiscais.soNumeros(p.cst()), csosn)
                                    && CodigosFiscais.buscarCst(p.cst(), csosn).isEmpty())
                            .map(p -> p.nome() + " (" + p.cst() + ")").toList());
            adicionar(achados, "MEDIA", "Produtos sem regra na matriz tributária",
                    "A venda sai sem impostos para eles em " + emitente.uf() + ".", "/matriz-tributaria",
                    repository.semRegraVigente(emitente.uf().toUpperCase(), hoje));
            adicionar(achados, "MEDIA", "Compras de outro estado sem revisão de DIFAL",
                    "Só importa para o que foi comprado para uso, consumo ou ativo (últimos 90 dias).",
                    "/fiscal/difal-compras",
                    repository.comprasDeForaSemDifal(emitente.uf().toUpperCase(), hoje.minusDays(90)));
        }
        adicionar(achados, "MEDIA", "CFOP do produto desconhecido", "Não é um CFOP de venda que o sistema conheça.",
                "/produtos", produtos.stream().filter(p -> p.cfop() != null && !p.cfop().isBlank()
                                && CodigosFiscais.buscarCfop(CodigosFiscais.soNumeros(p.cfop())).isEmpty())
                        .map(p -> p.nome() + " (" + p.cfop() + ")").toList());
        adicionar(achados, "MEDIA", "Substituição tributária sem CEST",
                "A nota com ST costuma ser rejeitada sem o CEST.", "/produtos",
                produtos.stream().filter(p -> p.cst() != null && COM_ST.contains(CodigosFiscais.soNumeros(p.cst()))
                                && (p.cest() == null || p.cest().isBlank()))
                        .map(ImpostoRepository.ProdutoFiscal::nome).toList());
        adicionar(achados, "MEDIA", "Regras da matriz perto do fim",
                "Acabam em até " + DIAS_DE_AVISO + " dias e não têm uma regra depois.", "/matriz-tributaria",
                repository.regrasAcabando(hoje, hoje.plusDays(DIAS_DE_AVISO)));
        adicionar(achados, "MEDIA", "Regras com MVA e sem alíquota de ST", "A ST sai zerada nelas.",
                "/matriz-tributaria", repository.stIncompleta());
        List<Beneficio> beneficios = repository.beneficios();
        adicionar(achados, "MEDIA", "Benefícios vencendo ou vencidos",
                "Confira se a lei foi prorrogada antes de continuar usando.", "/fiscal/beneficios",
                beneficios.stream().filter(b -> b.fim() != null && !b.fim().isAfter(hoje.plusDays(DIAS_DE_AVISO))
                                && !b.fim().isBefore(hoje.minusDays(DIAS_DE_AVISO)))
                        .map(b -> b.descricao() + " (" + b.uf() + "), " + DATA.format(b.fim())).toList());
        adicionar(achados, "BAIXA", "Alíquotas internas sem conferência há mais de um ano",
                "Os estados mudam as alíquotas; reconfira antes de vender para lá.", "/configuracoes",
                repository.aliquotasAntigas(hoje.minusYears(1)));
        achados.sort(Comparator.comparingInt(a -> ORDEM.indexOf(a.gravidade())));
        return achados;
    }

    private static void adicionar(List<Achado> achados, String gravidade, String titulo, String explicacao,
                                  String caminho, List<String> itens) {
        if (!itens.isEmpty()) {
            achados.add(new Achado(gravidade, titulo, explicacao, caminho, itens.size(),
                    itens.stream().limit(EXEMPLOS).toList()));
        }
    }
}
