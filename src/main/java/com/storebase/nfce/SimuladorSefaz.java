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

/** Faz o papel da SEFAZ em homologacao: nada sai da maquina, e o protocolo nao vale nada. */
@Component
public class SimuladorSefaz implements AutorizadorNfce {

    private final SecureRandom sorteio = new SecureRandom();

    @Override
    public Autorizacao autorizar(String xmlAssinado) {
        ValidadorNfce.validar(xmlAssinado, "nfe_v4.00");
        Element nota = XmlUtil.ler(xmlAssinado).getDocumentElement();
        String chave = XmlUtil.todos(nota, "infNFe").get(0).getAttribute("Id").substring(3);
        String protocolo = chave.substring(0, 2) + "0%012d".formatted(sorteio.nextLong(1_000_000_000_000L));

        Document documento = XmlUtil.novo();
        Element proc = documento.createElementNS(NFE, "nfeProc");
        proc.setAttribute("versao", "4.00");
        documento.appendChild(proc);
        proc.appendChild(documento.importNode(nota, true));
        Element prot = no(proc, "protNFe");
        prot.setAttribute("versao", "4.00");
        Element inf = no(prot, "infProt");
        no(inf, "tpAmb", "2");
        no(inf, "verAplic", "StoreBase-simulador");
        no(inf, "chNFe", chave);
        no(inf, "dhRecbto", OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx")));
        no(inf, "nProt", protocolo);
        no(inf, "digVal", nota.getElementsByTagNameNS("http://www.w3.org/2000/09/xmldsig#", "DigestValue")
                .item(0).getTextContent());
        no(inf, "cStat", "100");
        no(inf, "xMotivo", "Autorizado o uso da NF-e (SIMULACAO, SEM VALOR FISCAL)");
        String xml = XmlUtil.escrever(documento);
        ValidadorNfce.validar(xml, "procNFe_v4.00");
        return new Autorizacao(xml, protocolo);
    }
}
