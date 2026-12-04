package com.function.etl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EtlTest {

  @Test
  void caminhoSegueEstruturaDoBronze() {
    Instant instante = Instant.parse("2026-10-16T13:45:00Z");
    assertEquals(
        "itsm/chamado/ano=2026/mes=10/dia=16/chamado_20261016T134500Z.json",
        BronzePaths.caminho(Tabela.CHAMADO, instante));
  }

  @Test
  void caminhoUsaZerosAEsquerdaParaOrdenarPorNome() {
    Instant instante = Instant.parse("2026-02-03T04:05:06Z");
    assertEquals(
        "itsm/sla/ano=2026/mes=02/dia=03/sla_20260203T040506Z.json",
        BronzePaths.caminho(Tabela.SLA, instante));
  }

  @Test
  void datasVoltamDoJsonComOMesmoValor() {
    Timestamp original = Timestamp.valueOf(LocalDateTime.parse("2026-10-16T13:45:00.123456"));
    Object json = Valores.paraJson(original);
    assertEquals("2026-10-16T13:45:00.123456", json);
    assertEquals(original, Valores.paraSql(json, Types.TIMESTAMP));
  }

  @Test
  void converteTiposBasicosParaOTipoDaColuna() {
    assertEquals(Boolean.TRUE, Valores.paraSql(true, Types.BIT));
    assertEquals(42L, Valores.paraSql(42, Types.BIGINT));
    assertEquals(7, Valores.paraSql(7, Types.INTEGER));
    assertEquals(new BigDecimal("10.50"), Valores.paraSql(new BigDecimal("10.50"), Types.DECIMAL));
    assertEquals("texto", Valores.paraSql("texto", Types.NVARCHAR));
    assertNull(Valores.paraSql(null, Types.TIMESTAMP));
  }

  @Test
  void mergeAtualizaSoColunasForaDaChave() {
    String sql =
        Carregador.sqlMerge("[itsm].[fila]", List.of("id_fila", "nm_fila"), List.of("id_fila"));
    assertEquals(
        "MERGE [itsm].[fila] WITH (HOLDLOCK) AS d USING (SELECT ? AS [id_fila], ? AS [nm_fila]) AS s"
            + " ON d.[id_fila] = s.[id_fila] WHEN MATCHED THEN UPDATE SET d.[nm_fila] = s.[nm_fila]"
            + " WHEN NOT MATCHED THEN INSERT ([id_fila], [nm_fila]) VALUES (s.[id_fila], s.[nm_fila]);",
        sql);
  }

  @Test
  void jsonDoBronzeEhLidoComoListaDeLinhas() {
    List<Map<String, Object>> linhas =
        Carregador.lerJson("[{\"id_fila\":1,\"fl_ativo\":true,\"vl\":1.5}]");
    assertEquals(1, linhas.size());
    assertEquals(1, linhas.get(0).get("id_fila"));
    assertEquals(new BigDecimal("1.5"), linhas.get(0).get("vl"));
  }

  /** Relacoes de FK do schema itsm (filho -> pais). */
  private static final Map<Tabela, List<Tabela>> FKS =
      Map.of(
          Tabela.ANALISTA, List.of(Tabela.FILA),
          Tabela.SOLICITANTE, List.of(Tabela.CLIENTE_ORGANIZACAO),
          Tabela.CHAMADO,
              List.of(
                  Tabela.CATEGORIA,
                  Tabela.CLIENTE_ORGANIZACAO,
                  Tabela.SOLICITANTE,
                  Tabela.FILA,
                  Tabela.ANALISTA),
          Tabela.CHAMADO_SLA, List.of(Tabela.CHAMADO, Tabela.SLA),
          Tabela.CHAMADO_STATUS_HISTORICO, List.of(Tabela.CHAMADO, Tabela.FILA, Tabela.ANALISTA),
          Tabela.CSAT_AVALIACAO, List.of(Tabela.CHAMADO, Tabela.ANALISTA));

  @Test
  void ordemDeCargaRespeitaChavesEstrangeiras() {
    FKS.forEach(
        (filho, pais) ->
            pais.forEach(
                pai ->
                    assertTrue(
                        pai.ordinal() < filho.ordinal(),
                        pai + " precisa ser carregada antes de " + filho)));
  }
}
