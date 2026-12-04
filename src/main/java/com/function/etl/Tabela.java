package com.function.etl;

/**
 * Tabelas do schema {@code itsm} extraidas da origem e carregadas no destino.
 *
 * <p>A ordem de declaracao e a ordem de carga no banco de destino: toda tabela aparece depois das
 * tabelas que ela referencia por chave estrangeira, para respeitar a integridade referencial.
 *
 * <pre>
 * nivel 0: fila, categoria, cliente_organizacao, sla       (sem FK)
 * nivel 1: analista            -> fila
 *          solicitante         -> cliente_organizacao
 * nivel 2: chamado             -> categoria, cliente_organizacao, solicitante, fila, analista
 * nivel 3: chamado_sla         -> chamado, sla
 *          chamado_status_historico -> chamado, fila, analista
 *          csat_avaliacao      -> chamado, analista
 * </pre>
 */
public enum Tabela {
  FILA("fila"),
  CATEGORIA("categoria"),
  CLIENTE_ORGANIZACAO("cliente_organizacao"),
  SLA("sla"),
  ANALISTA("analista"),
  SOLICITANTE("solicitante"),
  CHAMADO("chamado"),
  CHAMADO_SLA("chamado_sla"),
  CHAMADO_STATUS_HISTORICO("chamado_status_historico"),
  CSAT_AVALIACAO("csat_avaliacao");

  /** Fonte dos dados: primeiro nivel de pastas no container bronze. */
  public static final String FONTE = "itsm";

  private final String nome;

  Tabela(String nome) {
    this.nome = nome;
  }

  /** Nome da tabela no banco (sem schema). */
  public String nome() {
    return nome;
  }

  /** Nome da entidade no data lake: pasta e prefixo do arquivo no container bronze. */
  public String entidade() {
    return nome;
  }
}
