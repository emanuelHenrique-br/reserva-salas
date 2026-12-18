package br.edu.utfpr.reservas.cliente.terminal;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.terminal;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.titulo;

/** Menu textual montado conforme o estado da sessao. */
public final class MenuTerminal {
    private MenuTerminal() {}

    public static void mostrarMenu(String token, String role) {
        titulo("MENU PRINCIPAL");
        terminal.println(
                "Situacao: " + (token == null ? "sem login" : "conta autenticada (" + role + ")"));
        terminal.println();
        String requerLogin = token == null ? " [requer login na opcao 2]" : "";
        terminal.println("  1 - Cadastrar uma conta (nome, e-mail e senha)");
        terminal.println(
                "  2 - Entrar / Login (e-mail e senha)"
                        + (token != null ? " [saia da conta na opcao 5 primeiro]" : ""));
        terminal.println("  3 - Consultar meu cadastro (sem preencher campos)" + requerLogin);
        terminal.println("  4 - Atualizar meu nome ou senha" + requerLogin);
        terminal.println("  5 - Sair da conta / Logout (sem preencher campos)" + requerLogin);
        terminal.println("  6 - Excluir meu cadastro (confirmar com a senha atual)" + requerLogin);
        terminal.println();
        terminal.println("ENTREGA 2 - USUARIOS (operacoes de administrador)");
        terminal.println("  7 - Listar TODOS os usuarios" + requerLogin);
        terminal.println("  8 - Consultar o cadastro de um usuario" + requerLogin);
        terminal.println("  9 - Atualizar nome, senha ou perfil de um usuario" + requerLogin);
        terminal.println(" 10 - Excluir o cadastro de um usuario" + requerLogin);
        terminal.println();
        terminal.println("ENTREGA 2 - SALAS");
        terminal.println(" 11 - Cadastrar uma sala [ADM]" + requerLogin);
        terminal.println(
                " 12 - Listar salas (filtros opcionais de data, horario e capacidade)"
                        + requerLogin);
        terminal.println(" 13 - Ver agenda do dia / horarios vagos (ID opcional)" + requerLogin);
        terminal.println(" 14 - Atualizar uma sala [ADM]" + requerLogin);
        terminal.println(" 15 - Remover uma sala [ADM]" + requerLogin);
        terminal.println();
        terminal.println("ENTREGA 3 - RESERVAS");
        terminal.println(" 16 - Verificar disponibilidade (R): agenda de hoje" + requerLogin);
        terminal.println(" 17 - Listar minhas reservas (ou todas, para ADM)" + requerLogin);
        terminal.println(" 18 - Consultar uma reserva pelo ID" + requerLogin);
        terminal.println(" 19 - Reservar uma sala" + requerLogin);
        terminal.println(
                " 20 - Atualizar sala, dia, horario, assunto ou participantes da minha reserva"
                        + requerLogin);
        terminal.println(" 21 - Cancelar reserva ativa / liberar sala" + requerLogin);
        terminal.println("  0 - Encerrar o cliente");
        terminal.println();
        terminal.println(
                token == null
                        ? "Comece por 1 para cadastrar ou 2 se ja tem uma conta."
                        : "Escolha uma operacao no menu. A opcao 0 tambem encerra sua sessao.");
        terminal.println(
                "O servidor verifica as permissoes a cada pedido. Use a opcao 3 para atualizar o"
                        + " perfil exibido.");
        terminal.println("Digite somente o numero da opcao, de 0 a 21.");
    }
}
