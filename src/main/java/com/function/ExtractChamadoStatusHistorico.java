package com.function;

import java.sql.*;
import java.time.*;
import com.microsoft.azure.functions.annotation.*;
import com.microsoft.azure.functions.*;

public class ExtractChamadoStatusHistorico {

    @FunctionName("ExtractChamadoStatusHistorico")
    public void run(
        @TimerTrigger(name = "myTimer", schedule = "0 * * * * *") String timerInfo,
        final ExecutionContext context
    ) {
        context.getLogger().info("tabela chamado_status_historico - " + LocalDateTime.now());

        String server   = System.getenv("HOST");
        String database = System.getenv("DATABASE");
        String user     = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");

        if (server == null || database == null || user == null || password == null) {
            context.getLogger().severe("Defina HOST, DATABASE, DB_USER e DB_PASSWORD");
            return;
        }

        context.getLogger().info("servidor=" + server + ", banco=" + database + ", usuario=" + user);

        String url = "jdbc:sqlserver://" + server + ":1433;"
                + "database=" + database + ";"
                + "encrypt=true;"
                + "trustServerCertificate=false;"
                + "loginTimeout=30;";

        String query = "SELECT * FROM itsm.chamado_status_historico";

        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(query)) {

            ResultSetMetaData meta = rs.getMetaData();
            int colunas = meta.getColumnCount();
            int linhas = 0;

            while (rs.next()) {
                StringBuilder sb = new StringBuilder("ChamadoStatusHistorico ->");
                for (int i = 1; i <= colunas; i++) {
                    sb.append(" ").append(meta.getColumnName(i)).append("=").append(rs.getObject(i));
                }
                context.getLogger().info(sb.toString());
                linhas++;
            }
            context.getLogger().info("Total de registros lidos: " + linhas);

        } catch (SQLException e) {
            context.getLogger().severe("Erro ao ler itsm.chamado_status_historico: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}