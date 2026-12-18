package br.edu.utfpr.reservas.cliente.ui;

import java.util.ArrayList;

/** Catalogo declarativo das operacoes, seus campos e textos da interface. */
public final class CatalogoOperacoes {
    private CatalogoOperacoes() {}

    public record Grupo(String nome, java.util.List<Operacao> operacoes) {}

    public static java.util.List<Grupo> grupos() {
        java.util.List<Grupo> grupos = new ArrayList<>();
        adicionar(
                grupos,
                "Acesso",
                new Operacao(
                        "login",
                        "Entrar / Login",
                        "email,password",
                        "Entre com o e-mail e a senha da sua conta.\n"
                                + "ADM inicial (padrão): e-mail admin@admin.com | senha admin."),
                new Operacao(
                        "register",
                        "Cadastrar usuário (C)",
                        "user,email,password",
                        "Cadastre uma conta e depois escolha Entrar. Nome: 1 a 30 letras"
                                + " minúsculas, sem espaços ou acentos."));
        adicionar(
                grupos,
                "Minha conta",
                new Operacao(
                        "read_user",
                        "Ler meu cadastro (R)",
                        "",
                        "Veja os dados e o perfil atual da sua conta."),
                new Operacao(
                        "update_user",
                        "Atualizar meu cadastro (U)",
                        "user,password",
                        "Preencha o novo nome ou a nova senha. Campo vazio mantém o valor atual. O"
                                + " e-mail não pode ser alterado."),
                new Operacao(
                        "logout",
                        "Sair da conta / Logout",
                        "",
                        "Encerre a sessão para entrar com outra conta."),
                new Operacao(
                        "delete_user",
                        "Excluir meu cadastro (D)",
                        "password",
                        "Informe sua senha atual. A exclusão também remove as reservas da conta."));
        adicionar(
                grupos,
                "Salas",
                new Operacao(
                        "list_rooms",
                        "Ler registros das salas (R)",
                        "date,start_time,end_time,min_capacity",
                        "Veja as salas e os horários da UTFPR. Data, início e fim juntos consultam"
                                + " a disponibilidade de um período. Para ver a agenda por aula,"
                                + " escolha Consultar sala e informe a data."),
                new Operacao(
                        "read_room",
                        "Ver agenda do dia / horários vagos (R)",
                        "date,room_id",
                        "Para ver os horários livres e ocupados de todas as salas, preencha só a"
                            + " data. ID da sala é opcional. Esta consulta não pede início ou fim."
                            + " Verde = livre; vermelho = ocupado; cinza = indisponível."),
                new Operacao(
                        "create_room",
                        "Cadastrar sala (C)",
                        "name,capacity,location,resources,slots",
                        "Administrador: cadastre a sala e escolha pelo menos um horário na grade da"
                            + " UTFPR. Exemplo de nome: Sala de Estudo B12. Exemplo de horário: 2M1"
                            + " = segunda, 07:30–08:20."),
                new Operacao(
                        "update_room",
                        "Atualizar sala (U)",
                        "room_id,name,capacity,location,resources,room_status,slots",
                        "Selecione uma sala para carregar os dados. Edite sua grade da UTFPR; grade"
                            + " vazia mantém os horários atuais. Textos e recursos vazios mantêm"
                            + " valores. Uma nova lista substitui os recursos; digite 0 para"
                            + " remover todos."),
                new Operacao(
                        "delete_room",
                        "Remover sala (D)",
                        "room_id",
                        "Administrador: informe o ID da sala. Salas com reservas ativas não podem"
                                + " ser excluídas."));
        adicionar(
                grupos,
                "Reservas",
                new Operacao(
                        "check_availability",
                        "Verificar disponibilidade (R)",
                        "date",
                        "Os horários de todas as salas aparecem automaticamente: verde = livre;"
                            + " vermelho = ocupado; cinza = indisponível. A consulta abre no dia de"
                            + " hoje. Para ver outro dia, altere a data e clique em Atualizar"
                            + " disponibilidade."),
                new Operacao(
                        "list_reservations",
                        "Listar minhas reservas (R)",
                        "scope,date,room_id",
                        "Veja os IDs, salas, dias e horários das suas reservas. Data e sala são"
                            + " filtros opcionais. Administradores podem escolher Todas. Selecione"
                            + " uma linha para consultar, atualizar ou cancelar."),
                new Operacao(
                        "read_reservation",
                        "Consultar reserva por ID (R)",
                        "reservation_id",
                        "Consulte os detalhes da sua reserva pelo ID. O administrador também pode"
                                + " ler reservas de outros usuários."),
                new Operacao(
                        "create_reservation",
                        "Reservar sala (C)",
                        "room_id,date,start_time,end_time,topic,participants",
                        "Escolha sala, dia e aulas da UTFPR, informe o assunto e a quantidade de"
                                + " participantes. O início deve estar no futuro; os participantes"
                                + " devem caber na sala. Guarde o ID devolvido."),
                new Operacao(
                        "update_reservation",
                        "Atualizar minha reserva (U)",
                        "reservation_id,room_id,date,start_time,end_time,topic,participants",
                        "Somente o dono altera uma reserva ativa. Informe uma nova sala, data,"
                            + " horário, assunto ou quantidade de participantes; vazio mantém o"
                            + " valor atual. A troca libera o período anterior. Encurtar até um fim"
                            + " ainda no futuro libera parte do horário."),
                new Operacao(
                        "delete_reservation",
                        "Cancelar / liberar sala (D)",
                        "reservation_id",
                        "Cancele sua reserva ativa para liberar a sala imediatamente. O"
                            + " administrador também pode cancelar reservas de terceiros. Reservas"
                            + " encerradas não podem ser canceladas."));
        adicionar(
                grupos,
                "Usuários",
                new Operacao(
                        "admin_list_users",
                        "Listar TODOS os usuários (R)",
                        "",
                        "Administração de usuários: lista todos os cadastros. Selecione uma linha"
                                + " antes de escolher Consultar, Atualizar ou Excluir."),
                new Operacao(
                        "admin_read_user",
                        "Consultar usuário",
                        "target_user",
                        "Identifique o usuário pelo nome atual."),
                new Operacao(
                        "admin_update_user",
                        "Atualizar usuário (U)",
                        "target_user,user,password,role",
                        "Administrador: identifique outro usuário pelo nome atual e informe ao"
                            + " menos uma alteração. Campo vazio mantém o valor atual. O e-mail não"
                            + " pode ser alterado."),
                new Operacao(
                        "admin_delete_user",
                        "Excluir usuário (D)",
                        "target_user",
                        "Administrador: exclua um usuário comum pelo nome atual. A exclusão também"
                                + " remove as reservas do usuário."));

        return java.util.List.copyOf(grupos);
    }

    private static void adicionar(
            java.util.List<Grupo> grupos, String nome, Operacao... operacoes) {
        grupos.add(new Grupo(nome, java.util.List.of(operacoes)));
    }
}
