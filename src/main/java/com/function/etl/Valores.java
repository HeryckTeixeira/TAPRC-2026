package com.function.etl;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Base64;

/** Conversao de valores entre o JDBC e o JSON da camada bronze. */
public final class Valores {

  private Valores() {}

  /**
   * Converte o valor lido do banco de origem para algo que o JSON represente sem perda: datas e
   * horas viram texto ISO-8601 (ex.: 2026-10-16T13:45:00.123), numeros e booleanos ficam como
   * estao.
   */
  public static Object paraJson(Object valor) {
    if (valor == null
        || valor instanceof String
        || valor instanceof Number
        || valor instanceof Boolean) {
      return valor;
    }
    if (valor instanceof Timestamp ts) {
      return ts.toLocalDateTime().toString();
    }
    if (valor instanceof Date data) {
      return data.toLocalDate().toString();
    }
    if (valor instanceof Time hora) {
      return hora.toLocalTime().toString();
    }
    if (valor instanceof byte[] bytes) {
      return Base64.getEncoder().encodeToString(bytes);
    }
    return valor.toString();
  }

  /**
   * Converte o valor vindo do JSON para o tipo da coluna de destino ({@link java.sql.Types}).
   * Retorna null para valores nulos.
   */
  public static Object paraSql(Object valor, int tipoSql) {
    if (valor == null) {
      return null;
    }
    String texto = valor.toString();
    switch (tipoSql) {
      case Types.TIMESTAMP:
        return Timestamp.valueOf(LocalDateTime.parse(texto));
      case Types.TIMESTAMP_WITH_TIMEZONE:
      case microsoft.sql.Types.DATETIMEOFFSET:
        return OffsetDateTime.parse(texto);
      case Types.DATE:
        return Date.valueOf(LocalDate.parse(texto));
      case Types.TIME:
        return Time.valueOf(LocalTime.parse(texto));
      case Types.BIT:
      case Types.BOOLEAN:
        return valor instanceof Boolean b ? b : "1".equals(texto) || Boolean.parseBoolean(texto);
      case Types.TINYINT:
      case Types.SMALLINT:
      case Types.INTEGER:
        return Integer.valueOf(texto);
      case Types.BIGINT:
        return Long.valueOf(texto);
      case Types.DECIMAL:
      case Types.NUMERIC:
        return new BigDecimal(texto);
      case Types.REAL:
      case Types.FLOAT:
      case Types.DOUBLE:
        return Double.valueOf(texto);
      case Types.BINARY:
      case Types.VARBINARY:
      case Types.LONGVARBINARY:
        return Base64.getDecoder().decode(texto);
      default:
        return valor;
    }
  }
}
