package br.edu.utfpr.reservas.servidor.protocolo;

import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.invalid;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Valida tipos, formatos e campos obrigatorios antes da autenticacao e das regras de negocio. */
public final class ValidadorRequisicoes {
    private ValidadorRequisicoes() {}

    public static final String USER = "[a-z]{1,30}";
    public static final String PASSWORD = "[A-Za-z0-9]{1,20}";
    public static final String EMAIL =
            "(?=.{1,100}$)[a-z0-9._-]+@[a-z0-9-]+(\\.[a-z0-9-]+)*\\.[a-z]{2,}";
    public static final String ROOM_NAME = "[A-Za-z0-9 -]{1,30}";
    public static final String CAPACITY = "[1-9][0-9]{0,3}";
    public static final String LOCATION = "[A-Za-z0-9 ,.-]{1,60}";
    public static final String ROOM_ID = "[0-9]{1,10}";
    public static final String TIME = "([01][0-9]|2[0-3]):[0-5][0-9]";

    public static void validarCampos(JsonObject q, String op) {
        if (!Set.of("register", "login").contains(op)) {
            JsonElement token = q.get("token");
            if (!string(token) || !token.getAsString().matches("[a-f0-9]{64}")) {
                if (Set.of("logout", "read_user", "admin_list_users", "delete_user").contains(op))
                    fail("400", "Token em formato invalido");
                invalid(op);
            }
        }
        String fields =
                switch (op) {
                    case "register" -> "user,email,password";
                    case "login" -> "email,password";
                    case "update_user" -> "user,password";
                    case "delete_user" -> "password";
                    case "admin_read_user", "admin_delete_user" -> "target_user";
                    case "admin_update_user" -> "target_user,user,password,role";
                    case "create_room" -> "name,capacity,location";
                    case "delete_room" -> "room_id";
                    case "update_room" -> "room_id,name,capacity,location,room_status";
                    case "check_availability" -> "room_id,date,start_time,end_time";
                    case "create_reservation" ->
                            "room_id,date,start_time,end_time,topic,participants";
                    case "read_reservation", "delete_reservation" -> "reservation_id";
                    case "update_reservation" ->
                            "reservation_id,start_time,end_time,topic,participants";
                    default -> "";
                };
        boolean update = op.equals("update_user") || op.equals("admin_update_user");
        if (update && q.has("email")) invalid(op);
        if (!fields.isEmpty())
            for (String key : fields.split(",")) {
                String regex =
                        switch (key) {
                            case "user", "target_user" -> USER;
                            case "email" -> EMAIL;
                            case "password" -> PASSWORD;
                            case "role" -> "user|admin";
                            case "room_id", "reservation_id" -> ROOM_ID;
                            case "name" -> ROOM_NAME;
                            case "capacity" -> CAPACITY;
                            case "location" -> LOCATION;
                            case "room_status" -> "active|inactive";
                            case "date" -> "[0-9]{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])";
                            case "start_time", "end_time" -> TIME;
                            case "topic" -> LOCATION;
                            case "participants" -> CAPACITY;
                            default -> throw new IllegalStateException(key);
                        };
                boolean vazio =
                        (update && !key.equals("target_user"))
                                || (op.equals("update_room") && !key.equals("room_id"))
                                || (op.equals("update_reservation")
                                        && !key.equals("reservation_id"));
                campo(q, key, regex, vazio, op);
            }
        if (update
                && q.get("user").getAsString().isEmpty()
                && q.get("password").getAsString().isEmpty()
                && (!op.equals("admin_update_user") || q.get("role").getAsString().isEmpty()))
            fail("400", "Nenhum dado para atualizar");
        if (op.equals("create_room") || op.equals("update_room")) {
            if (op.equals("create_room") || q.has("resources")) {
                if (!(q.get("resources") instanceof JsonArray recursos)) invalid(op);
                else
                    for (JsonElement recurso : recursos)
                        if (!string(recurso)
                                || !recurso.getAsString().matches("[A-Za-z0-9 -]{1,30}")
                                || (recurso.getAsString().equals("0")
                                        && !(op.equals("update_room") && recursos.size() == 1)))
                            invalid(op);
            }
            if (op.equals("create_room") || q.has("slots")) validarSlots(q, op);
            if (op.equals("update_room")
                    && q.get("name").getAsString().isEmpty()
                    && q.get("capacity").getAsString().isEmpty()
                    && q.get("location").getAsString().isEmpty()
                    && q.get("room_status").getAsString().isEmpty()
                    && (!q.has("resources") || ((JsonArray) q.get("resources")).size() == 0)
                    && (!q.has("slots") || ((JsonArray) q.get("slots")).size() == 0))
                fail("400", "Nenhum dado para atualizar");
        }
        if (op.equals("read_room")) {
            if (q.has("room_id")) campo(q, "room_id", ROOM_ID, false, op);
            if (q.has("date")) validarData(q, op);
        }
        if (op.equals("list_rooms")) validarFiltrosSalas(q, op);
        if (op.equals("list_reservations")) {
            if (q.has("scope")) campo(q, "scope", "mine|all", false, op);
            if (q.has("room_id")) campo(q, "room_id", ROOM_ID, false, op);
            if (q.has("date")) validarData(q, op);
        }
        if (op.equals("check_availability") || op.equals("create_reservation"))
            validarPeriodo(q, op);
        if (op.equals("create_reservation"))
            validarInicioFuturo(q.get("date").getAsString(), q.get("start_time").getAsString(), op);
        if (op.equals("update_reservation")) {
            if (q.has("room_id")) campo(q, "room_id", ROOM_ID, true, op);
            if (q.has("date")) {
                campo(q, "date", "[0-9]{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])", true, op);
                if (preenchido(q, "date")) validarData(q, op);
            }
            String inicio = q.get("start_time").getAsString(),
                    fim = q.get("end_time").getAsString();
            if (!inicio.isEmpty() && !HorariosUtfpr.INICIOS.contains(inicio)) invalid(op);
            if (!fim.isEmpty() && !HorariosUtfpr.FINS.contains(fim)) invalid(op);
            // O periodo resultante e validado em atualizarReserva, apos token, recurso, dono e
            // encerramento.
            if (inicio.isEmpty()
                    && fim.isEmpty()
                    && q.get("topic").getAsString().isEmpty()
                    && q.get("participants").getAsString().isEmpty()
                    && !preenchido(q, "room_id")
                    && !preenchido(q, "date")) fail("400", "Nenhum dado para atualizar");
        }
    }

