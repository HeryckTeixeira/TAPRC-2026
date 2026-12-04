package com.function;

import com.microsoft.azure.functions.ExecutionContext;
import com.microsoft.azure.functions.annotation.FunctionName;
import com.microsoft.azure.functions.annotation.TimerTrigger;
import java.time.LocalDateTime;

public class TimerTriggerJava1 {

  @FunctionName("TimerTriggerJava1")
  public void run(
      @TimerTrigger(name = "timerInfo", schedule = "0 */5 * * * *") String timerInfo,
      final ExecutionContext context) {
    context.getLogger().info("Hello word! " + LocalDateTime.now());
  }
}
