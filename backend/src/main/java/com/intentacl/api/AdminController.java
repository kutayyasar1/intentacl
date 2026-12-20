package com.intentacl.api;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.persistence.JdbcChangeSetRepository;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.WorkflowException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Yönetim işlemleri.
 *
 * <pre>
 * POST /api/admin/backup   veritabanının tutarlı bir kopyasını yedek klasörüne yazar (SRS DB-06)
 * </pre>
 * Yalnızca Yönetici ({@code SecurityConfig}). Yalnızca sunucunun seçtiği klasöre, sunucunun seçtiği adla
 * yazar (istemciden yol alınmaz).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
            .withZone(ZoneOffset.UTC);

    private final ChangeSetRepository repository;
    private final Path backupDir;
    private final Clock clock;
    private final AuditTrail audit;

    @Autowired
    public AdminController(ChangeSetRepository repository,
                           @Value("${intentacl.store.backup-dir:data/yedekler}") String backupDir, AuditTrail audit) {
        this(repository, Path.of(backupDir), Clock.systemUTC(), audit);
    }

    AdminController(ChangeSetRepository repository, Path backupDir, Clock clock) {
        this(repository, backupDir, clock, AuditTrail.discarding());
    }

    AdminController(ChangeSetRepository repository, Path backupDir, Clock clock, AuditTrail audit) {
        this.repository = repository;
        this.backupDir = backupDir;
        this.clock = clock;
        this.audit = audit;
    }

    /** Alınan yedek: dosyanın tam yolu, boyutu ve alındığı an (UTC). */
    public record BackupView(String file, long bytes, Instant at) {
    }

    @PostMapping("/backup")
    public BackupView backup(Principal admin, HttpServletRequest http) {
        if (!(repository instanceof JdbcChangeSetRepository db)) {
            throw new WorkflowException.InvalidTransition(
                    "Kümeler bellekte tutuluyor (intentacl.store=memory); yedeklenecek veritabanı yok");
        }
        Instant at = clock.instant();
        try {
            Files.createDirectories(backupDir);
            Path file = backupDir.resolve("intentacl-" + NAME.format(at) + ".db").toAbsolutePath();
            db.backupTo(file);
            BackupView view = new BackupView(file.toString(), Files.size(file), at);
            audit.record(admin == null ? "?" : admin.getName(), http.getRemoteAddr(), AuditEventType.YEDEK_ALINDI,
                    file.getFileName().toString(), view.bytes() + " bayt, " + file);
            return view;
        } catch (IllegalArgumentException e) {
            throw new WorkflowException.InvalidInput(e.getMessage());
        } catch (IOException e) {
            throw new UncheckedIOException("Yedek yazılamadı: " + e.getMessage(), e);
        }
    }
}
