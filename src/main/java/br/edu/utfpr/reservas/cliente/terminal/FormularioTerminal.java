package br.edu.utfpr.reservas.cliente.terminal;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.aviso;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.terminal;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.titulo;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.filtroOpcional;
import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON;

import br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente;
import br.edu.utfpr.reservas.comum.HorariosUtfpr;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/** Entrada e validacao local dos campos do modo terminal, com rascunhos explicitos. */
public final class FormularioTerminal {
    private FormularioTerminal() {}

    public static JsonObject formulario(
            BufferedReader teclado, String op, String token, Map<String, JsonObject> rascunhos)
            throws IOException {
        JsonObject q = ProtocoloCliente.pedido(op, token);
        String fields =
                switch (op) {
                    case "register" -> "user,email,password";
                    case "login" -> "email,password";
                    case "update_user" -> "user,password";
                    case "delete_user" -> "password";
                    case "admin_read_user", "admin_delete_user" -> "target_user";
                    case "admin_update_user" -> "target_user,user,password,role";
                    case "create_room" -> "name,capacity,location,resources,slots";
                    case "list_rooms" -> "date,start_time,end_time,min_capacity";
                    case "read_room" -> "room_id,date";
                    case "delete_room" -> "room_id";
                    case "update_room" ->
                            "room_id,name,capacity,location,resources,room_status,slots";
                    case "check_availability" -> "room_id,date,start_time,end_time";
                    case "list_reservations" -> "scope,date,room_id";
                    case "read_reservation", "delete_reservation" -> "reservation_id";
                    case "create_reservation" ->
                            "room_id,date,start_time,end_time,topic,participants";
                    case "update_reservation" ->
                            "reservation_id,room_id,date,start_time,end_time,topic,participants";
                    default -> "";
                };
        if (fields.isEmpty()) return q;
        titulo(
                switch (op) {
                    case "register" -> "CADASTRAR UMA CONTA";
                    case "login" -> "ENTRAR NA CONTA";
                    case "update_user" -> "ATUALIZAR MEU CADASTRO";
                    case "delete_user" -> "EXCLUIR MEU CADASTRO";
                    case "admin_read_user" -> "CONSULTAR USUARIO (ADM)";
                    case "admin_update_user" -> "ATUALIZAR USUARIO (ADM)";
                    case "admin_delete_user" -> "EXCLUIR USUARIO (ADM)";
                    case "create_room" -> "CADASTRAR SALA (ADM)";
                    case "list_rooms" -> "LISTAR SALAS";
                    case "read_room" -> "CONSULTAR SALA";
                    case "update_room" -> "ATUALIZAR SALA (ADM)";
                    case "delete_room" -> "REMOVER SALA (ADM)";
                    case "check_availability" -> "CONSULTAR DISPONIBILIDADE";
                    case "list_reservations" -> "LISTAR RESERVAS";
                    case "read_reservation" -> "CONSULTAR RESERVA";
                    case "create_reservation" -> "RESERVAR SALA";
                    case "update_reservation" -> "ATUALIZAR MINHA RESERVA";
                    case "delete_reservation" -> "CANCELAR RESERVA / LIBERAR SALA";
                    default -> op;
                });
        terminal.println(
                "Digite um campo por vez e pressione Enter. As regras aparecem antes de cada"
                        + " campo.");
        boolean atualizarUsuario = op.equals("update_user") || op.equals("admin_update_user");
        if (atualizarUsuario)
            aviso(
                    "AVISO",
                    "Preencha ao menos um campo de atualizacao. Um campo vazio mantem seu valor"
                            + " atual. O e-mail nao pode ser alterado.");
        else if (op.equals("login"))
            terminal.println("Use o e-mail e a senha informados no cadastro.");
        else if (op.equals("delete_user"))
            aviso("ATENCAO", "Informe sua senha atual para excluir a conta.");
        if (op.equals("admin_update_user"))
            terminal.println(
                    "Tambem e possivel alterar somente o perfil: user ou admin. Identifique o alvo"
                            + " pelo nome atual.");
        if (op.equals("update_room"))
            terminal.println(
                    "Informe o ID da sala. Textos e recursos vazios mantem o valor atual; digite 0"
                            + " nos recursos para remover todos.");
        if (op.equals("list_rooms"))
            terminal.println(
                    "Enter em todos os campos lista todas as salas. Para consultar disponibilidade,"
                            + " informe data, inicio e fim juntos.");
        if (op.equals("create_room"))
            terminal.println(
                    "Informe pelo menos um horario da UTFPR, como 2M1 (segunda, 07:30-08:20).");
        if (op.equals("read_room"))
            terminal.println(
                    "ID vazio consulta todas as salas. Informe a data para ver os horarios livres e"
                            + " ocupados de cada sala.");
        if (op.equals("update_reservation"))
            terminal.println(
                    "Somente o dono altera. Sala e data sao opcionais; vazio mantem o valor atual."
                            + " A troca libera o periodo anterior na mesma operacao.");
        if (op.equals("check_availability"))
            terminal.println(
                    "Informe sala, data, inicio e fim para verificar um periodo. Para a agenda do"
                            + " dia sem ID ou horarios, use a opcao 13.");
        JsonObject draft = rascunhos.get(op);
        if (draft != null)
            aviso(
                    "CORRECAO",
                    "Enter reutiliza o valor anterior mostrado entre colchetes; - limpa o campo.");
        else if (atualizarUsuario)
            terminal.println("Pressione Enter sem preencher para manter um campo como esta.");
        for (String key : fields.split(",")) {
            if (key.equals("slots")) {
                terminal.println(
                        "Horarios UTFPR: dia 2=seg ate 7=sab + M1..M6, T1..T6 ou N1..N5. Ex.:"
                                + " 2M1,2M2,3T1.");
                String entradaSlots =
                        perguntar(
                                teclado,
                                "Horarios separados por virgula (vazio mantem na edicao): ");
                JsonArray slots = new JsonArray();
                if (entradaSlots.isBlank() && draft != null && draft.has("slots"))
                    slots = (JsonArray) draft.get("slots").deepCopy();
                else if (!entradaSlots.isBlank()
                        && !entradaSlots.equals("[]")
                        && !entradaSlots.equals("-"))
                    for (String codigo : entradaSlots.split(",")) slots.add(codigo.trim());
                q.add("slots", slots);
                continue;
            }
            if (key.equals("resources")) {
                q.add(key, perguntarRecursos(teclado, draft));
                continue;
            }
            String label =
                    switch (key) {
                        case "user" -> "Nome de usuario";
                        case "email" -> "E-mail";
                        case "password" ->
                                atualizarUsuario
                                        ? "Nova senha"
                                        : op.equals("delete_user") ? "Senha atual" : "Senha";
                        case "target_user" -> "Nome atual do usuario alvo";
                        case "role" -> "Novo perfil (user ou admin; Enter mantem)";
                        case "room_id" -> "ID da sala";
                        case "name" -> "Nome da sala";
                        case "capacity" -> "Capacidade da sala";
                        case "location" -> "Localizacao da sala";
                        case "room_status" ->
                                "Estado da sala (livre ou indisponivel; Enter mantem)";
                        case "date" -> "Data do filtro (AAAA-MM-DD; opcional)";
                        case "start_time" -> "Horario inicial (HH:mm; opcional com a data)";
                        case "end_time" -> "Horario final (HH:mm; opcional com a data)";
                        case "min_capacity" -> "Capacidade minima (opcional)";
                        case "reservation_id" -> "ID da reserva";
                        case "topic" -> "Assunto (sem acentos, ate 60 caracteres)";
                        case "participants" -> "Numero de participantes";
                        case "scope" -> "mine = minhas; all = todas (ADM); Enter = minhas";
                        default -> key;
                    };
            mostrarRegrasDoCampo(key, label);
            String entrada =
                    switch (key) {
                        case "user" ->
                                atualizarUsuario
                                        ? "Digite o novo nome de usuario"
                                        : "Digite seu nome de usuario";
                        case "email" ->
                                op.equals("login")
                                        ? "Digite seu e-mail cadastrado"
                                        : "Digite seu e-mail";
                        case "password" ->
                                switch (op) {
                                    case "update_user", "admin_update_user" ->
                                            "Digite a nova senha";
                                    case "delete_user" -> "Digite sua senha atual";
                                    case "login" -> "Digite sua senha cadastrada";
                                    default -> "Digite uma senha para sua conta";
                                };
                        default -> "Digite " + label;
                    };
            if (draft != null && draft.has(key)) {
                String anterior = draft.get(key).getAsString();
                entrada +=
                        " ["
                                + (anterior.isEmpty()
                                        ? "vazio"
                                        : key.equals("password") ? "preenchida" : anterior)
                                + "]";
            }
            String value = perguntar(teclado, entrada + ": ");
            if (value.isEmpty() && draft != null && draft.has(key))
                value = draft.get(key).getAsString();
            else if (value.equals("-")) value = "";
            if (key.equals("room_status"))
                value =
                        switch (value.toLowerCase(Locale.ROOT)) {
                            case "livre" -> "active";
                            case "indisponivel" -> "inactive";
                            default -> value;
                        };
            if (!filtroOpcional(op, key) || !value.isEmpty()) q.addProperty(key, value);
        }
        return q;
    }

