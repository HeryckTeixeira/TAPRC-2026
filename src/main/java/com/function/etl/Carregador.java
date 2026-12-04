package com.function.etl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Carrega o arquivo mais recente de cada tabela do container bronze no banco de destino.
 *
 * <ul>
 *   <li>As tabelas sao processadas na ordem de {@link Tabela} (pais antes dos filhos), entao toda
 *       chave estrangeira ja existe quando a linha filha e gravada.
 *   <li>Cada linha e gravada com MERGE pela chave primaria (insere se nao existe, atualiza se ja
 *       existe), entao a carga pode rodar varias vezes sem duplicar dados.
 *   <li>Tudo roda em uma unica transacao: se qualquer tabela falhar, nada e gravado.
 * </ul>
 */
public final class Carregador {

  private static final ObjectMapper JSON =
      new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
  private static final int TAMANHO_LOTE = 500;
  private static final int TENTATIVAS_CONEXAO = 3;
  private static final long ESPERA_ENTRE_TENTATIVAS_MS = 20_000;

  static final Set<String> COLUNAS_UPPER =
      Set.of("ds_tipo_chamado", "ds_status_chamado", "ds_prioridade", "ds_nivel");

  static final Set<String> COLUNAS_LOWER = Set.of("ds_email");

  private static final Set<Integer> TIPOS_TEXTO =
      Set.of(
          Types.CHAR,
          Types.VARCHAR,
          Types.LONGVARCHAR,
          Types.NCHAR,
          Types.NVARCHAR,
          Types.LONGNVARCHAR);

  private Carregador() {}

  /** Executa a carga completa usando as variaveis de ambiente. */
  public static void carregar(Logger log) {
    try (Connection destino = conectarDestino(log)) {
      carregar(destino, Config.schemaDestino(), BronzeStorage.doAmbiente(), log);
    } catch (SQLException e) {
      throw new IllegalStateException("Erro na carga do banco de destino", e);
    }
  }

  /** Carrega todas as tabelas no schema informado do banco de destino. */
  public static void carregar(Connection destino, String schema, BronzeStorage bronze, Logger log)
      throws SQLException {
    boolean autoCommit = destino.getAutoCommit();
    destino.setAutoCommit(false);
    try {
      for (Tabela tabela : Tabela.values()) {
        Optional<String> arquivo = bronze.ultimoArquivo(tabela);
        if (arquivo.isEmpty()) {
          log.warning("Nenhum arquivo no bronze para " + tabela.entidade() + "; tabela ignorada");
          continue;
        }
        List<Map<String, Object>> linhas = lerJson(bronze.ler(arquivo.get()));
        int gravadas = gravarTabela(destino, schema, tabela.nome(), linhas);
        log.info(
            String.format(
                "%s.%s: %d registros gravados (arquivo %s)",
                schema, tabela.nome(), gravadas, arquivo.get()));
      }
      destino.commit();
      log.info("Carga do banco de destino concluida");
    } catch (SQLException | RuntimeException e) {
      destino.rollback();
      throw e;
    } finally {
      destino.setAutoCommit(autoCommit);
    }
  }

  private static Connection conectarDestino(Logger log) throws SQLException {
    for (int tentativa = 1; ; tentativa++) {
      try {
        return Config.conexaoDestino();
      } catch (SQLException e) {
        log.severe(
            String.format(
                "Falha ao conectar no destino (tentativa %d/%d): %s",
                tentativa, TENTATIVAS_CONEXAO, e.getMessage()));
        if (tentativa == TENTATIVAS_CONEXAO) {
          throw e;
        }
        try {
          Thread.sleep(ESPERA_ENTRE_TENTATIVAS_MS);
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          throw e;
        }
      }
    }
  }

  static Object tratarValor(String coluna, Object valor, int tipo, boolean anulavel) {
    if (!(valor instanceof String texto)) {
      return valor;
    }
    texto = texto.strip();
    if (texto.isEmpty()) {
      return TIPOS_TEXTO.contains(tipo) && !anulavel ? "" : null;
    }
    if (COLUNAS_UPPER.contains(coluna)) {
      return texto.toUpperCase(Locale.ROOT);
    }
    if (COLUNAS_LOWER.contains(coluna)) {
      return texto.toLowerCase(Locale.ROOT);
    }
    return texto;
  }

  static List<Map<String, Object>> lerJson(String conteudo) {
    try {
      return JSON.readValue(conteudo, new TypeReference<List<Map<String, Object>>>() {});
    } catch (IOException e) {
      throw new IllegalStateException("Arquivo JSON invalido no bronze", e);
    }
  }

