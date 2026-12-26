package com.storebase.service;

import com.storebase.model.Danfe;
import com.storebase.model.NotaFiscal;
import com.storebase.nfce.LeitorDanfe;
import com.storebase.repository.NfeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Todas as notas, emitidas e recebidas, num lugar so. */
@Service
public class CentralNotasService {

    @Autowired
    private NfeRepository repository;

    public record Filtro(LocalDate inicio, LocalDate fim, String origem, String situacao, String busca) {
    }

    public List<NotaFiscal.Resumo> listar(Filtro filtro) {
        LocalDate fim = filtro.fim() == null ? LocalDate.now() : filtro.fim();
        LocalDate inicio = filtro.inicio() == null ? fim.withDayOfMonth(1) : filtro.inicio();
        if (inicio.isAfter(fim)) {
            throw new IllegalArgumentException("A data inicial é depois da final.");
        }
        String busca = normalizar(filtro.busca());
        return repository.central(inicio, fim).stream()
                .filter(n -> vazio(filtro.origem()) || filtro.origem().equals(n.origem()))
                .filter(n -> vazio(filtro.situacao()) || "CANCELADA".equals(filtro.situacao()) == n.cancelada())
                .filter(n -> busca.isEmpty() || normalizar(n.parceiro()).contains(busca)
                        || busca.equals(n.numero()) || (n.chave() != null && n.chave().toLowerCase().contains(busca)))
                .toList();
    }

    /** As vendas que podem virar nota do modelo pedido. A NFC-e, mesmo cancelada, nao se emite de novo. */
    public List<NotaFiscal.VendaSemNota> vendasSemNota(int modelo, String busca) {
        if (modelo != 55 && modelo != 65) {
            throw new IllegalArgumentException("Escolha NF-e ou NFC-e.");
        }
        String texto = normalizar(busca);
        return repository.vendasSemNota(modelo).stream()
                .filter(v -> texto.isEmpty() || normalizar(v.cliente()).contains(texto)
                        || String.format("%06d", v.id()).contains(texto))
                .limit(200)
                .toList();
    }

    /** @param origem NFCE, NFE ou RECEBIDA */
    public String xml(String origem, int id) {
        return (switch (origem) {
            case "NFE" -> repository.buscarPorId(id).map(NotaFiscal::xml);
            case "NFCE" -> repository.xmlDaNfce(id);
            case "RECEBIDA" -> repository.xmlDaEntrada(id);
            default -> throw new IllegalArgumentException("Origem de nota desconhecida.");
        }).orElseThrow(() -> new IllegalArgumentException("Esta nota não tem o XML guardado."));
    }

    public Danfe danfe(String origem, int id) {
        return LeitorDanfe.ler(xml(origem, id));
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
