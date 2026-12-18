package br.edu.utfpr.reservas.servidor.rede;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Ciclo de vida do processo filho que atende a janela do servidor. */
public final class ProcessosJava {
    private ProcessosJava() {}

    public static void acompanharJanela(long pid) throws IOException {
        ProcessHandle janela =
                ProcessHandle.of(pid)
                        .filter(ProcessHandle::isAlive)
                        .orElseThrow(
                                () ->
                                        new IOException(
                                                "A janela que iniciou o servidor foi encerrada."));
        if (pid == ProcessHandle.current().pid())
            throw new IOException("Processo da janela invalido.");
        Thread vigia =
                new Thread(
                        () -> {
                            try {
                                while (janela.isAlive()) Thread.sleep(250);
                                System.exit(0);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        },
                        "acompanhar-janela-servidor");
        vigia.setDaemon(true);
        vigia.start();
    }

    public static void encerrarFilho(Process processo) throws InterruptedException {
        if (processo == null || !processo.isAlive()) return;
        processo.destroy();
        if (!processo.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
            processo.destroyForcibly();
            processo.waitFor();
        }
    }

    public static List<String> comandoServidor(int porta, String banco, long janelaPid) {
        Set<String> entradas = new LinkedHashSet<>();
        for (String entrada :
                System.getProperty("java.class.path", "").split(java.io.File.pathSeparator))
            if (!entrada.isBlank()) entradas.add(entrada);
        ClassLoader loader = ProcessosJava.class.getClassLoader();
        while (loader != null) {
            if (loader instanceof java.net.URLClassLoader urls)
                for (java.net.URL url : urls.getURLs())
                    try {
                        entradas.add(java.nio.file.Path.of(url.toURI()).toString());
                    } catch (java.net.URISyntaxException e) {
                        throw new IllegalStateException("Classpath invalido", e);
                    }
            loader = loader.getParent();
        }
        String executavel =
                java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString();
        return List.of(
                executavel,
                "-Dfile.encoding=UTF-8",
                "-cp",
                String.join(java.io.File.pathSeparator, entradas),
                "br.edu.utfpr.reservas.servidor.ServidorApp",
                "--terminal",
                "--port",
                Integer.toString(porta),
                "--db",
                banco,
                "--parent-pid",
                Long.toString(janelaPid));
    }
}
