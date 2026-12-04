package com.function.etl;

import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Leitura e escrita de arquivos JSON no container da camada bronze. */
public class BronzeStorage {

  private final BlobContainerClient container;

  public BronzeStorage(String connectionString, String nomeContainer) {
    this.container =
        new BlobServiceClientBuilder()
            .connectionString(connectionString)
            .buildClient()
            .getBlobContainerClient(nomeContainer);
  }

  /** Cliente usando as variaveis de ambiente (BRONZE_STORAGE_CONNECTION / BRONZE_CONTAINER). */
  public static BronzeStorage doAmbiente() {
    return new BronzeStorage(Config.storageConnection(), Config.containerBronze());
  }

  /** Grava o conteudo JSON no caminho informado, criando o container se necessario. */
  public void gravar(String caminho, String json) {
    container.createIfNotExists();
    var blob = container.getBlobClient(caminho);
    blob.upload(BinaryData.fromString(json), true);
    blob.setHttpHeaders(new BlobHttpHeaders().setContentType("application/json; charset=utf-8"));
  }

  /**
   * Caminho do arquivo mais recente da tabela. Como as pastas usam ano/mes/dia com zeros a esquerda
   * e o arquivo termina com o carimbo yyyyMMddTHHmmssZ, o maior nome e o mais recente.
   */
  public Optional<String> ultimoArquivo(Tabela tabela) {
    if (!container.exists()) {
      return Optional.empty();
    }
    ListBlobsOptions opcoes = new ListBlobsOptions().setPrefix(BronzePaths.prefixoEntidade(tabela));
    return container.listBlobs(opcoes, null).stream()
        .map(BlobItem::getName)
        .filter(nome -> nome.endsWith(".json"))
        .max(String::compareTo);
  }

  /** Conteudo do blob como texto UTF-8. */
  public String ler(String caminho) {
    byte[] bytes = container.getBlobClient(caminho).downloadContent().toBytes();
    return new String(bytes, StandardCharsets.UTF_8);
  }
}
