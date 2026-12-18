import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import javax.swing.*;
import javax.tools.ToolProvider;

/** Mantem os atalhos de duplo clique; a aplicacao fica em src/main/java. */
public final class Iniciar {
    public static void main(String[] args) {
        try {
            if (args.length == 0 || !Set.of("Cliente", "Servidor").contains(args[0]))
                throw new IllegalArgumentException("Escolha Cliente ou Servidor.");
            Path raiz = Path.of("").toAbsolutePath();
            Path fontes = raiz.resolve("src/main/java");
            if (!Files.isDirectory(fontes))
                throw new IOException("Abra o atalho dentro da pasta extraida do projeto.");
            Path lib = raiz.resolve("lib");
            if (!Files.isDirectory(lib) || bibliotecas(lib).size() < 4) prepararMaven(raiz);
            Path classes = raiz.resolve("build").resolve(args[0].toLowerCase(Locale.ROOT));
            Files.createDirectories(classes);
            var compilador = ToolProvider.getSystemJavaCompiler();
            if (compilador == null) throw new IOException("Instale o JDK 17 ou superior.");
            List<String> opcoes =
                    new ArrayList<>(
                            List.of(
                                    "--release",
                                    "17",
                                    "-encoding",
                                    "UTF-8",
                                    "-cp",
                                    String.join(java.io.File.pathSeparator, bibliotecas(lib).stream().map(Path::toString).toList()),
                                    "-d",
                                    classes.toString()));
            try (var arquivos = Files.walk(fontes)) {
                arquivos.filter(p -> p.toString().endsWith(".java"))
                        .sorted()
                        .forEach(p -> opcoes.add(p.toString()));
            }
            ByteArrayOutputStream erros = new ByteArrayOutputStream();
            if (compilador.run(null, erros, erros, opcoes.toArray(String[]::new)) != 0)
                throw new IOException(
                        "Falha ao compilar:\n" + erros.toString(StandardCharsets.UTF_8));
            List<URL> caminhos = new ArrayList<>();
            caminhos.add(classes.toUri().toURL());
            for (Path jar : bibliotecas(lib)) caminhos.add(jar.toUri().toURL());
            var loader =
                    new URLClassLoader(
                            caminhos.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
            Thread.currentThread().setContextClassLoader(loader);
            String principal =
                    args[0].equals("Cliente")
                            ? "br.edu.utfpr.reservas.cliente.ClienteApp"
                            : "br.edu.utfpr.reservas.servidor.ServidorApp";
            loader.loadClass(principal)
                    .getMethod("main", String[].class)
                    .invoke(null, (Object) Arrays.copyOfRange(args, 1, args.length));
        } catch (Exception e) {
            if (Arrays.asList(args).contains("--terminal")) {
                e.printStackTrace();
                System.exit(1);
            }
            JTextArea texto = new JTextArea(e.getMessage(), 12, 70);
            texto.setEditable(false);
            texto.setLineWrap(true);
            texto.setWrapStyleWord(true);
            JOptionPane.showMessageDialog(
                    null,
                    new JScrollPane(texto),
                    "Falha ao abrir o projeto",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static List<Path> bibliotecas(Path pasta) throws IOException {
        try (var arquivos = Files.list(pasta)) {
            return arquivos.filter(p -> p.toString().endsWith(".jar")).sorted().toList();
        }
    }

    private static void prepararMaven(Path raiz) throws IOException, InterruptedException {
        Files.createDirectories(raiz.resolve("build"));
        Path log = raiz.resolve("build/primeira-compilacao.log");
        List<String> comando =
                System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")
                        ? List.of(
                                "cmd.exe",
                                "/d",
                                "/c",
                                "mvnw.cmd",
                                "--batch-mode",
                                "--no-transfer-progress",
                                "-DskipTests",
                                "package")
                        : List.of(
                                "sh",
                                "./mvnw",
                                "--batch-mode",
                                "--no-transfer-progress",
                                "-DskipTests",
                                "package");
        Process processo =
                new ProcessBuilder(comando)
                        .directory(raiz.toFile())
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start();
        if (processo.waitFor() != 0)
            throw new IOException("Maven nao concluiu a primeira compilacao. Consulte " + log);
    }
}
