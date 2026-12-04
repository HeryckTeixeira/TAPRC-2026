package com.function;

import com.function.etl.Extrator;
import com.function.etl.Tabela;
import com.microsoft.azure.functions.ExecutionContext;
import com.microsoft.azure.functions.annotation.FunctionName;
import com.microsoft.azure.functions.annotation.TimerTrigger;

/**
 * Extrai itsm.chamado_status_historico do banco de origem para o container bronze, uma vez ao dia.
 */
public class ExtractChamadoStatusHistorico {

  @FunctionName("ExtractChamadoStatusHistorico")
  public void run(
      @TimerTrigger(name = "timerInfo", schedule = Agenda.EXTRACAO) String timerInfo,
      final ExecutionContext context) {
    Extrator.extrair(Tabela.CHAMADO_STATUS_HISTORICO, context.getLogger());
  }
}
