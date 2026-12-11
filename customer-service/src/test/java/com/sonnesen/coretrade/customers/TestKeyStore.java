package com.sonnesen.coretrade.customers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Keystore PKCS12 descartável para os testes {@code @SpringBootTest}. Os certificados reais
 * ({@code certificates/<serviço>/*.p12}) são gerados por certificates/generate-all.sh e ficam fora do git,
 * mas o contexto Spring carrega os SSL bundles já na inicialização: sem este keystore, um clone
 * limpo não passa em contextLoads. Gerado com o keytool do próprio JDK, uma vez por JVM de teste.
 */
final class TestKeyStore {

    static final String ALIAS = "customer-service";
    static final String PASSWORD = "changeit";

    private static Path keyStore;

    private TestKeyStore() {}

    /** Aponta keystore e truststore (servidor e bundles) para o keystore descartável. */
    static void register(DynamicPropertyRegistry registry) {
        String location = path().toString();
        registry.add("SERVER_SSL_KEY_STORE", () -> location);
        registry.add("SERVER_SSL_TRUST_STORE", () -> location);
        registry.add("SERVER_SSL_KEY_STORE_PASSWORD", () -> PASSWORD);
        registry.add("SERVER_SSL_TRUST_STORE_PASSWORD", () -> PASSWORD);
        registry.add("SERVER_SSL_KEY_ALIAS", () -> ALIAS);
    }

    private static synchronized Path path() {
        if (keyStore == null) {
            keyStore = generate();
        }
        return keyStore;
    }

    private static Path generate() {
        try {
            Path dir = Files.createTempDirectory("test-keystore");
            Path file = dir.resolve(ALIAS + ".p12");
            Path keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
            Process process = new ProcessBuilder(List.of(
                            keytool.toString(),
                            "-genkeypair",
                            "-alias",
                            ALIAS,
                            "-keyalg",
                            "RSA",
                            "-keysize",
                            "2048",
                            "-dname",
                            "CN=" + ALIAS,
                            "-validity",
                            "1",
                            "-storetype",
                            "PKCS12",
                            "-keystore",
                            file.toString(),
                            "-storepass",
                            PASSWORD))
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes());
            if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
                throw new IllegalStateException("keytool falhou ao gerar o keystore de teste: " + output);
            }
            file.toFile().deleteOnExit();
            dir.toFile().deleteOnExit();
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gerar o keystore de teste", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Geração do keystore de teste interrompida", e);
        }
    }
}
