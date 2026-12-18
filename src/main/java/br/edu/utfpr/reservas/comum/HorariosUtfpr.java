package br.edu.utfpr.reservas.comum;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Tabela UTFPR usada tanto nas validacoes quanto nos seletores das interfaces. */
public final class HorariosUtfpr {
    public record Aula(String codigo, String inicio, String fim) {}

    public static final List<Aula> AULAS =
            List.of(
                    new Aula("M1", "07:30", "08:20"),
                    new Aula("M2", "08:20", "09:10"),
                    new Aula("M3", "09:10", "10:00"),
                    new Aula("M4", "10:20", "11:10"),
                    new Aula("M5", "11:10", "12:00"),
                    new Aula("M6", "12:00", "12:50"),
                    new Aula("T1", "13:00", "13:50"),
                    new Aula("T2", "13:50", "14:40"),
                    new Aula("T3", "14:40", "15:30"),
                    new Aula("T4", "15:50", "16:40"),
                    new Aula("T5", "16:40", "17:30"),
                    new Aula("T6", "17:30", "18:20"),
                    new Aula("N1", "18:40", "19:30"),
                    new Aula("N2", "19:30", "20:20"),
                    new Aula("N3", "20:20", "21:10"),
                    new Aula("N4", "21:20", "22:10"),
                    new Aula("N5", "22:10", "23:00"));
    public static final Set<String> INICIOS = Set.copyOf(AULAS.stream().map(Aula::inicio).toList());
    public static final Set<String> FINS = Set.copyOf(AULAS.stream().map(Aula::fim).toList());

    public static List<Aula> entre(String inicio, String fim) {
        return AULAS.stream()
                .filter(a -> a.inicio().compareTo(inicio) >= 0 && a.fim().compareTo(fim) <= 0)
                .toList();
    }

    public static int dia(String data) {
        return LocalDate.parse(data).getDayOfWeek().getValue() + 1;
    }

    public static boolean codigoValido(String codigo) {
        return codigo.matches("[2-7](M[1-6]|T[1-6]|N[1-5])");
    }
}