    public static String perguntar(BufferedReader teclado, String texto) throws IOException {
        terminal.print(texto);
        terminal.flush();
        String valor = teclado.readLine();
        if (valor == null) throw new EOFException("Entrada encerrada.");
        return valor;
    }

    public static int perguntarPorta(BufferedReader teclado) throws IOException {
        terminal.println("Porta: use o mesmo numero informado no servidor (de 1 a 65535).");
        terminal.println("Exemplo: se o servidor usa 5000, digite 5000 aqui.");
        while (true) {
            String valor = perguntar(teclado, "Digite a porta do servidor (ex.: 5000): ").trim();
            try {
                int porta = Integer.parseInt(valor);
                if (porta >= 1 && porta <= 65535) return porta;
            } catch (NumberFormatException e) {
            }
            aviso("ERRO", "Digite uma porta numerica de 1 a 65535, por exemplo 5000.");
        }
    }

    public static JsonArray perguntarRecursos(BufferedReader teclado, JsonObject draft)
            throws IOException {
        terminal.println(
                "\nRecursos: lista completa separada por virgulas (ex.: projetor, tv, quadro).");
        terminal.println(
                "Enter envia []: sem recursos no cadastro; mantem os atuais na atualizacao. Para"
                        + " remover todos na atualizacao, digite 0.");
        String anterior =
                draft != null && draft.has("resources")
                        ? JSON.toJson(draft.get("resources"))
                        : null;
        if (anterior != null)
            terminal.println(
                    "Enter reutiliza " + anterior + "; - envia []; 0 remove todos na atualizacao.");
        String entrada = perguntar(teclado, "Digite os recursos: ");
        if (entrada.isEmpty() && anterior != null)
            return (JsonArray) draft.get("resources").deepCopy();
        JsonArray recursos = new JsonArray();
        if (!entrada.isBlank() && !entrada.equals("-") && !entrada.equals("[]"))
            for (String recurso : entrada.split(",", -1)) recursos.add(recurso.trim());
        return recursos;
    }

