
  
package com.example.comparadorhuella.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;

@RestController
@RequestMapping("/reportes")
public class ReportesAuthController {

    @Autowired
    private DataSource dataSource;

    @Autowired
    @Qualifier("secondaryDataSource")
    private DataSource secondaryDataSource;

      // GET /reportes/ingresos/primer-ingreso?date_id=...&user_id=...
    @GetMapping("/ingresos/primer-ingreso")
    public ResponseEntity<?> getPrimerIngreso(@RequestParam int date_id, @RequestParam int user_id) {
        // 1. Obtener la primera lectura (MIN(log_timestamp)) por id_entry de entry_log (secondary)
        ArrayList<Integer> entryIds = new ArrayList<>();
        HashMap<Integer, String> entryFirstLog = new HashMap<>();
        String sqlFirstLog = "SELECT id_entry, MIN(log_timestamp) AS first_log_timestamp FROM entry_log GROUP BY id_entry";
        try (Connection conn = secondaryDataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sqlFirstLog);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                int entryId = rs.getInt("id_entry");
                String firstLog = rs.getString("first_log_timestamp");
                entryIds.add(entryId);
                entryFirstLog.put(entryId, firstLog);
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error obteniendo logs: " + e.getMessage()));
        }
        if (entryIds.isEmpty()) {
            return ResponseEntity.ok(new ArrayList<>());
        }

