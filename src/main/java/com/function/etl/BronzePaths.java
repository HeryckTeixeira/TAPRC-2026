package com.function.etl;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Monta o caminho dos arquivos no container bronze.
 *
 * <pre>
 * bronze/
 * └── itsm/                      fonte
 *     └── chamado/               entidade
 *         └── ano=2026/
 *             └── mes=10/
 *                 └── dia=16/
 *                     └── chamado_20261016T134500Z.json
 * </pre>
 *
 * <p>O nome do container ("bronze") nao entra no caminho do blob.
 */
public final class BronzePaths {

  private static final DateTimeFormatter CARIMBO =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

  private BronzePaths() {}

  /** Caminho do blob para a extracao da tabela feita no instante informado (sempre em UTC). */
  public static String caminho(Tabela tabela, Instant instante) {
    ZonedDateTime utc = instante.atZone(ZoneOffset.UTC);
    return String.format(
        "%s/%s/ano=%04d/mes=%02d/dia=%02d/%s_%s.json",
        Tabela.FONTE,
        tabela.entidade(),
        utc.getYear(),
        utc.getMonthValue(),
        utc.getDayOfMonth(),
        tabela.entidade(),
        CARIMBO.format(utc));
  }

  /** Prefixo que agrupa todos os arquivos de uma entidade. */
  public static String prefixoEntidade(Tabela tabela) {
    return Tabela.FONTE + "/" + tabela.entidade() + "/";
  }
}
