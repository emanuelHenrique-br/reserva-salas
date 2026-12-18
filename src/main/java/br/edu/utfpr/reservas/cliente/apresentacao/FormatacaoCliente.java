package br.edu.utfpr.reservas.cliente.apresentacao;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.StringJoiner;

/** Rotulos, dicas, formatacao de resultados e apresentacao dos horarios vagos. */
public final class FormatacaoCliente {
    private FormatacaoCliente() {}

    public static int numeroOpcao(String op) {
        return switch (op) {
            case "register" -> 1;
            case "login" -> 2;
            case "read_user" -> 3;
            case "update_user" -> 4;
            case "logout" -> 5;
            case "delete_user" -> 6;
            case "admin_list_users" -> 7;
            case "admin_read_user" -> 8;
            case "admin_update_user" -> 9;
            case "admin_delete_user" -> 10;
            case "create_room" -> 11;
            case "list_rooms" -> 12;
            case "read_room" -> 13;
            case "update_room" -> 14;
            case "delete_room" -> 15;
            case "check_availability" -> 16;
            case "list_reservations" -> 17;
            case "read_reservation" -> 18;
            case "create_reservation" -> 19;
            case "update_reservation" -> 20;
            case "delete_reservation" -> 21;
            default -> throw new IllegalArgumentException("Operação sem opção de menu: " + op);
        };
    }

    public static String texto(JsonObject objeto, String chave) {
        JsonElement valor = objeto.get(chave);
        if (valor instanceof JsonArray array) {
            StringJoiner itens = new StringJoiner(", ");
            for (JsonElement item : array) itens.add(item.getAsString());
            return itens.toString();
        }
        return valor == null ? "" : valor.getAsString();
    }

    public static boolean ocultarHorarioLivreIniciado(JsonObject resposta, JsonObject horario) {
        var agora = java.time.ZonedDateTime.now(java.time.ZoneId.of("America/Sao_Paulo"));
        return texto(resposta, "date").equals(agora.toLocalDate().toString())
                && texto(horario, "slot_status").equals("livre")
                && texto(horario, "start_time")
                                .compareTo(
                                        agora.toLocalTime()
                                                .format(
                                                        java.time.format.DateTimeFormatter
                                                                .ofPattern("HH:mm")))
                        <= 0;
    }

    public static String textoExibido(JsonObject objeto, String chave) {
        String valor = texto(objeto, chave);
        if (chave.equals("role"))
            return valor.equals("admin")
                    ? "Administrador"
                    : valor.equals("user") ? "Usuário" : valor;
        if (chave.equals("room_status"))
            return valor.equals("active")
                    ? "Livre para reservas"
                    : valor.equals("inactive") ? "Indisponível" : valor;
        if (chave.equals("available"))
            return valor.equals("true")
                    ? "livre"
                    : valor.equals("false")
                            ? "indisponivel"
                            : texto(objeto, "room_status").equals("active")
                                    ? "Livre para reservas"
                                    : "Indisponível";
        return valor;
    }

    public static String rotulo(String chave) {
        return switch (chave) {
            case "user" -> "Nome de usuário";
            case "email" -> "E-mail";
            case "password" -> "Senha";
            case "target_user" -> "Nome atual do usuário";
            case "role" -> "Perfil";
            case "room_id" -> "ID da sala";
            case "name" -> "Nome da sala";
            case "capacity" -> "Capacidade";
            case "location" -> "Localização";
            case "resources" -> "Recursos";
            case "room_status" -> "Situação da sala";
            case "slots" -> "Horários UTFPR";
            case "slot" -> "Dia e aula";
            case "slot_status" -> "Disponibilidade";
            case "date" -> "Data (AAAA-MM-DD)";
            case "start_time" -> "Início (HH:mm)";
            case "end_time" -> "Fim (HH:mm)";
            case "min_capacity" -> "Capacidade mínima";
            case "available" -> "Disponibilidade";
            case "reservation_id" -> "ID da reserva";
            case "topic" -> "Assunto";
            case "participants" -> "Participantes";
            case "scope" -> "Quais reservas";
            case "created_at" -> "Data de criação";
            default -> chave;
        };
    }