  /** Faz o MERGE das linhas na tabela de destino e devolve quantas linhas foram processadas. */
  static int gravarTabela(
      Connection conn, String schema, String tabela, List<Map<String, Object>> linhas)
      throws SQLException {
    if (linhas.isEmpty()) {
      return 0;
    }
    EstruturaTabela estrutura = EstruturaTabela.ler(conn, schema, tabela);
    List<String> colunas =
        linhas.get(0).keySet().stream()
            .filter(estrutura.tipos()::containsKey)
            .collect(Collectors.toList());
    if (!colunas.containsAll(estrutura.chave())) {
      throw new IllegalStateException(
          "Arquivo de " + tabela + " nao tem todas as colunas da chave " + estrutura.chave());
    }

    String nomeTabela = "[" + schema + "].[" + tabela + "]";
    boolean identityInsert = estrutura.temIdentity() && colunas.contains(estrutura.identity());
    if (identityInsert) {
      executar(conn, "SET IDENTITY_INSERT " + nomeTabela + " ON");
    }
    try (PreparedStatement ps =
        conn.prepareStatement(sqlMerge(nomeTabela, colunas, estrutura.chave()))) {
      int pendentes = 0;
      for (Map<String, Object> linha : linhas) {
        for (int i = 0; i < colunas.size(); i++) {
          String coluna = colunas.get(i);
          int tipo = estrutura.tipos().get(coluna);
          Object bruto =
              tratarValor(coluna, linha.get(coluna), tipo, estrutura.anulaveis().contains(coluna));
          Object valor = Valores.paraSql(bruto, tipo);
          if (valor == null) {
            ps.setNull(i + 1, tipo);
          } else {
            ps.setObject(i + 1, valor);
          }
        }
        ps.addBatch();
        if (++pendentes == TAMANHO_LOTE) {
          ps.executeBatch();
          pendentes = 0;
        }
      }
      if (pendentes > 0) {
        ps.executeBatch();
      }
    } finally {
      if (identityInsert) {
        executar(conn, "SET IDENTITY_INSERT " + nomeTabela + " OFF");
      }
    }
    return linhas.size();
  }

  /** Gera o comando MERGE parametrizado (uma linha por execucao). */
  static String sqlMerge(String nomeTabela, List<String> colunas, List<String> chave) {
    String origem = colunas.stream().map(c -> "? AS [" + c + "]").collect(Collectors.joining(", "));
    String condicao =
        chave.stream()
            .map(c -> "d.[" + c + "] = s.[" + c + "]")
            .collect(Collectors.joining(" AND "));
    String atualizacao =
        colunas.stream()
            .filter(c -> !chave.contains(c))
            .map(c -> "d.[" + c + "] = s.[" + c + "]")
            .collect(Collectors.joining(", "));
    String lista = colunas.stream().map(c -> "[" + c + "]").collect(Collectors.joining(", "));
    String valores = colunas.stream().map(c -> "s.[" + c + "]").collect(Collectors.joining(", "));

    StringBuilder sql = new StringBuilder();
    sql.append("MERGE ").append(nomeTabela).append(" WITH (HOLDLOCK) AS d ");
    sql.append("USING (SELECT ").append(origem).append(") AS s ");
    sql.append("ON ").append(condicao).append(' ');
    if (!atualizacao.isEmpty()) {
      sql.append("WHEN MATCHED THEN UPDATE SET ").append(atualizacao).append(' ');
    }
    sql.append("WHEN NOT MATCHED THEN INSERT (").append(lista).append(") ");
    sql.append("VALUES (").append(valores).append(");");
    return sql.toString();
  }

  private static void executar(Connection conn, String sql) throws SQLException {
    try (Statement st = conn.createStatement()) {
      st.execute(sql);
    }
  }

  /** Colunas, tipos, chave primaria e coluna identity da tabela no banco de destino. */
  record EstruturaTabela(
      Map<String, Integer> tipos, Set<String> anulaveis, List<String> chave, String identity) {

    boolean temIdentity() {
      return identity != null;
    }

    static EstruturaTabela ler(Connection conn, String schema, String tabela) throws SQLException {
      DatabaseMetaData meta = conn.getMetaData();
      Map<String, Integer> tipos = new LinkedHashMap<>();
      Set<String> anulaveis = new HashSet<>();
      String identity = null;
      try (ResultSet rs = meta.getColumns(null, schema, tabela, null)) {
        while (rs.next()) {
          String coluna = rs.getString("COLUMN_NAME");
          tipos.put(coluna, rs.getInt("DATA_TYPE"));
          if (rs.getInt("NULLABLE") == DatabaseMetaData.columnNullable) {
            anulaveis.add(coluna);
          }
          if ("YES".equals(rs.getString("IS_AUTOINCREMENT"))) {
            identity = coluna;
          }
        }
      }
      if (tipos.isEmpty()) {
        throw new IllegalStateException(
            "Tabela " + schema + "." + tabela + " nao existe no banco de destino");
      }
      Map<Short, String> chavePorPosicao = new TreeMap<>();
      try (ResultSet rs = meta.getPrimaryKeys(null, schema, tabela)) {
        while (rs.next()) {
          chavePorPosicao.put(rs.getShort("KEY_SEQ"), rs.getString("COLUMN_NAME"));
        }
      }
      if (chavePorPosicao.isEmpty()) {
        throw new IllegalStateException(
            "Tabela " + schema + "." + tabela + " precisa de chave primaria no destino");
      }
      return new EstruturaTabela(
          tipos, anulaveis, new ArrayList<>(chavePorPosicao.values()), identity);
    }
  }
}
