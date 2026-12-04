package com.function.etl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Le a configuracao das variaveis de ambiente (App settings da Function App / local.settings.json).
 *
 * <p>Banco de origem: HOST, DATABASE, DB_USER, DB_PASSWORD.
 *
 * <p>Banco de destino: DEST_HOST, DEST_DATABASE, DEST_USER, DEST_PASSWORD (e DEST_SCHEMA, padrao
 * "itsm").
 *
 * <p>Storage: BRONZE_STORAGE_CONNECTION (se ausente, usa AzureWebJobsStorage) e BRONZE_CONTAINER
 * (padrao "bronze").
 */
public final class Config {

  private Config() {}

  /** Abre conexao com o banco de origem (somente leitura). */
  public static Connection conexaoOrigem() throws SQLException {
    return conectar("HOST", "DATABASE", "DB_USER", "DB_PASSWORD");
  }

  /** Abre conexao com o banco de destino. */
  public static Connection conexaoDestino() throws SQLException {
    return conectar("DEST_HOST", "DEST_DATABASE", "DEST_USER", "DEST_PASSWORD");
  }

  /** Schema das tabelas no banco de destino. */
  public static String schemaDestino() {
    return opcional("DEST_SCHEMA", "itsm");
  }

  /** Connection string da conta de storage que tem o container bronze. */
  public static String storageConnection() {
    String valor = System.getenv("BRONZE_STORAGE_CONNECTION");
    if (valor == null || valor.isBlank()) {
      valor = obrigatorias("AzureWebJobsStorage").get(0);
    }
    return valor;
  }

  /** Nome do container da camada bronze. */
  public static String containerBronze() {
    return opcional("BRONZE_CONTAINER", "bronze");
  }

  /** Monta a URL JDBC do Azure SQL. */
  static String urlJdbc(String servidor, String banco) {
    return "jdbc:sqlserver://"
        + servidor
        + ":1433;database="
        + banco
        + ";encrypt=true;trustServerCertificate=false;loginTimeout=30;";
  }

  private static Connection conectar(String host, String banco, String usuario, String senha)
      throws SQLException {
    List<String> v = obrigatorias(host, banco, usuario, senha);
    return DriverManager.getConnection(urlJdbc(v.get(0), v.get(1)), v.get(2), v.get(3));
  }

  private static List<String> obrigatorias(String... nomes) {
    List<String> valores = new ArrayList<>();
    List<String> faltando = new ArrayList<>();
    for (String nome : nomes) {
      String valor = System.getenv(nome);
      if (valor == null || valor.isBlank()) {
        faltando.add(nome);
      }
      valores.add(valor);
    }
    if (!faltando.isEmpty()) {
      throw new IllegalStateException("Variaveis de ambiente nao definidas: " + faltando);
    }
    return valores;
  }

  private static String opcional(String nome, String padrao) {
    String valor = System.getenv(nome);
    return valor == null || valor.isBlank() ? padrao : valor;
  }
}
