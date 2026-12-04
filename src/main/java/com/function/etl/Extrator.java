package com.function.etl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** Extrai uma tabela do banco de origem e grava o resultado como JSON no container bronze. */
public final class Extrator {

  private static final ObjectMapper JSON = new ObjectMapper();

  private Extrator() {}

  /** Extrai a tabela usando as variaveis de ambiente e devolve o caminho do arquivo gravado. */
  public static String extrair(Tabela tabela, Logger log) {
    try (Connection origem = Config.conexaoOrigem()) {
      return extrair(tabela, origem, BronzeStorage.doAmbiente(), Instant.now(), log);
    } catch (SQLException e) {
      throw new IllegalStateException("Erro ao extrair itsm." + tabela.nome(), e);
    }
  }

  /** Le todas as linhas de itsm.&lt;tabela&gt; e grava um array JSON no bronze. */
  public static String extrair(
      Tabela tabela, Connection origem, BronzeStorage bronze, Instant instante, Logger log)
      throws SQLException {
    List<Map<String, Object>> linhas = lerLinhas(origem, Tabela.FONTE + "." + tabela.nome());
    String caminho = BronzePaths.caminho(tabela, instante);
    bronze.gravar(caminho, paraJson(linhas));
    log.info(String.format("itsm.%s: %d registros -> %s", tabela.nome(), linhas.size(), caminho));
    return caminho;
  }

  static List<Map<String, Object>> lerLinhas(Connection conn, String tabelaQualificada)
      throws SQLException {
    List<Map<String, Object>> linhas = new ArrayList<>();
    try (Statement st = conn.createStatement();
        ResultSet rs = st.executeQuery("SELECT * FROM " + tabelaQualificada)) {
      ResultSetMetaData meta = rs.getMetaData();
      int colunas = meta.getColumnCount();
      while (rs.next()) {
        Map<String, Object> linha = new LinkedHashMap<>();
        for (int i = 1; i <= colunas; i++) {
          linha.put(meta.getColumnLabel(i), Valores.paraJson(rs.getObject(i)));
        }
        linhas.add(linha);
      }
    }
    return linhas;
  }

  static String paraJson(List<Map<String, Object>> linhas) {
    try {
      return JSON.writeValueAsString(linhas);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Falha ao serializar JSON", e);
    }
  }
}
