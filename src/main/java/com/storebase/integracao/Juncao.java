package com.storebase.integracao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Junta o que mudou aqui com o que mudou no outro lado, campo por campo, comparando com o que os dois tinham na ultima
 * sincronizacao. So quando o mesmo campo mudou nos dois e que vale o lado alterado por ultimo.
 */
public final class Juncao {

    private Juncao() {}

    /** @param perdidos os valores que um dos lados tinha e que foram substituidos num conflito */
    public record Resultado(Map<String, String> valores, List<String> perdidos) {
    }

    /** Os campos considerados sao os do outro lado: o que ele nao guarda fica como esta aqui. */
    public static Resultado juntar(Map<String, String> base, Map<String, String> aqui, Map<String, String> la,
                                   boolean laMaisNovo) {
        Map<String, String> valores = new LinkedHashMap<>();
        List<String> perdidos = new ArrayList<>();
        la.forEach((campo, remoto) -> {
            String local = aqui.get(campo);
            String antes = base.get(campo);
            if (Objects.equals(local, remoto)) {
                valores.put(campo, local);
            } else if (Objects.equals(local, antes)) {
                valores.put(campo, remoto);
            } else if (Objects.equals(remoto, antes)) {
                valores.put(campo, local);
            } else {
                valores.put(campo, laMaisNovo ? remoto : local);
                perdidos.add(campo + " (" + (laMaisNovo ? "daqui" : "de lá") + "): " + (laMaisNovo ? local : remoto));
            }
        });
        return new Resultado(valores, perdidos);
    }
}
