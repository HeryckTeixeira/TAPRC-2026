/*
  Banco de DESTINO - cria o schema itsm com as mesmas tabelas, chaves e FKs da origem.

  Rodar uma vez no banco de destino (ex.: Query editor do Azure SQL) antes da primeira carga.
  As chaves primarias NAO sao IDENTITY: o destino guarda os mesmos IDs da origem, para que as
  chaves estrangeiras continuem apontando para os mesmos registros.
  (Se preferir IDENTITY, a Function LoadDestino liga o IDENTITY_INSERT sozinha.)

  Ordem de criacao = ordem de carga = pais antes dos filhos.
*/

IF SCHEMA_ID('itsm') IS NULL EXEC('CREATE SCHEMA itsm');
GO

-- Nivel 0: tabelas sem chave estrangeira ----------------------------------------------------

CREATE TABLE itsm.fila (
    id_fila             INT            NOT NULL CONSTRAINT PK_itsm_fila PRIMARY KEY,
    cd_fila             NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_fila_cd UNIQUE,
    nm_fila             NVARCHAR(150)  NOT NULL,
    ds_descricao        NVARCHAR(300)  NULL,
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.categoria (
    id_categoria        INT            NOT NULL CONSTRAINT PK_itsm_categoria PRIMARY KEY,
    cd_categoria        NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_categoria_cd UNIQUE,
    nm_categoria        NVARCHAR(150)  NOT NULL,
    ds_descricao        NVARCHAR(300)  NULL,
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.cliente_organizacao (
    id_cliente_organizacao INT          NOT NULL CONSTRAINT PK_itsm_cliente_organizacao PRIMARY KEY,
    cd_cliente_organizacao NVARCHAR(50) NOT NULL CONSTRAINT UQ_itsm_cliente_organizacao_cd UNIQUE,
    nm_cliente_organizacao NVARCHAR(200) NOT NULL,
    nr_cnpj             NVARCHAR(20)   NULL,
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.sla (
    id_sla              INT            NOT NULL CONSTRAINT PK_itsm_sla PRIMARY KEY,
    cd_sla              NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_sla_cd UNIQUE,
    nm_sla              NVARCHAR(150)  NOT NULL,
    qt_meta_minutos     INT            NOT NULL,
    ds_descricao        NVARCHAR(300)  NULL,
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);
GO

-- Nivel 1 -------------------------------------------------------------------------------------

CREATE TABLE itsm.analista (
    id_analista         INT            NOT NULL CONSTRAINT PK_itsm_analista PRIMARY KEY,
    cd_analista         NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_analista_cd UNIQUE,
    nm_analista         NVARCHAR(200)  NOT NULL,
    ds_email            NVARCHAR(200)  NULL,
    ds_nivel            NVARCHAR(10)   NOT NULL,
    id_fila_atual       INT            NULL
        CONSTRAINT FK_itsm_analista_fila REFERENCES itsm.fila (id_fila),
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.solicitante (
    id_solicitante      INT            NOT NULL CONSTRAINT PK_itsm_solicitante PRIMARY KEY,
    cd_solicitante      NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_solicitante_cd UNIQUE,
    id_cliente_organizacao INT         NOT NULL
        CONSTRAINT FK_itsm_solicitante_cliente_org
        REFERENCES itsm.cliente_organizacao (id_cliente_organizacao),
    nm_solicitante      NVARCHAR(200)  NOT NULL,
    ds_email            NVARCHAR(200)  NULL,
    ds_telefone         NVARCHAR(50)   NULL,
    fl_ativo            BIT            NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);
GO

-- Nivel 2 -------------------------------------------------------------------------------------

CREATE TABLE itsm.chamado (
    id_chamado          BIGINT         NOT NULL CONSTRAINT PK_itsm_chamado PRIMARY KEY,
    nr_chamado          NVARCHAR(50)   NOT NULL CONSTRAINT UQ_itsm_chamado_nr UNIQUE,
    ds_tipo_chamado     NVARCHAR(50)   NOT NULL,
    ds_status_chamado   NVARCHAR(30)   NOT NULL,
    ds_prioridade       NVARCHAR(20)   NOT NULL,
    dt_criacao          DATETIME2(0)   NOT NULL,
    dt_resolucao        DATETIME2(0)   NULL,
    dt_ultima_atualizacao DATETIME2(0) NOT NULL,
    id_analista_atual   INT            NULL
        CONSTRAINT FK_itsm_chamado_analista REFERENCES itsm.analista (id_analista),
    id_reporter         INT            NOT NULL
        CONSTRAINT FK_itsm_chamado_reporter REFERENCES itsm.solicitante (id_solicitante),
    id_categoria        INT            NULL
        CONSTRAINT FK_itsm_chamado_categoria REFERENCES itsm.categoria (id_categoria),
    id_cliente_organizacao INT         NOT NULL
        CONSTRAINT FK_itsm_chamado_cliente_org
        REFERENCES itsm.cliente_organizacao (id_cliente_organizacao),
    id_fila_atual       INT            NULL
        CONSTRAINT FK_itsm_chamado_fila REFERENCES itsm.fila (id_fila),
    ds_titulo           NVARCHAR(250)  NULL,
    ds_descricao        NVARCHAR(MAX)  NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);
GO

-- Nivel 3 -------------------------------------------------------------------------------------

CREATE TABLE itsm.chamado_sla (
    id_chamado_sla      BIGINT         NOT NULL CONSTRAINT PK_itsm_chamado_sla PRIMARY KEY,
    id_chamado          BIGINT         NOT NULL
        CONSTRAINT FK_itsm_chamado_sla_chamado REFERENCES itsm.chamado (id_chamado),
    id_sla              INT            NOT NULL
        CONSTRAINT FK_itsm_chamado_sla_sla REFERENCES itsm.sla (id_sla),
    fl_breach           BIT            NOT NULL,
    qt_tempo_restante_minutos  INT     NULL,
    qt_tempo_decorrido_minutos INT     NULL,
    qt_meta_minutos     INT            NOT NULL,
    dt_referencia       DATETIME2(0)   NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.chamado_status_historico (
    id_chamado_status_historico BIGINT NOT NULL
        CONSTRAINT PK_itsm_chamado_status_historico PRIMARY KEY,
    id_chamado          BIGINT         NOT NULL
        CONSTRAINT FK_itsm_chamado_status_hist_chamado REFERENCES itsm.chamado (id_chamado),
    ds_status_chamado   NVARCHAR(30)   NOT NULL,
    dt_inicio_status    DATETIME2(0)   NOT NULL,
    dt_fim_status       DATETIME2(0)   NULL,
    qt_tempo_status_minutos INT        NULL,
    id_analista_responsavel INT        NULL
        CONSTRAINT FK_itsm_chamado_status_hist_analista REFERENCES itsm.analista (id_analista),
    id_fila             INT            NULL
        CONSTRAINT FK_itsm_chamado_status_hist_fila REFERENCES itsm.fila (id_fila),
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);

CREATE TABLE itsm.csat_avaliacao (
    id_csat_avaliacao   BIGINT         NOT NULL CONSTRAINT PK_itsm_csat_avaliacao PRIMARY KEY,
    id_chamado          BIGINT         NOT NULL
        CONSTRAINT FK_itsm_csat_chamado REFERENCES itsm.chamado (id_chamado),
    id_analista         INT            NULL
        CONSTRAINT FK_itsm_csat_analista REFERENCES itsm.analista (id_analista),
    nr_score            INT            NOT NULL,
    ds_comentario       NVARCHAR(1000) NULL,
    dt_avaliacao        DATETIME2(0)   NOT NULL,
    dt_inclusao         DATETIME2(0)   NOT NULL,
    dt_atualizacao      DATETIME2(0)   NULL,
    nm_sistema_origem   NVARCHAR(100)  NULL,
    cd_registro_origem  NVARCHAR(100)  NULL
);
GO
