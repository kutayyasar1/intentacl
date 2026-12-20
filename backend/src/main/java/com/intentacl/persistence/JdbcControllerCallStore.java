package com.intentacl.persistence;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerCallStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Denetleyici çağrılarını {@code uygulama_kaydi} tablosuna yazan kayıt (SRS FR-41). Yalnızca eklenebilir. */
public final class JdbcControllerCallStore implements ControllerCallStore {

    private final JdbcClient jdbc;

    public JdbcControllerCallStore(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public void record(ControllerCall c) {
        if (!ControllerCallStore.worthStoring(c)) {
            return;
        }
        jdbc.sql("""
                        INSERT INTO uygulama_kaydi (zaman, kume_id, denetleyici, anahtar, yontem, yol, istek,
                                                    http_durum, yanit, basarili_mi, aciklama, sure_ms)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(c.at().toString(), ControllerCallLog.currentChangeSet(), c.controller(), c.switchId(),
                        c.method(), c.path(), ControllerCallStore.clip(c.requestBody()), c.httpStatus(),
                        ControllerCallStore.clip(c.responseBody()), c.success() ? 1 : 0, c.detail(),
                        c.durationMillis())
                .update();
    }

    @Override
    public List<StoredCall> find(Long changeSetId, Long beforeId, int limit) {
        StringBuilder sql = new StringBuilder("SELECT * FROM uygulama_kaydi WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (changeSetId != null) {
            sql.append(" AND kume_id = ?");
            params.add(changeSetId);
        }
        if (beforeId != null) {
            sql.append(" AND id < ?");
            params.add(beforeId);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        params.add(limit);
        return jdbc.sql(sql.toString()).params(params).query(JdbcControllerCallStore::read).list();
    }

    private static StoredCall read(ResultSet rs, int rowNum) throws SQLException {
        long set = rs.getLong("kume_id");
        Long changeSet = rs.wasNull() ? null : set;
        return new StoredCall(rs.getLong("id"), changeSet, new ControllerCall(rs.getString("denetleyici"),
                rs.getString("anahtar"), rs.getString("yontem"), rs.getString("yol"), rs.getString("istek"),
                rs.getInt("http_durum"), rs.getString("yanit"), rs.getInt("basarili_mi") == 1,
                rs.getString("aciklama"), rs.getLong("sure_ms"), Instant.parse(rs.getString("zaman"))));
    }
}