    public static void mostrarRegrasDoCampo(String campo, String nome) {
        String[] regras =
                switch (campo) {
                    case "user", "target_user" ->
                            new String[] {
                                "De 1 a 30 caracteres.",
                                "Permitido: somente letras minusculas de a a z.",
                                "Sem numeros, maiusculas, espacos, acentos, cedilha, simbolos ou"
                                        + " emojis.",
                                "Exemplos: joao; maria; joaosilva."
                            };
                    case "email" ->
                            new String[] {
                                "Antes do @: letras minusculas (a-z), numeros (0-9), ponto (.),"
                                        + " sublinhado (_) e hifen (-).",
                                "Use um unico @ para separar o nome do dominio.",
                                "Dominio: letras minusculas (a-z), numeros (0-9) e hifen (-), com"
                                        + " varios niveis separados por ponto.",
                                "Ultima parte depois do ponto: pelo menos duas letras minusculas"
                                        + " (ex.: .com, .br).",
                                "Sem espacos, maiusculas, acentos, cedilha, emojis ou outros"
                                        + " simbolos, como +.",
                                "Exemplos: joao_silva@alunos.utfpr.edu.br;"
                                        + " maria-souza@meu-provedor.com.br."
                            };
                    case "password" ->
                            new String[] {
                                "De 1 a 20 caracteres.",
                                "Permitido: letras minusculas (a-z), letras maiusculas (A-Z) e"
                                        + " numeros (0-9).",
                                "Pode combinar letras e numeros ou usar somente letras ou somente"
                                        + " numeros.",
                                "Sem espacos, acentos, cedilha, simbolos ou emojis.",
                                "Exemplo de formato: Senha123. Digite uma senha escolhida por voce."
                            };
                    case "name" ->
                            new String[] {
                                "De 1 a 30 caracteres: letras sem acento, numeros, espacos e"
                                        + " hifen.",
                                "Exemplo: Sala de Estudo B12."
                            };
                    case "capacity", "min_capacity" ->
                            new String[] {"Numero inteiro de 1 a 9999, sem zeros a esquerda."};
                    case "location" ->
                            new String[] {
                                "De 1 a 60 caracteres: letras sem acento, numeros, espacos,"
                                        + " virgula, ponto e hifen.",
                                "Exemplo: Bloco B - 1 andar."
                            };
                    case "room_id" ->
                            new String[] {
                                "ID numerico gerado pelo servidor ao cadastrar a sala.",
                                "Digite de 1 a 10 digitos, como 1 ou 12. Copie a coluna ID da sala"
                                        + " na opcao 12.",
                                "Informe somente o numero, nao o nome da sala."
                            };
                    case "role" ->
                            new String[] {
                                "user = usuario comum; admin = administrador. Enter mantem o"
                                        + " perfil."
                            };
                    case "room_status" ->
                            new String[] {
                                "livre = permite uso; indisponivel = bloqueia o uso. Tambem aceita"
                                        + " active/inactive.",
                                "Reservas e horarios de funcionamento tambem afetam a"
                                        + " disponibilidade. Enter mantem o estado."
                            };
                    case "date" ->
                            new String[] {
                                "Data real no formato AAAA-MM-DD, por exemplo 2026-11-10."
                            };
                    case "start_time", "end_time" ->
                            new String[] {
                                "Use inicio e fim de aulas da UTFPR; o fim deve ser depois do"
                                        + " inicio, no mesmo dia.",
                                "Inicios: "
                                        + String.join(
                                                ", ",
                                                HorariosUtfpr.AULAS.stream()
                                                        .map(HorariosUtfpr.Aula::inicio)
                                                        .toList()),
                                "Fins: "
                                        + String.join(
                                                ", ",
                                                HorariosUtfpr.AULAS.stream()
                                                        .map(HorariosUtfpr.Aula::fim)
                                                        .toList())
                            };
                    default -> new String[0];
                };
        terminal.println("\n" + nome + " - o que voce pode digitar:");
        for (String regra : regras) terminal.println("  - " + regra);
    }
}
