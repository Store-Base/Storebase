package com.storebase.model;

/** Veículo da empresa atual. A revisão identifica a edição exibida ao funcionário. */
public record Veiculo(Integer id, String placa, String numeroFrota, String tipo, String marcaModelo,
                      Integer anoFabricacao, Integer anoModelo, String chassi, String renavam,
                      String localizacao, String combustivel, Integer tanqueLitros, Integer pbtKg, Integer taraKg,
                      Integer km, Situacao situacao, String observacoes, Integer revisao) {
    public enum Situacao { DISPONIVEL, MANUTENCAO, INATIVO }
}