    public static void validarInicioFuturo(String data, String inicio, String op) {
        if (!LocalDateTime.parse(data + "T" + inicio).isAfter(LocalDateTime.now(clock)))
            invalid(op);
    }

    public static void validarSlots(JsonObject q, String op) {
        if (!(q.get("slots") instanceof JsonArray slots)) {
            invalid(op);
            return;
        }
        if (slots.size() == 0 && op.equals("create_room")) invalid(op);
        Set<String> vistos = new HashSet<>();
        for (JsonElement slot : slots)
            if (!string(slot)
                    || !HorariosUtfpr.codigoValido(slot.getAsString())
                    || !vistos.add(slot.getAsString())) invalid(op);
    }

    public static void validarData(JsonObject q, String op) {
        String data = campo(q, "date", "[0-9]{4}-[0-9]{2}-[0-9]{2}", false, op);
        try {
            LocalDate.parse(data, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            invalid(op);
        }
    }

    public static void validarFiltrosSalas(JsonObject q, String op) {
        if (q.has("min_capacity")) campo(q, "min_capacity", CAPACITY, false, op);
        boolean algumHorario = q.has("date") || q.has("start_time") || q.has("end_time");
        if (!algumHorario) return;
        validarPeriodo(q, op);
    }

    public static void validarPeriodo(JsonObject q, String op) {
        validarData(q, op);
        String inicio = campo(q, "start_time", TIME, false, op),
                fim = campo(q, "end_time", TIME, false, op);
        if (!HorariosUtfpr.INICIOS.contains(inicio) || !HorariosUtfpr.FINS.contains(fim))
            invalid(op);
        if (inicio.compareTo(fim) >= 0) invalid(op);
    }

    public static boolean string(JsonElement v) {
        return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString();
    }

    public static String campo(JsonObject q, String key, String regex, boolean empty, String op) {
        JsonElement value = q.get(key);
        if (!string(value)) invalid(op);
        String text = value.getAsString();
        if (!(empty && text.isEmpty()) && !text.matches(regex)) invalid(op);
        return text;
    }

    public static String manter(JsonObject q, String key, Map<String, String> atual) {
        return preenchido(q, key) ? q.get(key).getAsString() : atual.get(key);
    }

    public static boolean preenchido(JsonObject q, String key) {
        return q.has(key) && !q.get(key).getAsString().isEmpty();
    }
}