        // 2. Consultar en entries, codes y family_and_friends del primary solo los entries de la fecha y del user_id
        ArrayList<Map<String, Object>> result = new ArrayList<>();
        // Para evitar un IN muy grande, procesar en bloques si es necesario
        int batchSize = 1000;
        for (int start = 0; start < entryIds.size(); start += batchSize) {
            int end = Math.min(start + batchSize, entryIds.size());
            ArrayList<Integer> batch = new ArrayList<>(entryIds.subList(start, end));
            StringBuilder inClause = new StringBuilder();
            inClause.append("(");
            for (int i = 0; i < batch.size(); i++) {
                inClause.append("?");
                if (i < batch.size() - 1) inClause.append(",");
            }
            inClause.append(")");
            String sql = "SELECT f.name AS owner_name, f.surname AS owner_surname, e.name AS entry_name, e.surname AS entry_surname, e.id AS entry_id " +
                    "FROM entries e " +
                    "INNER JOIN codes c ON e.id_code = c.id " +
                    "INNER JOIN family_and_friends f ON c.id_owner = f.id " +
                    "WHERE e.id IN " + inClause.toString() +
                    " AND e.id_date = ? AND f.id = ?";
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                int idx = 1;
                for (Integer eid : batch) {
                    stmt.setInt(idx++, eid);
                }
                stmt.setInt(idx++, date_id);
                stmt.setInt(idx, user_id);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        int entryId = rs.getInt("entry_id");
                        Map<String, Object> row = new HashMap<>();
                        row.put("owner_name", rs.getString("owner_name"));
                        row.put("owner_surname", rs.getString("owner_surname"));
                        row.put("entry_name", rs.getString("entry_name"));
                        row.put("entry_surname", rs.getString("entry_surname"));
                        row.put("first_log_timestamp", entryFirstLog.get(entryId));
                        result.add(row);
                    }
                }
            } catch (Exception e) {
                return ResponseEntity.internalServerError().body(Map.of("error", "Error obteniendo entries: " + e.getMessage()));
            }
        }
        // Ordenar por first_log_timestamp
        result.sort((a, b) -> String.valueOf(a.get("first_log_timestamp")).compareTo(String.valueOf(b.get("first_log_timestamp"))));
        return ResponseEntity.ok(result);
    }

    @PostMapping("/authreports")
    public ResponseEntity<Map<String, Object>> authReports(@RequestBody Map<String, String> body) {
        String user = body.getOrDefault("user", "");
        String pass = body.getOrDefault("pass", "");
        boolean success = "admin@filin.pe".equals(user) && "Servicio2025$$".equals(pass);
        return ResponseEntity.ok(Map.of("success", success));
    }

    @GetMapping("/dates")
    public ResponseEntity<?> getDates() {
        String sql = "SELECT id, name, event_date FROM dates ORDER BY event_date";
        ArrayList<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("id", rs.getObject("id"));
                row.put("name", rs.getObject("name"));
                row.put("event_date", rs.getObject("event_date"));
                result.add(row);
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
        return ResponseEntity.ok(result);
    }

    // GET /reportes/persona?date_id=...&typeBar=...
    @GetMapping("/persona")
    public ResponseEntity<?> getPersona(@RequestParam int date_id, @RequestParam int typeBar) {
        String sql = "SELECT faf.name AS nombre, faf.surname AS apellido, SUM(br.quantity) AS total " +
                "FROM benefit_redemptions br " +
                "INNER JOIN family_and_friends faf ON br.family_and_friend_id = faf.id " +
                "WHERE br.date_id = ? AND br.typeBar = ? " +
                "GROUP BY faf.id, faf.name, faf.surname " +
                "ORDER BY total DESC";
        ArrayList<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, date_id);
            stmt.setInt(2, typeBar);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("nombre", rs.getObject("nombre"));
                    row.put("apellido", rs.getObject("apellido"));
                    row.put("total", rs.getObject("total"));
                    result.add(row);
                }
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
        return ResponseEntity.ok(result);
    }

    // GET /reportes/producto?date_id=...&typeBar=...
    @GetMapping("/producto")
    public ResponseEntity<?> getProducto(@RequestParam int date_id, @RequestParam int typeBar) {
        String sql = "SELECT p.name AS producto, SUM(br.quantity) AS total " +
                "FROM benefit_redemptions br " +
                "INNER JOIN products p ON br.product_id = p.id " +
                "WHERE br.date_id = ? AND br.typeBar = ? " +
                "GROUP BY p.id, p.name " +
                "ORDER BY total DESC";
        ArrayList<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, date_id);
            stmt.setInt(2, typeBar);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("producto", rs.getObject("producto"));
                    row.put("total", rs.getObject("total"));
                    result.add(row);
                }
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
        return ResponseEntity.ok(result);
    }

    // GET /reportes/detalle?date_id=...&typeBar=...
    @GetMapping("/detalle")
    public ResponseEntity<?> getDetalle(@RequestParam int date_id, @RequestParam int typeBar) {
        String sql = "SELECT faf.name AS nombre, faf.surname AS apellido, p.name AS producto, br.quantity, br.redeemed_at " +
                "FROM benefit_redemptions br " +
                "INNER JOIN family_and_friends faf ON br.family_and_friend_id = faf.id " +
                "INNER JOIN products p ON br.product_id = p.id " +
                "WHERE br.date_id = ? AND br.typeBar = ? " +
                "ORDER BY faf.surname, faf.name, br.redeemed_at";
        ArrayList<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, date_id);
            stmt.setInt(2, typeBar);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("nombre", rs.getObject("nombre"));
                    row.put("apellido", rs.getObject("apellido"));
                    row.put("producto", rs.getObject("producto"));
                    row.put("cantidad", rs.getObject("quantity"));
                    row.put("fecha_hora", rs.getObject("redeemed_at"));
                    result.add(row);
                }
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
        return ResponseEntity.ok(result);
    }

    // GET /reportes/rol?date_id=...&typeBar=...
    @GetMapping("/rol")
    public ResponseEntity<?> getRol(@RequestParam int date_id, @RequestParam int typeBar) {
        String sql = "SELECT r.name AS rol, faf.name, faf.surname, p.name AS producto, SUM(br.quantity) AS cantidad " +
                "FROM benefit_redemptions br " +
                "INNER JOIN family_and_friends faf ON br.family_and_friend_id = faf.id " +
                "INNER JOIN products p ON br.product_id = p.id " +
                "INNER JOIN roles r ON faf.role = r.id " +
                "WHERE br.date_id = ? AND br.typeBar = ? " +
                "GROUP BY r.name, faf.id, p.id " +
                "ORDER BY r.name, faf.surname, faf.name";
        ArrayList<Map<String, Object>> socios = new ArrayList<>();
        Map<String, Map<String, Object>> otros = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, date_id);
            stmt.setInt(2, typeBar);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String rol = rs.getString("rol");
                    if ("Socios".equals(rol)) {
                        Map<String, Object> row = new HashMap<>();
                        row.put("rol", rol);
                        row.put("nombre", rs.getString("name") + " " + rs.getString("surname"));
                        row.put("producto", rs.getString("producto"));
                        row.put("cantidad", rs.getObject("cantidad"));
                        socios.add(row);
                    } else {
                        String key = rol + "-" + rs.getString("producto");
                        Map<String, Object> row = otros.getOrDefault(key, new HashMap<>());
                        row.put("rol", rol);
                        row.put("producto", rs.getString("producto"));
                        row.put("total", ((Number)row.getOrDefault("total", 0)).intValue() + rs.getInt("cantidad"));
                        otros.put(key, row);
                    }
                }
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
        Map<String, Object> response = new HashMap<>();
        response.put("socios", socios);
        response.put("otros", new ArrayList<>(otros.values()));
        return ResponseEntity.ok(response);
    }
    

        // POST login
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String dni = body.getOrDefault("dni", "").trim();
        if (dni.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "DNI requerido."));
        }
        String sql = "SELECT id, name, surname FROM family_and_friends WHERE nro_document = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, dni);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return ResponseEntity.ok(Map.of(
                        "success", true,
                        "id", rs.getObject("id"),
                        "name", rs.getObject("name"),
                        "surname", rs.getObject("surname")
                    ));
                } else {
                    return ResponseEntity.ok(Map.of("success", false, "error", "DNI no encontrado."));
                }
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("success", false, "error", e.getMessage()));
        }
    }


}
