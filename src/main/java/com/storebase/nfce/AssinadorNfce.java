package com.storebase.nfce;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import java.util.List;

/** Assinatura XML da NF-e: envelopada sobre infNFe, RSA-SHA1 e C14N, como o esquema da SEFAZ fixa. */
public final class AssinadorNfce {

    private static final String DSIG = "http://www.w3.org/2000/09/xmldsig#";

    private AssinadorNfce() {
    }

    public static String assinar(Document montada, CertificadoNfce.Chaves chaves) {
        return assinar(montada, "infNFe", chaves);
    }

    /** @param assinado o elemento com o atributo Id que a assinatura cobre: infNFe, infEvento ou infInut */
    public static String assinar(Document montada, String assinado, CertificadoNfce.Chaves chaves) {
        // Relido do texto, para os namespaces ficarem como quem conferir vai ver.
        Document documento = XmlUtil.ler(XmlUtil.escrever(montada));
        Element infNFe = XmlUtil.todos(documento.getDocumentElement(), assinado).get(0);
        infNFe.setIdAttribute("Id", true);
        try {
            XMLSignatureFactory fabrica = XMLSignatureFactory.getInstance("DOM");
            Reference referencia = fabrica.newReference("#" + infNFe.getAttribute("Id"),
                    fabrica.newDigestMethod(DigestMethod.SHA1, null),
                    List.of(fabrica.newTransform(Transform.ENVELOPED, (TransformParameterSpec) null),
                            fabrica.newTransform(CanonicalizationMethod.INCLUSIVE, (TransformParameterSpec) null)),
                    null, null);
            SignedInfo resumo = fabrica.newSignedInfo(
                    fabrica.newCanonicalizationMethod(CanonicalizationMethod.INCLUSIVE, (C14NMethodParameterSpec) null),
                    fabrica.newSignatureMethod(SignatureMethod.RSA_SHA1, null), List.of(referencia));
            KeyInfoFactory chaveiro = fabrica.getKeyInfoFactory();
            fabrica.newXMLSignature(resumo, chaveiro.newKeyInfo(List.of(
                            chaveiro.newX509Data(List.of(chaves.certificado())))))
                    .sign(new DOMSignContext(chaves.privada(), documento.getDocumentElement()));
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível assinar a NFC-e.", e);
        }
        // O Java quebra o base64 em linhas, e a SEFAZ nao aceita. Nada disto entra no resumo assinado.
        for (String nome : List.of("SignatureValue", "X509Certificate")) {
            var no = documento.getElementsByTagNameNS(DSIG, nome).item(0);
            no.setTextContent(no.getTextContent().replaceAll("\\s", ""));
        }
        return XmlUtil.escrever(documento);
    }
}
