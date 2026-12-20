package com.intentacl.persistence;

import com.intentacl.audit.AuditEvent;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditLog;
import com.intentacl.audit.AuditQuery;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Denetim kaydını {@code denetim_kaydi} tablosunda saklayan depo (YB-15, SQLite). Tablo yalnızca
 * eklenebilir: güncelleme ve silme tetikleyicilerle engellenir (SRS DB-05).
 */
public final class JdbcAuditLog implements AuditLog {

    private final JdbcClient jdbc;

    public JdbcAuditLog(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public AuditEvent append(AuditEvent e) {
        if (e.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş olay yeniden eklenemez: #" + e.id());
        }
        long id = jdbc.sql("""
                        INSERT INTO denetim_kaydi (zaman, yapan, adres, olay, hedef, ayrinti)
                        VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(e.at().toString(), e.actor(), e.address(), e.type().name(), e.target(), e.detail())
                .query(Long.class).single();
        return new AuditEvent(id, e.at(), e.actor(), e.address(), e.type(), e.target(), e.detail());
    }

    @Override
    public List<AuditEvent> find(AuditQuery q) {
        StringBuilder sql = new StringBuilder("SELECT * FROM denetim_kaydi WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (q.type() != null) {
            sql.append(" AND olay = ?");
            params.add(q.type().name());
        }
        if (q.actor() != null) {
            sql.append(" AND yapan = ?");
            params.add(q.actor());
        }
        if (q.beforeId() != null) {
            sql.append(" AND id < ?");
            params.add(q.beforeId());
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        params.add(q.limit());
        return jdbc.sql(sql.toString()).params(params).query(JdbcAuditLog::read).list();
    }

    private static AuditEvent read(ResultSet rs, int rowNum) throws SQLException {
        return new AuditEvent(rs.getLong("id"), Instant.parse(rs.getString("zaman")), rs.getString("yapan"),
                rs.getString("adres"), AuditEventType.valueOf(rs.getString("olay")), rs.getString("hedef"),
                rs.getString("ayrinti"));
    }
}
