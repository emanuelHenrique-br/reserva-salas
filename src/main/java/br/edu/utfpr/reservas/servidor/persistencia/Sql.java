package br.edu.utfpr.reservas.servidor.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Operacoes JDBC parametrizadas; a conexao pertence a transacao do chamador. */
public final class Sql {
    private Sql() {}

    public static int executar(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            bind(p, args);
            return p.executeUpdate();
        }
    }

    public static List<Map<String, String>> consultar(Connection c, String sql, Object... args)
            throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            bind(p, args);
            try (ResultSet r = p.executeQuery()) {
                List<Map<String, String>> rows = new ArrayList<>();
                while (r.next()) {
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 1; i <= r.getMetaData().getColumnCount(); i++)
                        row.put(r.getMetaData().getColumnLabel(i), r.getString(i));
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    public static Map<String, String> primeiro(Connection c, String sql, Object... args)
            throws SQLException {
        var rows = consultar(c, sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static void bind(PreparedStatement p, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
    }
}
