package com.intentacl.persistence;

import com.intentacl.verification.VerificationResult;
import com.intentacl.verification.VerificationStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Doğrulama sonuçlarını {@code dogrulama_sonucu} tablosuna yazan kayıt (SRS FR-38). Bir doğrulamanın
 * satırları tek işlemde yazılır; doğrulama numarası ilk satırın {@code INSERT … SELECT} cümlesinde
 * hesaplandığı için aynı veritabanını kullanan iki uygulama aynı numarayı alamaz (SQLite yazmaları sıralar).
 */
public final class JdbcVerificationStore implements VerificationStore {

    private static final String COLUMNS = "kume_id, kosu, zaman, kural, islem, kaynak_host, hedef_ip, protokol, port, "
            + "beklenen, gozlenen, sonuc, aciklama";

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcVerificationStore(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public List<VerificationResult> append(long changeSetId, List<VerificationResult> results) {
        if (results.isEmpty()) {
            return List.of();
        }
        return tx.execute(status -> {
            VerificationResult first = results.get(0);
            List<Object> firstParams = new ArrayList<>(List.of(changeSetId));
            firstParams.addAll(values(first).subList(1, 12));
            firstParams.add(changeSetId);
            int run = jdbc.sql("INSERT INTO dogrulama_sonucu (" + COLUMNS + ") SELECT ?, coalesce(max(kosu), 0) + 1, "
                            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ? FROM dogrulama_sonucu WHERE kume_id = ? RETURNING kosu")
                    .params(firstParams).query(Integer.class).single();
            for (VerificationResult r : results.subList(1, results.size())) {
                List<Object> params = new ArrayList<>(List.of(changeSetId, run));
                params.addAll(values(r).subList(1, 12));
                jdbc.sql("INSERT INTO dogrulama_sonucu (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                        .params(params).update();
            }
            return results.stream().map(r -> r.withRun(run)).toList();
        });
    }

    @Override
    public List<VerificationResult> latest(long changeSetId) {
        return jdbc.sql("SELECT * FROM dogrulama_sonucu WHERE kume_id = ? AND kosu = "
                        + "(SELECT max(kosu) FROM dogrulama_sonucu WHERE kume_id = ?) ORDER BY id")
                .params(changeSetId, changeSetId).query(JdbcVerificationStore::read).list();
    }

    /** Sütun sırasıyla değerler; ilk eleman doğrulama numarası (yer tutucu). */
    private static List<Object> values(VerificationResult r) {
        List<Object> v = new ArrayList<>();
        v.add(r.run());
        v.add(r.at().toString());
        v.add(r.rule());
        v.add(r.operation());
        v.add(r.sourceHost());
        v.add(r.destinationIp());
        v.add(r.protocol());
        v.add(r.port());
        v.add(r.expected().name());
        v.add(r.observed() == null ? null : (r.observed() ? 1 : 0));
        v.add(r.verdict().name());
        v.add(r.detail());
        return v;
    }

    private static VerificationResult read(ResultSet rs, int rowNum) throws SQLException {
        int port = rs.getInt("port");
        Integer portValue = rs.wasNull() ? null : port;
        int observed = rs.getInt("gozlenen");
        Boolean observedValue = rs.wasNull() ? null : observed == 1;
        return new VerificationResult(rs.getInt("kosu"), Instant.parse(rs.getString("zaman")), rs.getString("kural"),
                rs.getString("islem"), rs.getString("kaynak_host"), rs.getString("hedef_ip"), rs.getString("protokol"),
                portValue, VerificationResult.Expected.valueOf(rs.getString("beklenen")), observedValue,
                VerificationResult.Verdict.valueOf(rs.getString("sonuc")), rs.getString("aciklama"));
    }
}
