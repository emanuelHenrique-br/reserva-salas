package br.edu.utfpr.reservas.servidor;

import static br.edu.utfpr.reservas.servidor.ConsoleServidor.aviso;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.exibir;
import static br.edu.utfpr.reservas.servidor.rede.ProcessosJava.acompanharJanela;

import br.edu.utfpr.reservas.comum.TemaSwing;
import br.edu.utfpr.reservas.servidor.persistencia.BancoDados;
import br.edu.utfpr.reservas.servidor.protocolo.ProcessadorRequisicoes;
import br.edu.utfpr.reservas.servidor.rede.TratadorCliente;
import br.edu.utfpr.reservas.servidor.ui.JanelaServidor;

import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;

import javax.swing.SwingUtilities;

/** Entrada do servidor: janela Swing por padrao ou execucao TCP pelo terminal. */
public final class ServidorApp {
    private ServidorApp() {}

    public static void main(String[] args) {
        if (args.length == 0 || Arrays.asList(args).contains("--gui")) {
            SwingUtilities.invokeLater(
                    () -> {
                        TemaSwing.aplicar();
                        new JanelaServidor(args).setVisible(true);
                    });
            return;
        }
        String url = "jdbc:sqlite:reservas.db";
        String[] argumentos =
                Arrays.stream(args).filter(arg -> !arg.equals("--terminal")).toArray(String[]::new);
        BufferedReader teclado =
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        int porta = -1;
        try {
            String portaTexto = null;
            Long janelaPid = null;
            for (int i = 0; i < argumentos.length; i++) {
                switch (argumentos[i]) {
                    case "--db" -> url = "jdbc:sqlite:" + argumentos[++i];
                    case "--port" -> portaTexto = argumentos[++i];
                    case "--parent-pid" -> janelaPid = Long.parseLong(argumentos[++i]);
                    default ->
                            throw new IllegalArgumentException(
                                    "Argumento desconhecido: " + args[i]);
                }
            }
            if (janelaPid != null) acompanharJanela(janelaPid);
            if (portaTexto == null) {
                aviso("ENTRADA", "Qual porta o servidor deve usar?");
                portaTexto = teclado.readLine();
            }
            porta = Integer.parseInt(portaTexto);
            if (porta < 1 || porta > 65535) {
                aviso("ERRO", "Porta invalida (1 a 65535).");
                System.exit(1);
            }
            try (ServerSocket serverSocket = new ServerSocket(porta)) {
                // Reserva a porta antes de carregar bibliotecas ou modificar o banco.

                BancoDados banco = new BancoDados(url.substring("jdbc:sqlite:".length()));
                banco.iniciarBanco();
                MonitorServidor monitor = new MonitorServidor(banco);
                ProcessadorRequisicoes processador = new ProcessadorRequisicoes(banco, monitor);
                JsonObject inicio = new JsonObject();
                inicio.addProperty("event", "SERVIDOR_INICIADO");
                inicio.addProperty("port", Integer.toString(porta));
                inicio.addProperty("database", url.substring("jdbc:sqlite:".length()));
                inicio.addProperty("history_table", "historico_operacoes");
                inicio.addProperty("history_view", "historico_visual");
                inicio.addProperty(
                        "message",
                        "Servidor das entregas 1, 2 e 3 iniciado. Aguardando clientes...");
                exibir("SERVIDOR INICIADO", inicio);
                monitor.iniciarMonitorSessoes();
                while (true) {
                    Socket socket = serverSocket.accept();
                    socket.setSoTimeout(300_000);
                    new TratadorCliente(socket, processador).start();
                }
            }
        } catch (NumberFormatException e) {
            aviso("ERRO", "Porta deve ser um numero.");
            System.exit(1);
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            aviso("ERRO", e.getMessage() + " Use --port NUMERO ou --db ARQUIVO.");
            System.exit(1);
        } catch (BindException e) {
            aviso(
                    "ERRO_PORTA",
                    "A porta "
                            + porta
                            + " ja esta em uso. Se o servidor ja estiver aberto, conecte o cliente"
                            + " a essa porta; para iniciar outro servidor, escolha outra porta.");
            System.exit(1);
        } catch (IOException | SQLException e) {
            aviso("ERRO", "Erro ao iniciar servidor: " + e.getMessage());
            System.exit(1);
        }
    }
}