    public static String dica(String chave) {
        return switch (chave) {
            case "user", "target_user" ->
                    "De 1 a 30 letras minúsculas de a a z, sem espaços ou acentos.";
            case "password" ->
                    "De 1 a 20 letras (a-z, A-Z) ou números. Em uma atualização, vazio mantém a"
                            + " senha.";
            case "email" -> "E-mail com letras minúsculas, como nome@exemplo.com.";
            case "name" ->
                    "Exemplo: Sala de Estudo B12. Nome único, de 1 a 30 caracteres: letras sem"
                            + " acentos, números, espaços ou hífen.";
            case "location" ->
                    "De 1 a 60 letras sem acentos, números, espaços, vírgula, ponto ou hífen.";
            case "capacity", "min_capacity", "participants" ->
                    "Número inteiro de 1 a 9999. Os participantes não podem exceder a capacidade da"
                            + " sala.";
            case "topic" ->
                    "De 1 a 60 letras sem acentos, números, espaços, vírgula, ponto ou hífen.";
            case "reservation_id" ->
                    "ID devolvido ao reservar. Consulte seus IDs em Listar minhas reservas (17).";
            case "room_id" ->
                    "ID numérico gerado pelo servidor ao cadastrar a sala. Use de 1 a 10 dígitos,"
                        + " como 1 ou 12. Copie o número da coluna ID da sala na opção 12; o nome"
                        + " da sala não é o ID.";
            case "scope" -> "Minhas reservas é o padrão. Todas exige permissão de administrador.";
            case "resources" -> "Separe os recursos por vírgulas. Exemplo: projetor, quadro, tv.";
            case "room_status" ->
                    "Livre para uso habilita a sala; Indisponível bloqueia seu uso. A"
                            + " disponibilidade do período também considera os dias, horários e"
                            + " reservas existentes.";
            case "slots" ->
                    "Escolha na grade: 2 = segunda até 7 = sábado; M = manhã, T = tarde, N = noite."
                            + " Exemplo: 2M1 = segunda, 07:30–08:20.";
            case "start_time", "end_time" ->
                    "Escolha o início e o fim de aulas da tabela da UTFPR. Exemplo: T1 13:00 até T2"
                            + " 14:40. Preencha também a data.";
            case "date" -> "Ano-mês-dia. Exemplo: 2026-11-05.";
            default -> rotulo(chave);
        };
    }

    public static String dicaPreenchimento(String chave, String op) {
        boolean atualizar = op.equals("update_room") || op.equals("update_reservation");
        String manter = atualizar ? "\nVazio mantém o valor atual." : "";
        return switch (chave) {
            case "name" ->
                    "Ex.: Sala de Estudo B12. Nome único, sem acentos (1 a 30 caracteres)."
                            + manter;
            case "capacity" ->
                    "Ex.: 30 (quantidade de pessoas). Inteiro de 1 a 9999, sem zeros à esquerda."
                            + manter;
            case "location" -> "Ex.: Bloco B - 1 andar. Sem acentos (1 a 60 caracteres)." + manter;
            case "resources" ->
                    "Ex.: projetor, quadro, tv. Separe os materiais por vírgula.\n"
                            + (atualizar
                                    ? "Vazio mantém os recursos; uma nova lista substitui. Digite 0"
                                            + " para remover todos."
                                    : "Vazio cadastra a sala sem recursos.");
            case "slots" ->
                    "Marque os dias e as aulas na grade. Ex.: 2M1, 2M2 e 3T1.\n"
                            + (atualizar
                                    ? "Grade vazia mantém os horários atuais."
                                    : "Selecione pelo menos um horário.");
            case "room_status" ->
                    "Livre para uso habilita a sala; Indisponível bloqueia. Manter atual conserva a"
                            + " situação.";
            case "room_id" ->
                    "ID numérico da sala: 1 a 10 dígitos.\nEx.: 1 ou 12. Copie o ID na opção 12.\n"
                            + (op.equals("update_reservation")
                                    ? "Nova sala opcional: vazio mantém a atual."
                                    : op.equals("read_room")
                                            ? "Vazio consulta todas as salas."
                                            : op.equals("list_reservations")
                                                    ? "Filtro opcional: vazio não filtra a sala."
                                                    : "Informe o número, não o nome da sala.");
            case "reservation_id" ->
                    "Selecione uma linha em Listar minhas reservas (17) ou digite o ID da reserva.";
            case "topic" ->
                    "Ex.: Reuniao de projeto. Assunto sem acentos (1 a 60 caracteres)." + manter;
            case "participants" ->
                    "Ex.: 6. Número de pessoas, de 1 a 9999, até a capacidade da sala." + manter;
            case "scope" ->
                    "Minhas reservas mostra apenas sua conta. Todas é exclusivo para"
                            + " administrador.";
            case "date" ->
                    "Ex.: 2026-11-10 = 10/11/2026.\n"
                            + (op.equals("check_availability")
                                    ? "Hoje já vem preenchido. Troque a data apenas para consultar"
                                            + " outro dia."
                                    : op.equals("read_room")
                                            ? "Preencha para ver a agenda por aula; vazio mostra a"
                                                    + " ficha da sala."
                                            : op.equals("update_reservation")
                                                    ? "Nova data opcional: vazio mantém o dia"
                                                            + " atual."
                                                    : op.equals("list_reservations")
                                                            ? "Filtro opcional: vazio consulta"
                                                                    + " todos os dias."
                                                            : op.equals("create_reservation")
                                                                    ? "Informe um dia e horário de"
                                                                            + " início no futuro."
                                                                    : "Preencha também o início e o"
                                                                            + " fim do período.");
            case "start_time" -> "Ex.: T1 — 13:00. Escolha o início de uma aula da UTFPR." + manter;
            case "end_time" ->
                    "Ex.: T2 — 14:40. Escolha o fim de uma aula, depois do início." + manter;
            case "min_capacity" ->
                    "Ex.: 20 = salas para pelo menos 20 pessoas. Vazio lista qualquer capacidade.";
            default -> dica(chave);
        };
    }
}
