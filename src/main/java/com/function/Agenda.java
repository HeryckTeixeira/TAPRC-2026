package com.function;

/**
 * Horarios (CRON com segundos, em UTC) das Functions do pipeline. Rodam uma vez ao dia.
 *
 * <p>05:00 UTC = 02:00 em Brasilia: extracao da origem para o bronze. 05:30 UTC = 02:30 em
 * Brasilia: carga do bronze para o banco de destino, depois que as extracoes terminaram.
 */
final class Agenda {

  /** Todo dia as 05:00 UTC. */
  static final String EXTRACAO = "0 0 5 * * *";

  /** Todo dia as 05:30 UTC. */
  static final String CARGA = "0 30 5 * * *";

  private Agenda() {}
}
