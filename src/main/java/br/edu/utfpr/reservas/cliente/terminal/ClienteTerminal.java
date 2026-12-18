package br.edu.utfpr.reservas.cliente.terminal;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.aviso;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.modoGrafico;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.terminal;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.titulo;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.receber;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.sessaoApos;
import static br.edu.utfpr.reservas.cliente.terminal.FormularioTerminal.perguntar;
import static br.edu.utfpr.reservas.cliente.terminal.FormularioTerminal.perguntarPorta;
import static br.edu.utfpr.reservas.cliente.terminal.ResumoTerminal.exibirResumo;

import br.edu.utfpr.reservas.cliente.protocolo.EstadoSessao;
import br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente;
import br.edu.utfpr.reservas.cliente.rede.ConexaoCliente;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Fluxo do terminal; estado da sessao, formularios e apresentacao possuem responsabilidades
 * separadas.
 */
public final class ClienteTerminal {
    private ClienteTerminal() {}

    private static String token;

    private static String role;

    private static final Map<String, JsonObject> rascunhos = new HashMap<>();

    public static void executar(String[] args) {
        BufferedReader teclado =
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            titulo("ENTREGAS 1, 2 E 3 - CLIENTE");
            terminal.println(
                    "Digite apenas o numero da opcao do menu e pressione Enter para confirmar.");
            terminal.println("Primeiro, informe onde o servidor esta executando.");

            titulo("CONEXAO COM O SERVIDOR");
            terminal.println("No mesmo computador: digite localhost ou 127.0.0.1.");
            terminal.println("Em outro computador: digite o IP dele, por exemplo 192.168.1.10.");
            String ip =
                    perguntar(teclado, "Digite o IP ou nome do servidor [Enter = localhost]: ")
                            .trim();
            if (ip.isEmpty()) ip = "localhost";
            int porta = perguntarPorta(teclado);
            try (ConexaoCliente conexao = new ConexaoCliente(ip, porta)) {
                aviso("CONECTADO", "Servidor: " + ip + ":" + porta);
                while (true) {
                    MenuTerminal.mostrarMenu(token, role);
                    terminal.print("Digite uma opcao (0 a 21): ");
                    terminal.flush();
                    String opcao = teclado.readLine();
                    if (opcao != null) opcao = opcao.trim();
                    boolean encerrar = opcao == null || opcao.equals("0");
                    if (encerrar && token == null) {
                        aviso("ENCERRADO", "Cliente encerrado.");
                        break;
                    }
                    String op =
                            encerrar
                                    ? "logout"
                                    : switch (opcao) {
                                        // a) Enviar dados de cadastro de usuário comum para o
                                        // servidor (C).
                                        case "1" -> "register";
                                        // c) Enviar dados de login para o servidor.
                                        case "2" -> "login";
                                        // b) Ler os dados do próprio cadastro do servidor (R).
                                        case "3" -> "read_user";
                                        // e) Atualizar dados do próprio cadastro – usuário comum
                                        // (U).
                                        case "4" -> "update_user";
                                        // d) Enviar dados de logout para o servidor.
                                        case "5" -> "logout";
                                        // f) Apagar dados do próprio cadastro – usuário comum (D).
                                        case "6" -> "delete_user";
                                        // Entrega 2: administracao de usuarios e salas.
                                        case "7" -> "admin_list_users";
                                        case "8" -> "admin_read_user";
                                        case "9" -> "admin_update_user";
                                        case "10" -> "admin_delete_user";
                                        case "11" -> "create_room";
                                        case "12" -> "list_rooms";
                                        case "13" -> "read_room";
                                        case "14" -> "update_room";
                                        case "15" -> "delete_room";
                                        case "16" -> "read_room";
                                        case "17" -> "list_reservations";
                                        case "18" -> "read_reservation";
                                        case "19" -> "create_reservation";
                                        case "20" -> "update_reservation";
                                        case "21" -> "delete_reservation";
                                        default -> "";
                                    };
                    if (op.isEmpty()) {
                        aviso(
                                "ERRO",
                                "Opcao invalida. Digite um numero de 0 a 21, como 1 para cadastrar"
                                        + " ou 2 para entrar.");
                        continue;
                    }
                    if (!op.equals("register") && !op.equals("login") && token == null) {
                        aviso(
                                "AVISO",
                                "Escolha 2 para fazer login primeiro. Se ainda nao tem cadastro,"
                                        + " escolha 1.");
                        continue;
                    }
                    if (op.equals("login") && token != null) {
                        aviso(
                                "AVISO",
                                "Voce ja esta conectado. Escolha 5 para sair da conta antes de"
                                        + " entrar novamente.");
                        continue;
                    }
                    JsonObject request;
                    if ("16".equals(opcao)) {
                        request = pedido("read_room");
                        request.addProperty(
                                "date",
                                java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"))
                                        .toString());
                    } else request = FormularioTerminal.formulario(teclado, op, token, rascunhos);
                    JsonObject response;
                    try {
                        response = trocar(conexao, request);
                    } catch (IOException e) {
                        rascunhos.put(op, request.deepCopy());
                        aviso("ERRO", "Operacao sem resposta: " + e.getMessage());
                        aviso(
                                "AVISO",
                                "Dados e sessao mantidos. Escolha a mesma opcao para tentar"
                                        + " novamente.");
                        if (opcao == null) break;
                        continue;
                    }
                    String status = response.get("status").getAsString();
                    if (status.equals("400") || status.equals("500")) {
                        rascunhos.put(op, request.deepCopy());
                        aviso(
                                "AVISO",
                                "Dados mantidos. Escolha a mesma opcao para corrigir; Enter"
                                        + " reutiliza o valor digitado, - limpa o campo.");
                    } else {
                        rascunhos.remove(op);
                    }
                    if (status.equals("409")) {
                        aviso(
                                "AVISO",
                                op.contains("reservation")
                                        ? "Consulte a disponibilidade (16) e escolha outro horario."
                                                + " Reserva encerrada nao pode ser alterada nem"
                                                + " cancelada."
                                        : "Escolha outro nome ou e-mail conforme o conflito. Para"
                                              + " sessao ativa, faca logout no cliente original ou"
                                              + " aguarde a expiracao. Sala com reservas ativas"
                                              + " pode ser marcada como inactive na opcao 14.");
                    }
                    if (status.equals("404")) {
                        aviso("AVISO", "Recurso nao encontrado. Atualizando a listagem...");
                        try {
                            trocar(
                                    conexao,
                                    pedido(
                                            op.startsWith("admin_")
                                                    ? "admin_list_users"
                                                    : op.contains("reservation")
                                                            ? "list_reservations"
                                                            : "list_rooms"));
                        } catch (IOException e) {
                            aviso(
                                    "ERRO",
                                    "Nao foi possivel atualizar a listagem: " + e.getMessage());
                        }
                    }
                    if (encerrar) {
                        if (token == null) {
                            aviso("ENCERRADO", "Cliente encerrado.");
                            break;
                        }
                        aviso(
                                "AVISO",
                                "Logout nao confirmado. Escolha 5 ou 0 para tentar novamente.");
                        if (opcao == null) break;
                    }
                }
            }
        } catch (IOException | JsonParseException | IllegalStateException e) {
            aviso("ERRO", "ConexaoCliente encerrada: " + e.getMessage());
        }
    }

    private static JsonObject trocar(ConexaoCliente conexao, JsonObject request)
            throws IOException {
        JsonObject response = receber(conexao, request);
        EstadoSessao estado = sessaoApos(response, request, token, role);
        token = estado.token();
        role = estado.role();
        if (token == null) rascunhos.clear();
        String sent = request.get("op").getAsString();
        boolean sucesso = response.get("status").getAsString().startsWith("2");
        aviso(
                sucesso ? "SUCESSO" : "ERRO " + response.get("status").getAsString(),
                response.get("message").getAsString());
        if (!modoGrafico && sent.equals("register") && sucesso)
            terminal.println("Escolha 2 no menu para entrar com o e-mail e a senha cadastrados.");
        if (!modoGrafico && sucesso) exibirResumo(response, request);
        return response;
    }

    private static JsonObject pedido(String op) {
        return ProtocoloCliente.pedido(op, token);
    }
}
