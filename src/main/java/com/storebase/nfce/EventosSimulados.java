package com.storebase.nfce;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static com.storebase.nfce.XmlUtil.NFE;
import static com.storebase.nfce.XmlUtil.no;

/**
 * Cancelamento, carta de correcao e inutilizacao simulados: monta, assina, "registra" e confere com o esquema, sem
 * sair da maquina.
 */
@Component
public class EventosSimulados {

    /** O texto que a SEFAZ exige, sem tirar nem por. */
    public static final String CONDICAO_DA_CORRECAO = "A Carta de Correção é disciplinada pelo § 1º-A do art. 7º do "
            + "Convênio S/N, de 15 de dezembro de 1970 e pode ser utilizada para regularização de erro ocorrido na "
            + "emissão de documento fiscal, desde que o erro não esteja relacionado com: I - as variáveis que "
            + "determinam o valor do imposto tais como: base de cálculo, alíquota, diferença de preço, quantidade, "
            + "valor da operação ou da prestação; II - a correção de dados cadastrais que implique mudança do "
            + "remetente ou do destinatário; III - a data de emissão ou de saída.";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx");
    private static final String VERSAO_APLICACAO = "StoreBase-simulador";

    private final SecureRandom sorteio = new SecureRandom();
    private final CertificadoNfce certificado;

    public EventosSimulados(CertificadoNfce certificado) {
        this.certificado = certificado;
    }

    public record Registrado(String xml, String protocolo) {
    }

    public Registrado cancelar(String chave, String cnpj, String protocoloDaNota, String justificativa) {
        return evento(chave, cnpj, "110111", 1, "cancelamento/procEventoCancNFe_v1.00", detalhe -> {
            no(detalhe, "descEvento", "Cancelamento");
            no(detalhe, "nProt", protocoloDaNota);
            no(detalhe, "xJust", justificativa);
        });
    }

    public Registrado corrigir(String chave, String cnpj, int sequencia, String correcao) {
        return evento(chave, cnpj, "110110", sequencia, "cce/procCCeNFe_v1.00", detalhe -> {
            no(detalhe, "descEvento", "Carta de Correção");
            no(detalhe, "xCorrecao", correcao);
            no(detalhe, "xCondUso", CONDICAO_DA_CORRECAO);
        });
    }

    private interface Detalhe {
        void preencher(Element detalhe);
    }

    private Registrado evento(String chave, String cnpj, String tipo, int sequencia, String esquema,
                              Detalhe conteudo) {
        String orgao = chave.substring(0, 2);
        Document documento = XmlUtil.novo();
        Element evento = raiz(documento, "evento", "1.00");
        Element inf = no(evento, "infEvento");
        inf.setAttribute("Id", "ID" + tipo + chave + "%02d".formatted(sequencia));
        no(inf, "cOrgao", orgao);
        no(inf, "tpAmb", "2");
        no(inf, "CNPJ", cnpj);
        no(inf, "chNFe", chave);
        no(inf, "dhEvento", agora());
        no(inf, "tpEvento", tipo);
        no(inf, "nSeqEvento", sequencia);
        no(inf, "verEvento", "1.00");
        Element detalhe = no(inf, "detEvento");
        detalhe.setAttribute("versao", "1.00");
        conteudo.preencher(detalhe);

        String protocolo = protocolo(orgao);
        Document proc = XmlUtil.novo();
        Element raiz = raiz(proc, "procEventoNFe", "1.00");
        raiz.appendChild(proc.importNode(XmlUtil.ler(
                AssinadorNfce.assinar(documento, "infEvento", certificado.chaves())).getDocumentElement(), true));
        Element retorno = no(raiz, "retEvento");
        retorno.setAttribute("versao", "1.00");
        Element ret = no(retorno, "infEvento");
        no(ret, "tpAmb", "2");
        no(ret, "verAplic", VERSAO_APLICACAO);
        no(ret, "cOrgao", orgao);
        no(ret, "cStat", "135");
        no(ret, "xMotivo", "Evento registrado (SIMULACAO, SEM VALOR FISCAL)");
        no(ret, "chNFe", chave);
        no(ret, "tpEvento", tipo);
        no(ret, "nSeqEvento", sequencia);
        no(ret, "dhRegEvento", agora());
        no(ret, "nProt", protocolo);
        return conferido(proc, esquema, protocolo);
    }

    /** @param ano os dois ultimos digitos */
    public Registrado inutilizar(String uf, String ano, String cnpj, int modelo, int serie, int inicio, int fim,
                                 String justificativa) {
        Document documento = XmlUtil.novo();
        Element pedido = raiz(documento, "inutNFe", "4.00");
        Element inf = no(pedido, "infInut");
        inf.setAttribute("Id", "ID" + uf + ano + cnpj + modelo + "%03d%09d%09d".formatted(serie, inicio, fim));
        no(inf, "tpAmb", "2");
        no(inf, "xServ", "INUTILIZAR");
        no(inf, "cUF", uf);
        no(inf, "ano", ano);
        no(inf, "CNPJ", cnpj);
        no(inf, "mod", modelo);
        no(inf, "serie", serie);
        no(inf, "nNFIni", inicio);
        no(inf, "nNFFin", fim);
        no(inf, "xJust", justificativa);

        String protocolo = protocolo(uf);
        Document proc = XmlUtil.novo();
        Element raiz = raiz(proc, "ProcInutNFe", "4.00");
        raiz.appendChild(proc.importNode(XmlUtil.ler(
                AssinadorNfce.assinar(documento, "infInut", certificado.chaves())).getDocumentElement(), true));
        Element retorno = no(raiz, "retInutNFe");
        retorno.setAttribute("versao", "4.00");
        Element ret = no(retorno, "infInut");
        no(ret, "tpAmb", "2");
        no(ret, "verAplic", VERSAO_APLICACAO);
        no(ret, "cStat", "102");
        no(ret, "xMotivo", "Inutilizacao de numero homologado (SIMULACAO, SEM VALOR FISCAL)");
        no(ret, "cUF", uf);
        no(ret, "ano", ano);
        no(ret, "CNPJ", cnpj);
        no(ret, "mod", modelo);
        no(ret, "serie", serie);
        no(ret, "nNFIni", inicio);
        no(ret, "nNFFin", fim);
        no(ret, "dhRecbto", agora());
        no(ret, "nProt", protocolo);
        return conferido(proc, "procInutNFe_v4.00", protocolo);
    }

    private static Registrado conferido(Document documento, String esquema, String protocolo) {
        String xml = XmlUtil.escrever(documento);
        ValidadorNfce.validar(xml, esquema);
        return new Registrado(xml, protocolo);
    }

    private static Element raiz(Document documento, String nome, String versao) {
        Element raiz = documento.createElementNS(NFE, nome);
        raiz.setAttribute("versao", versao);
        documento.appendChild(raiz);
        return raiz;
    }

    private String protocolo(String uf) {
        return uf + "0%012d".formatted(sorteio.nextLong(1_000_000_000_000L));
    }

    private static String agora() {
        return OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")).format(DATA_HORA);
    }
}
