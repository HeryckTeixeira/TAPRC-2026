package com.function;

import com.function.etl.Carregador;
import com.microsoft.azure.functions.ExecutionContext;
import com.microsoft.azure.functions.annotation.FunctionName;
import com.microsoft.azure.functions.annotation.TimerTrigger;

/**
 * Popula o banco de destino com o arquivo mais recente de cada tabela no container bronze,
 * respeitando a ordem das chaves estrangeiras. Roda uma vez ao dia, depois das extracoes.
 */
public class LoadDestino {

  @FunctionName("LoadDestino")
  public void run(
      @TimerTrigger(name = "timerInfo", schedule = Agenda.CARGA) String timerInfo,
      final ExecutionContext context) {
    Carregador.carregar(context.getLogger());
  }
}
