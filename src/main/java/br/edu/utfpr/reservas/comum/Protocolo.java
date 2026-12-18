package br.edu.utfpr.reservas.comum;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/** Constantes compartilhadas do contrato TCP e calendario de Sao Paulo. */
public final class Protocolo {
    private Protocolo() {}

    public static final String VERSAO_PROTOCOLO = "2.11.0";
    public static final Set<String> OPERACOES =
            Set.of(
                    "register",
                    "read_user",
                    "login",
                    "logout",
                    "update_user",
                    "delete_user",
                    "admin_list_users",
                    "admin_read_user",
                    "admin_update_user",
                    "admin_delete_user",
                    "create_room",
                    "list_rooms",
                    "read_room",
                    "update_room",
                    "delete_room",
                    "check_availability",
                    "create_reservation",
                    "list_reservations",
                    "read_reservation",
                    "update_reservation",
                    "delete_reservation");

    public static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    public static final long TOKEN_TTL_MS = 30 * 60 * 1000L;
    public static final String QUERY_OK = "Consulta realizada com sucesso";
    public static final Clock clock = Clock.system(ZONA);

    public static String timestamp() {
        return LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss"));
    }
}
